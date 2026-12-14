package cl.duoc.pizzeriaapp.repositorio.room

import androidx.room.deferredTransaction
import androidx.room.immediateTransaction
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import cl.duoc.pizzeriaapp.bd.BaseDatosPizzeria
import cl.duoc.pizzeriaapp.bd.ClienteEntity
import cl.duoc.pizzeriaapp.bd.EventoEntity
import cl.duoc.pizzeriaapp.bd.MovimientoEntity
import cl.duoc.pizzeriaapp.bd.PedidoEntity
import cl.duoc.pizzeriaapp.bd.StockEntity
import cl.duoc.pizzeriaapp.bd.UsuarioEntity
import cl.duoc.pizzeriaapp.bd.aEntidad
import cl.duoc.pizzeriaapp.bd.lineasEntidad
import cl.duoc.pizzeriaapp.datos.CUENTA_CLIENTE
import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import cl.duoc.pizzeriaapp.datos.RegistroClientes
import cl.duoc.pizzeriaapp.datos.RegistroPedidos
import cl.duoc.pizzeriaapp.datos.cargarDemostracion
import cl.duoc.pizzeriaapp.datos.crearInventarioInicial
import cl.duoc.pizzeriaapp.datos.crearRepartidoresIniciales
import cl.duoc.pizzeriaapp.modelo.AUTOR_SISTEMA
import cl.duoc.pizzeriaapp.modelo.Catalogo
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.modelo.resumenLineas
import cl.duoc.pizzeriaapp.seguridad.Contrasenas
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

