package cl.duoc.pizzeriaapp.ui.pedidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.comun.nombreVisible
import cl.duoc.pizzeriaapp.utilidades.errorCantidad
import cl.duoc.pizzeriaapp.utilidades.errorNotas
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Unidades que se pueden pedir desde el formulario y largo máximo de las notas.
const val CANTIDAD_MAXIMA_PEDIDO = 10
const val LARGO_MAXIMO_NOTAS = 100

// Campos del formulario. cliente y producto son null hasta que el usuario los elige: no hay
// selección por defecto (retroalimentación S7: antes, cliente null significaba "el último
// registrado", una regla implícita). La cantidad se guarda como texto, tal como se escribe en
// el OutlinedTextField, para poder mostrar el error mientras todavía no es un número válido.
data class FormularioPedido(
    val cliente: Cliente? = null,
    val producto: Producto? = null,
    val cantidad: String = "1",
    val notas: String = ""
)

// Error de cada campo de texto (null = válido). Se recalcula en cada cambio.
data class ErroresPedido(val cantidad: String? = null, val notas: String? = null) {
    val hayErrores: Boolean get() = cantidad != null || notas != null
}

// Filas ya preparadas para mostrarse: solo textos y los datos que deciden qué botones aparecen.
data class OpcionProducto(val producto: Producto, val etiqueta: String) // "Pepperoni ★ · $8.990"

data class FilaPedido(
    val id: Int,
    val numero: String,           // "Pedido N° 1003"
    val cliente: String,          // título de la tarjeta
    val estado: String,           // descripción breve: "En camino con Pedro"
    val detalle: String,          // productos (y origen si es combinado) · total
    val accionAvanzar: String?,   // texto del botón para pasar al estado siguiente; null = estado final
    val puedeCancelar: Boolean,
    val textoCompartir: String    // lo que se envía con el intent implícito ACTION_SEND
)

// Todo lo que muestra la pantalla de pedidos.
data class EstadoPedidos(
    val clientes: List<Cliente>,
    val productos: List<OpcionProducto>,
    val pedidos: List<FilaPedido>,        // los más recientes primero
    val formulario: FormularioPedido,
    val errores: ErroresPedido,
    val operacion: EstadoOperacion,
    val destacado: Int? = null            // pedido abierto desde un enlace de confirmación
) {
    // El botón de confirmar solo se habilita con el formulario completo y sin errores.
    val puedeRegistrar: Boolean
        get() = !operacion.enCurso && formulario.cliente != null && formulario.producto != null && !errores.hayErrores

    // Qué falta elegir, para decirlo bajo el botón en vez de solo deshabilitarlo.
    val faltaElegir: String?
        get() = when {
            formulario.cliente == null && formulario.producto == null -> "Elige un cliente y un producto."
            formulario.cliente == null -> "Elige un cliente."
            formulario.producto == null -> "Elige un producto."
            else -> null
        }

    // Mientras se registra o actualiza un pedido, los botones de la lista se deshabilitan.
    val puedeCambiarPedidos: Boolean get() = !operacion.enCurso
}

// ===================== Textos de la lista (funciones puras, se prueban directo) =====================

// Texto del botón que avanza el pedido según su estado actual.
fun textoAccionAvanzar(estado: EstadoPedido): String? = when (estado) {
    EstadoPedido.EN_PREPARACION -> "Marcar listo"
    EstadoPedido.LISTO -> "Enviar a reparto"
    EstadoPedido.EN_CAMINO -> "Confirmar entrega"
    EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO -> null
}

fun descripcionEstado(pedido: PedidoRegistrado): String =
    if (pedido.estado == EstadoPedido.EN_CAMINO && pedido.repartidor != null) {
        "${pedido.estado.etiqueta} con ${pedido.repartidor}"
    } else {
        pedido.estado.etiqueta
    }

// Texto que se comparte con otra app (correo, mensajería...).
fun textoCompartir(pedido: PedidoRegistrado): String = buildString {
    appendLine("Pedido N° ${pedido.id} — Pizzería")
    appendLine("Cliente: ${pedido.cliente.nombre}")
    appendLine("Dirección: ${pedido.cliente.direccion}")
    for (linea in pedido.lineas) appendLine("• ${linea.cantidad} x ${linea.producto.nombre}")
    appendLine("Total: ${formatearCLP(pedido.totales.total)}")
    append("Estado: ${descripcionEstado(pedido)}")
    if (pedido.notas != null) append("\nNotas: ${pedido.notas}")
}

