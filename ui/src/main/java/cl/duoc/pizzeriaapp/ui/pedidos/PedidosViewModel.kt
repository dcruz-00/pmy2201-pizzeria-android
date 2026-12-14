package cl.duoc.pizzeriaapp.ui.pedidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.admiteTamano
import cl.duoc.pizzeriaapp.modelo.calcularTotalPedido
import cl.duoc.pizzeriaapp.modelo.errorHoraProgramada
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.comun.nombreVisible
import cl.duoc.pizzeriaapp.utilidades.RANGO_LARGO_DIRECCION
import cl.duoc.pizzeriaapp.utilidades.errorCantidad
import cl.duoc.pizzeriaapp.utilidades.errorNotas
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import cl.duoc.pizzeriaapp.utilidades.leerHora
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalTime

// Unidades que se pueden pedir por línea desde el formulario y largo máximo de las notas.
const val CANTIDAD_MAXIMA_PEDIDO = 10
const val LARGO_MAXIMO_NOTAS = 100

// Campos del formulario. cliente y producto son null hasta que el usuario los elige: no hay
// selección por defecto (retroalimentación S7: antes, cliente null significaba "el último
// registrado", una regla implícita). La cantidad se guarda como texto, tal como se escribe en
// el OutlinedTextField, para poder mostrar el error mientras todavía no es un número válido.
// EFT: el formulario es un carrito. producto, tamano y cantidad son la selección actual;
// "Agregar al pedido" la pasa a lineas. direccion vacía = la del cliente; hora vacía = lo
// antes posible.
data class FormularioPedido(
    val cliente: Cliente? = null,
    val producto: Producto? = null,
    val tamano: Tamano = Tamano.MEDIANA,
    val cantidad: String = "1",
    val lineas: List<LineaPedido> = emptyList(),
    val tipoEntrega: TipoEntrega = TipoEntrega.DESPACHO,
    val direccion: String = "",
    val hora: String = "",
    val notas: String = ""
)

// Error de cada campo de texto (null = válido). Se recalcula en cada cambio.
data class ErroresPedido(
    val cantidad: String? = null,
    val notas: String? = null,
    val direccion: String? = null,
    val hora: String? = null
) {
    // La cantidad solo importa si se va a usar la selección actual (ver lineasAEnviar).
    val hayErroresEntrega: Boolean get() = notas != null || direccion != null || hora != null
}

// Filas ya preparadas para mostrarse: solo textos y los datos que deciden qué botones aparecen.
data class OpcionProducto(val producto: Producto, val etiqueta: String) // "Pepperoni ★ · $8.990"

data class LineaCarrito(val descripcion: String, val subtotal: String) // "2 x Pepperoni familiar", "$30.000"

data class OpcionFiltro(val filtro: FiltroEstado, val etiqueta: String) // "Activos (3)"

// Todo lo que muestra la pantalla de pedidos.
data class EstadoPedidos(
    val clientes: List<Cliente>,
    val productos: List<OpcionProducto>,
    val pedidos: List<FilaPedido>,        // ya filtrados y ordenados
    val totalPedidos: Int,                // sin filtrar, para "3 de 10"
    val filtro: FiltroPedidos,
    val opcionesFiltro: List<OpcionFiltro>,
    val formulario: FormularioPedido,
    val errores: ErroresPedido,
    val carrito: List<LineaCarrito>,      // lo que se registrará al confirmar
    val carritoEsSeleccion: Boolean,      // true = el carrito está vacío y se usa la selección actual
    val totalEstimado: String?,           // con descuentos e IVA; null si no hay productos
    val operacion: EstadoOperacion,
    val destacado: Int? = null,           // pedido abierto desde un enlace de confirmación
    val seguimientoAbierto: Set<Int> = emptySet()
) {
    val muestraTamano: Boolean get() = formulario.producto?.admiteTamano() == true

    val puedeAgregar: Boolean get() = !operacion.enCurso && formulario.producto != null && errores.cantidad == null

    // El botón de confirmar solo se habilita con cliente, al menos un producto y sin errores.
    val puedeRegistrar: Boolean
        get() = !operacion.enCurso && formulario.cliente != null && carrito.isNotEmpty() && !errores.hayErroresEntrega

    // Qué falta elegir, para decirlo bajo el botón en vez de solo deshabilitarlo.
    val faltaElegir: String?
        get() {
            val sinProductos = carrito.isEmpty()
            return when {
                formulario.cliente == null && sinProductos -> "Elige un cliente y un producto."
                formulario.cliente == null -> "Elige un cliente."
                sinProductos && formulario.producto == null -> "Elige un producto."
                sinProductos -> "Corrige la cantidad."
                else -> null
            }
        }

    // Mientras se registra o actualiza un pedido, los botones de la lista se deshabilitan.
    val puedeCambiarPedidos: Boolean get() = !operacion.enCurso
}