// Acceso a la base de datos compartido por los repositorios (EFT; reemplaza a FuenteDatosLocal).
// - transaccion: todo lo que hace una operación (por ejemplo, guardar el pedido y descontar el
//   stock) se confirma junto o no se confirma. Si algo lanza una excepción, Room deshace todo.
//   Room ejecuta las escrituras de a una, así que dos operaciones no se pisan.
// - observar: Flow de una consulta. Room lo vuelve a emitir cuando cambian sus tablas.
// - La primera vez que se usa una base vacía, se cargan los datos de demostración.
internal class FuenteDatosRoom(
    val bd: BaseDatosPizzeria,
    val catalogo: Catalogo,
    private val hoy: () -> LocalDate,
    private val reloj: () -> Long
) {
    private val carga = Mutex()
    private var cargada = false

    fun fechaDeHoy(): LocalDate = hoy()
    fun ahora(): Long = reloj()

    // Hora del día según el reloj (EFT: para validar la hora programada de una entrega).
    fun horaActual(): LocalTime = Instant.ofEpochMilli(reloj()).atZone(ZoneId.systemDefault()).toLocalTime()

    fun <T> observar(consulta: () -> Flow<T>): Flow<T> = flow {
        asegurarDatos()
        emitAll(consulta())
    }

    // Lectura que combina varias tablas: emite cada vez que cambia CUALQUIERA de ellas y lee
    // todo en una sola transacción de lectura. Así cada emisión es una foto consistente.
    // (Combinar un Flow por tabla emitía estados intermedios: al registrar un pedido, el
    // movimiento nuevo llegaba antes que el stock descontado.)
    fun <T> observarTablas(vararg tablas: String, lectura: suspend () -> T): Flow<T> = flow {
        asegurarDatos()
        emitAll(bd.invalidationTracker.createFlow(*tablas).map { leerConsistente(lectura) })
    }

    // Transacción de lectura (deferred): las consultas de adentro ven el mismo estado de la
    // base, aunque otra operación escriba entre una consulta y la siguiente.
    private suspend fun <T> leerConsistente(lectura: suspend () -> T): T =
        bd.useReaderConnection { conexion -> conexion.deferredTransaction { lectura() } }

    // EFT: agrega un evento al registro de actividad. Se llama DENTRO de una transacción, para
    // que el evento y la acción se guarden juntos. El autor es el usuario con sesión iniciada;
    // sin sesión (por ejemplo, una tarea automática) es "Sistema".
    suspend fun registrarEvento(
        tipo: TipoEvento,
        descripcion: String,
        pedidoId: Int? = null,
        clienteId: Long? = null,
        autor: String? = null
    ) {
        val quien = autor ?: bd.usuarios().sesion()?.usuario?.nombre ?: AUTOR_SISTEMA
        bd.eventos().insertar(
            EventoEntity(momento = ahora(), tipo = tipo, descripcion = descripcion, pedidoId = pedidoId, clienteId = clienteId, autor = quien)
        )
    }

    // Lectura simple, sin transacción (cuando lo que sigue es lento, como calcular un hash, y no
    // conviene retener la conexión de escritura mientras tanto).
    suspend fun <T> consultar(consulta: suspend () -> T): T {
        asegurarDatos()
        return consulta()
    }

    suspend fun <T> transaccion(operacion: suspend () -> T): T {
        asegurarDatos()
        return enTransaccion(operacion)
    }

    // API de transacciones de Room 2.7+: toma la conexión de escritura y abre una transacción
    // "immediate" (bloquea la escritura desde el inicio). Los DAOs llamados dentro usan esa
    // misma conexión.
    private suspend fun <T> enTransaccion(operacion: suspend () -> T): T =
        bd.useWriterConnection { conexion -> conexion.immediateTransaction { operacion() } }

    // El Mutex evita que dos consultas simultáneas carguen la demostración dos veces.
    // Se reconoce una base vacía porque no tiene repartidores.
    private suspend fun asegurarDatos() = carga.withLock {
        if (cargada) return@withLock
        enTransaccion {
            if (bd.repartidores().cantidad() == 0) cargarDemostracionEnBase()
        }
        cargada = true
    }

    // Reutiliza la demostración de las semanas anteriores: la arma en memoria con las clases
    // del modelo (que aplican sus reglas: cliente repetido, combinación, descuento de stock)
    // y guarda el resultado en las tablas.
    private suspend fun cargarDemostracionEnBase() {
        val inventario = crearInventarioInicial()
        val clientes = RegistroClientes()
        val pedidos = RegistroPedidos(inventario)
        cargarDemostracion(catalogo, clientes, pedidos, hoy())
        val momento = ahora()

        val idsClientes = bd.clientes().insertarTodos(
            clientes.todos().map {
                ClienteEntity(
                    nombre = it.nombre, telefono = it.telefono, correo = it.correo,
                    direccion = it.direccion, preferencias = it.preferencias, registradoEn = momento
                )
            }
        )
        val idPorCorreo = clientes.todos().map { it.correo.lowercase() }.zip(idsClientes).toMap()

        bd.repartidores().insertarTodos(crearRepartidoresIniciales().map { it.aEntidad() })

        for (pedido in pedidos.todos()) {
            bd.pedidos().insertar(
                PedidoEntity(
                    id = pedido.id,
                    clienteId = idPorCorreo.getValue(pedido.cliente.correo.lowercase()),
                    fecha = pedido.fecha,
                    estado = pedido.estado,
                    notas = pedido.notas,
                    pedidosOrigen = pedido.pedidosOrigen,
                    tipoEntrega = pedido.entrega.tipo,
                    direccionEntrega = pedido.entrega.direccion,
                    horaProgramada = pedido.entrega.horaProgramada,
                    creadoEn = momento,
                    actualizadoEn = momento
                )
            )
            bd.pedidos().insertarLineas(pedido.lineasEntidad(pedido.id))
            val origen = if (pedido.esCombinado) " (combinación de " + pedido.pedidosOrigen.joinToString(" + ") { "N° $it" } + ")" else ""
            registrarEvento(
                TipoEvento.PEDIDO_CREADO,
                "Pedido N° ${pedido.id} de ${pedido.cliente.nombre}$origen: ${pedido.resumenLineas()}.",
                pedidoId = pedido.id, clienteId = idPorCorreo.getValue(pedido.cliente.correo.lowercase()), autor = AUTOR_SISTEMA
            )
        }

        bd.inventario().insertarStock(inventario.stockActual().map { (ingrediente, cantidad) -> StockEntity(ingrediente, cantidad) })
        for (movimiento in inventario.historial) {
            bd.inventario().insertarMovimiento(MovimientoEntity(descripcion = movimiento.descripcion, cambios = movimiento.cambios, momento = momento))
        }

        // Cuentas (EFT): una del personal y la de Ana, ya activada.
        val personal = Contrasenas.calcular(CUENTA_PERSONAL.contrasena)
        bd.usuarios().insertar(
            UsuarioEntity(
                nombre = CUENTA_PERSONAL.nombre, correo = CUENTA_PERSONAL.correo, rol = Rol.PERSONAL,
                hash = personal.hash, sal = personal.sal, iteraciones = personal.iteraciones
            )
        )
        val cliente = Contrasenas.calcular(CUENTA_CLIENTE.contrasena)
        bd.usuarios().insertar(
            UsuarioEntity(
                nombre = CUENTA_CLIENTE.nombre, correo = CUENTA_CLIENTE.correo, rol = Rol.CLIENTE,
                hash = cliente.hash, sal = cliente.sal, iteraciones = cliente.iteraciones,
                clienteId = idPorCorreo.getValue(CUENTA_CLIENTE.correo)
            )
        )
    }
}