fun filaPedido(pedido: PedidoRegistrado): FilaPedido {
    val productos = pedido.lineas.joinToString { "${it.cantidad} x ${it.producto.nombre}" }
    val origen = if (pedido.esCombinado) " (combinado: " + pedido.pedidosOrigen.joinToString(" + ") { "N° $it" } + ")" else ""
    return FilaPedido(
        id = pedido.id,
        numero = "Pedido N° ${pedido.id}",
        cliente = pedido.cliente.nombre,
        estado = descripcionEstado(pedido),
        detalle = "$productos$origen · ${formatearCLP(pedido.totales.total)}",
        accionAvanzar = textoAccionAvanzar(pedido.estado),
        puedeCancelar = pedido.estado.sePuedeCancelar,
        textoCompartir = textoCompartir(pedido)
    )
}

// Estado propio de la pantalla (no viene de los repositorios).
private data class EstadoLocal(
    val formulario: FormularioPedido = FormularioPedido(),
    val destacado: Int? = null
)

// ViewModel de PedidosActivity: formulario de pedido con validación en tiempo real y lista de
// pedidos con sus acciones (avanzar estado y cancelar).
// Semana 8: el formulario venía de RegistroViewModel; se separó junto con la lista.
class PedidosViewModel(
    clientes: ClienteRepository,     // solo para elegir el cliente
    private val pedidos: PedidoRepository,
    productos: ProductoRepository    // solo para elegir el producto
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
            clientes.clientes, pedidos.pedidos, productos.productos, local, operaciones.estado
        ) { listaClientes, listaPedidos, listaProductos, pantalla, operacion ->
            val datos = pantalla.formulario
            EstadoPedidos(
                clientes = listaClientes.asReversed(),
                productos = listaProductos.map { OpcionProducto(it, "${it.nombreVisible()} · ${formatearCLP(it.precio)}") },
                pedidos = listaPedidos.asReversed().map(::filaPedido),
                formulario = datos,
                // Validación en tiempo real: los errores se derivan del texto actual en cada cambio.
                errores = ErroresPedido(
                    cantidad = errorCantidad(datos.cantidad, CANTIDAD_MAXIMA_PEDIDO),
                    notas = errorNotas(datos.notas, LARGO_MAXIMO_NOTAS)
                ),
                operacion = operacion,
                destacado = pantalla.destacado
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    // ===================== Formulario =====================

    fun elegirCliente(cliente: Cliente) = editar { it.copy(cliente = cliente) }
    fun elegirProducto(producto: Producto) = editar { it.copy(producto = producto) }
    fun cambiarCantidad(texto: String) = editar { it.copy(cantidad = texto) }
    fun cambiarNotas(texto: String) = editar { it.copy(notas = texto) }

    fun registrar() {
        // EFT: se lee el formulario de su fuente (local) y se valida con las mismas reglas, y no
        // de estado.value. estado es derivado (combine lo recalcula de forma asíncrona) y podía ir
        // un paso atrás de lo recién escrito: el pedido no se registraba y no se avisaba nada.
        // Si hay una operación en curso, ControlOperaciones ignora el toque.
        val datos = local.value.formulario
        val cliente = datos.cliente ?: return
        val producto = datos.producto ?: return
        if (errorCantidad(datos.cantidad, CANTIDAD_MAXIMA_PEDIDO) != null) return
        if (errorNotas(datos.notas, LARGO_MAXIMO_NOTAS) != null) return
        val cantidad = datos.cantidad.trim().toInt() // ya validada por errorCantidad
        val notas = datos.notas.trim().ifEmpty { null }

        operaciones.ejecutar("Registrando pedido...") {
            when (val resultado = pedidos.registrar(cliente, producto, cantidad, notas)) {
                is ResultadoPedido.Registrado -> {
                    editar { it.copy(cantidad = "1", notas = "") } // se mantienen cliente y producto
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
            initializer { PedidosViewModel(datos.clientes, datos.pedidos, datos.productos) }
        }
    }
}