// Líneas que se registrarán: las del carrito o, si está vacío, la selección actual (así un
// pedido de un solo producto no necesita el paso "Agregar al pedido"). null si no hay ninguna.
fun lineasAEnviar(formulario: FormularioPedido): List<LineaPedido>? {
    if (formulario.lineas.isNotEmpty()) return formulario.lineas
    val producto = formulario.producto ?: return null
    if (errorCantidad(formulario.cantidad, CANTIDAD_MAXIMA_PEDIDO) != null) return null
    return listOf(LineaPedido(producto, formulario.cantidad.trim().toInt(), tamanoPara(producto, formulario.tamano)))
}

// Un tamaño elegido para una pizza no se aplica a una bebida (que no tiene tamaño).
private fun tamanoPara(producto: Producto, tamano: Tamano) = if (producto.admiteTamano()) tamano else Tamano.MEDIANA

// Errores de entrega y notas (EFT). La hora se valida con el formato y con la hora actual
// (anticipación); el repositorio la vuelve a validar al registrar.
fun erroresPedido(formulario: FormularioPedido, horaActual: LocalTime): ErroresPedido {
    val direccion = formulario.direccion.trim()
    val esDespacho = formulario.tipoEntrega == TipoEntrega.DESPACHO
    return ErroresPedido(
        cantidad = errorCantidad(formulario.cantidad, CANTIDAD_MAXIMA_PEDIDO),
        notas = errorNotas(formulario.notas, LARGO_MAXIMO_NOTAS),
        direccion = if (esDespacho && direccion.isNotEmpty() && direccion.length !in RANGO_LARGO_DIRECCION) {
            "Entre ${RANGO_LARGO_DIRECCION.first} y ${RANGO_LARGO_DIRECCION.last} caracteres."
        } else null,
        hora = formulario.hora.trim().takeIf { it.isNotEmpty() }?.let { texto ->
            val hora = leerHora(texto) ?: return@let "Formato HH:MM (24 horas), por ejemplo 20:30."
            errorHoraProgramada(hora, horaActual)
        }
    )
}

// Estado propio de la pantalla (no viene de los repositorios).
private data class EstadoLocal(
    val formulario: FormularioPedido = FormularioPedido(),
    val filtro: FiltroPedidos = FiltroPedidos(),
    val seguimientoAbierto: Set<Int> = emptySet(), // EFT: tarjetas con el seguimiento desplegado
    val destacado: Int? = null
)

