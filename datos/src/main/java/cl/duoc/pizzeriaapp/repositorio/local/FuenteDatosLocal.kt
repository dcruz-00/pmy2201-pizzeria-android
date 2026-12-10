package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.datos.Despacho
import cl.duoc.pizzeriaapp.datos.RegistroClientes
import cl.duoc.pizzeriaapp.datos.RegistroPedidos
import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.datos.cargarDemostracion
import cl.duoc.pizzeriaapp.datos.crearCatalogoInicial
import cl.duoc.pizzeriaapp.datos.crearInventarioInicial
import cl.duoc.pizzeriaapp.datos.crearRepartidoresIniciales
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.modelo.instantanea
import cl.duoc.pizzeriaapp.repositorio.EstadoInventario
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

// Latencia simulada de la fuente de datos. Hoy los datos están en memoria y responden al
// instante; esta espera representa una base de datos o un servidor. Está aquí, en la capa de
// datos, y no en el ViewModel: el indicador de progreso dura lo que tarda la operación
// completa, como pasaría con una fuente real.
const val LATENCIA_SIMULADA_MS = 800L

// "Foto" inmutable de todos los datos, tomada después de cada operación.
internal data class Instantanea(
    val clientes: List<Cliente>,
    val productos: List<Producto>,
    val pedidos: List<PedidoRegistrado>,
    val inventario: EstadoInventario,
    val resumen: ResumenPizzeria,
    val repartidores: List<RepartidorRegistrado>
)

// Fuente de datos en memoria compartida por los repositorios. Registrar un pedido toca
// pedidos e inventario a la vez, por eso todos los repositorios escriben en la misma fuente.
// - Las operaciones se ejecutan de a una en un único hilo de fondo: las colecciones del modelo
//   no son seguras entre hilos, y el hilo principal queda libre para la interfaz.
// - Después de cada operación publica una Instantanea nueva; cada repositorio expone su parte.
// - Los datos de demostración se cargan la primera vez que alguien los pide.
internal class FuenteDatosLocal(
    private val latenciaMs: Long,
    private val hoy: () -> LocalDate,
    private val hiloDatos: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
) {
    val catalogo = crearCatalogoInicial()
    val inventario = crearInventarioInicial()
    val clientes = RegistroClientes()
    val pedidos = RegistroPedidos(inventario)
    val despacho = Despacho(crearRepartidoresIniciales())

    private val estado = MutableStateFlow<Instantanea?>(null) // null = todavía no se cargan los datos
    private val carga = Mutex()

    // Quien lo observa recibe la instantánea actual y cada cambio posterior.
    val instantanea: Flow<Instantanea> = flow {
        asegurarCarga()
        emitAll(estado.filterNotNull())
    }

    fun fechaDeHoy(): LocalDate = hoy()

    // Ejecuta una operación sobre el modelo y publica el estado resultante.
    suspend fun <T> operar(operacion: () -> T): T {
        asegurarCarga()
        return ejecutar(operacion)
    }

    // El Mutex evita que dos observadores carguen la demostración dos veces: el segundo
    // espera al primero y luego ve que ya hay datos.
    private suspend fun asegurarCarga() = carga.withLock {
        if (estado.value == null) {
            ejecutar { cargarDemostracion(catalogo, clientes, pedidos, hoy()) }
        }
    }

    private suspend fun <T> ejecutar(operacion: () -> T): T {
        delay(latenciaMs)
        return withContext(hiloDatos) {
            val resultado = operacion()
            estado.value = tomarInstantanea()
            resultado
        }
    }

    private fun tomarInstantanea() = Instantanea(
        clientes = clientes.todos(),
        productos = catalogo.todos(),
        pedidos = pedidos.todos().map { it.instantanea() },
        inventario = EstadoInventario(inventario.stockActual(), inventario.historial),
        resumen = ResumenPizzeria.desde(clientes, pedidos),
        repartidores = despacho.repartidores.sortedBy { it.distanciaKm }.map { repartidor ->
            // === : el pedido que lleva ESTE repartidor (misma instancia).
            val enCurso = pedidos.todos().find { it.repartidor === repartidor && !it.estado.esFinal }
            repartidor.instantanea(enCurso?.id)
        }
    )
}