// ViewModel de PedidosActivity: formulario de pedido con validación en tiempo real y lista de
// pedidos con sus acciones (avanzar estado y cancelar).
// Semana 8: el formulario venía de RegistroViewModel; se separó junto con la lista.
// EFT: el reloj se recibe como parámetro para que las pruebas lo fijen.
class PedidosViewModel(
    clientes: ClienteRepository,     // solo para elegir el cliente
    private val pedidos: PedidoRepository,
    productos: ProductoRepository,   // solo para elegir el producto
    private val hoy: () -> LocalDate = { LocalDate.now() },
    private val horaActual: () -> LocalTime = { LocalTime.now() },
    eventos: Flow<List<Evento>> = flowOf(emptyList()) // EFT: seguimiento de cada pedido
) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)
    private val local = MutableStateFlow(EstadoLocal())

    // Evento de una sola vez (semana 8): N° de cada pedido que sale a reparto. PedidosActivity
    // lo recibe e inicia el servicio de seguimiento. Es un Channel y no parte del estado porque
    // debe atenderse una sola vez (no repetirse al girar). Con BUFFERED, si la Activity no está
    // escuchando en ese momento, el evento espera hasta que vuelva.
    private val _salidasAReparto = Channel<Int>(Channel.BUFFERED)
    val salidasAReparto: Flow<Int> = _salidasAReparto.receiveAsFlow()

    // null mientras se cargan los datos iniciales.
    val estado: StateFlow<EstadoPedidos?> =
        combine(
            clientes.clientes,
            // combine con tipos acepta hasta 5 flujos: pedidos y eventos se juntan antes en un par.
            pedidos.pedidos.combine(eventos) { listaPedidos, listaEventos -> listaPedidos to listaEventos },
            productos.productos, local, operaciones.estado
        ) { listaClientes, (listaPedidos, listaEventos), listaProductos, pantalla, operacion ->
            val datos = pantalla.formulario
            val eventosPorPedido = listaEventos.groupBy { it.pedidoId }
            val enviar = lineasAEnviar(datos).orEmpty()
            EstadoPedidos(
                clientes = listaClientes.asReversed(),
                productos = listaProductos.map { OpcionProducto(it, "${it.nombreVisible()} · ${formatearCLP(it.precio)}") },
                pedidos = aplicarFiltro(listaPedidos, pantalla.filtro).map { pedido ->
                    filaPedido(pedido, eventosPorPedido[pedido.id].orEmpty().map(::lineaSeguimiento))
                },
                seguimientoAbierto = pantalla.seguimientoAbierto,
                totalPedidos = listaPedidos.size,
                filtro = pantalla.filtro,
                opcionesFiltro = FiltroEstado.entries.map { opcion ->
                    OpcionFiltro(opcion, "${opcion.etiqueta} (${listaPedidos.count { opcion.incluye(it.estado) }})")
                },
                formulario = datos,
                // Validación en tiempo real: los errores se derivan del texto actual en cada cambio.
                errores = erroresPedido(datos, horaActual()),
                carrito = enviar.map { LineaCarrito("${it.cantidad} x ${it.descripcion}", formatearCLP(it.subtotal)) },
                carritoEsSeleccion = datos.lineas.isEmpty() && enviar.isNotEmpty(),
                totalEstimado = enviar.takeIf { it.isNotEmpty() }?.let { formatearCLP(calcularTotalPedido(it, hoy()).total) },
                operacion = operacion,
                destacado = pantalla.destacado
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    // ===================== Formulario =====================

    fun elegirCliente(cliente: Cliente) = editar { it.copy(cliente = cliente) }
    // Al cambiar de producto el tamaño vuelve a mediana (el más común).
    fun elegirProducto(producto: Producto) = editar { it.copy(producto = producto, tamano = Tamano.MEDIANA) }
    fun elegirTamano(tamano: Tamano) = editar { it.copy(tamano = tamano) }
    fun cambiarCantidad(texto: String) = editar { it.copy(cantidad = texto) }
    fun cambiarNotas(texto: String) = editar { it.copy(notas = texto) }
    fun elegirTipoEntrega(tipo: TipoEntrega) = editar { it.copy(tipoEntrega = tipo) }
    fun cambiarDireccion(texto: String) = editar { it.copy(direccion = texto) }
    fun cambiarHora(texto: String) = editar { it.copy(hora = texto) }

    // Pasa la selección actual al carrito. Si ya hay una línea del mismo producto y tamaño,
    // suma la cantidad en vez de repetir la línea.
    fun agregarLinea() = editar { datos ->
        val producto = datos.producto ?: return@editar datos
        if (errorCantidad(datos.cantidad, CANTIDAD_MAXIMA_PEDIDO) != null) return@editar datos
        val tamano = tamanoPara(producto, datos.tamano)
        val cantidad = datos.cantidad.trim().toInt()
        val existente = datos.lineas.indexOfFirst { it.producto == producto && it.tamano == tamano }
        val lineas = if (existente >= 0) {
            datos.lineas.toMutableList().also { it[existente] = LineaPedido(producto, it[existente].cantidad + cantidad, tamano) }
        } else {
            datos.lineas + LineaPedido(producto, cantidad, tamano)
        }
        datos.copy(lineas = lineas, cantidad = "1", tamano = Tamano.MEDIANA)
    }

    fun quitarLinea(indice: Int) = editar { datos ->
        datos.copy(lineas = datos.lineas.filterIndexed { i, _ -> i != indice })
    }

    fun registrar() {
        // EFT: se lee el formulario de su fuente (local) y se valida con las mismas reglas, y no
        // de estado.value. estado es derivado (combine lo recalcula de forma asíncrona) y podía ir
        // un paso atrás de lo recién escrito: el pedido no se registraba y no se avisaba nada.
        // Si hay una operación en curso, ControlOperaciones ignora el toque.
        val datos = local.value.formulario
        val cliente = datos.cliente ?: return
        val lineas = lineasAEnviar(datos) ?: return
        if (erroresPedido(datos, horaActual()).hayErroresEntrega) return
        val entrega = PreferenciaEntrega(
            tipo = datos.tipoEntrega,
            direccion = datos.direccion.trim().ifEmpty { null },
            horaProgramada = leerHora(datos.hora)
        )
        val notas = datos.notas.trim().ifEmpty { null }

        operaciones.ejecutar("Registrando pedido...") {
            when (val resultado = pedidos.registrar(cliente, lineas, entrega, notas)) {
                is ResultadoPedido.Registrado -> {
                    // Se mantienen cliente y producto (pedir otro igual es rápido); se limpia el resto.
                    editar { FormularioPedido(cliente = it.cliente, producto = it.producto) }
                    val pedido = resultado.pedido
                    Aviso(
                        "Pedido N° ${pedido.id} registrado para ${pedido.cliente.nombre}: ${formatearCLP(pedido.totales.total)}.",
                        esError = false
                    )
                }
                is ResultadoPedido.SinIngredientes -> Aviso(
                    "No alcanzan los ingredientes. Faltan: " +
                            resultado.faltantes.entries.joinToString { (ingrediente, falta) -> "$ingrediente ($falta)" },
                    esError = true
                )
                is ResultadoPedido.Rechazado -> Aviso(resultado.motivo, esError = true)
            }
        }
    }

    // ===================== Filtros (EFT) =====================

    fun filtrarPorEstado(filtro: FiltroEstado) = local.update { it.copy(filtro = it.filtro.copy(estado = filtro)) }
    fun buscar(texto: String) = local.update { it.copy(filtro = it.filtro.copy(busqueda = texto)) }
    fun ordenar(orden: OrdenPedidos) = local.update { it.copy(filtro = it.filtro.copy(orden = orden)) }

    fun alternarSeguimiento(id: Int) = local.update {
        it.copy(seguimientoAbierto = if (id in it.seguimientoAbierto) it.seguimientoAbierto - id else it.seguimientoAbierto + id)
    }

    // ===================== Acciones de la lista =====================

    fun avanzarEstado(id: Int) {
        operaciones.ejecutar("Actualizando pedido N° $id...") {
            val resultado = pedidos.avanzarEstado(id)
            if (resultado is ResultadoCambioEstado.Actualizado && resultado.pedido.estado == EstadoPedido.EN_CAMINO) {
                _salidasAReparto.send(id)
            }
            avisoDe(resultado)
        }
    }

    fun cancelar(id: Int) {
        operaciones.ejecutar("Cancelando pedido N° $id...") { avisoDe(pedidos.cancelar(id)) }
    }

    fun eliminar(id: Int) {
        operaciones.ejecutar("Eliminando pedido N° $id...") {
            when (val resultado = pedidos.eliminar(id)) {
                is ResultadoEliminacion.Eliminado -> Aviso(resultado.mensaje, esError = false)
                is ResultadoEliminacion.Rechazado -> Aviso(resultado.motivo, esError = true)
            }
        }
    }

    // Se abrió la pantalla desde un enlace de confirmación (pizzeriaapp://pedido/1001):
    // se destaca el pedido en la lista y se avisa su estado actual.
    fun confirmarDesdeEnlace(id: Int) {
        operaciones.ejecutar("Buscando pedido N° $id...") {
            val pedido = pedidos.pedidos.first().find { it.id == id }
            if (pedido == null) {
                Aviso("El enlace es del pedido N° $id, que no existe.", esError = true)
            } else {
                local.update { it.copy(destacado = id) }
                Aviso("Pedido N° $id de ${pedido.cliente.nombre}: ${descripcionEstado(pedido)}.", esError = false)
            }
        }
    }

    fun avisoMostrado() = operaciones.avisoMostrado()

    // ===================== Apoyo =====================

    private fun avisoDe(resultado: ResultadoCambioEstado): Aviso = when (resultado) {
        is ResultadoCambioEstado.Actualizado -> Aviso(resultado.mensaje, esError = false)
        is ResultadoCambioEstado.Rechazado -> Aviso(resultado.motivo, esError = true)
    }

    private fun editar(cambio: (FormularioPedido) -> FormularioPedido) =
        local.update { it.copy(formulario = cambio(it.formulario)) }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { PedidosViewModel(datos.clientes, datos.pedidos, datos.productos, eventos = datos.eventos.eventos) }
        }
    }
}
