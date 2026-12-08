package cl.duoc.pizzeriaapp.ui.registro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.comun.nombreVisible
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Unidades que se pueden elegir por pedido desde el formulario.
const val CANTIDAD_MAXIMA_PEDIDO = 10

// Campos del formulario de cliente. Viven en el ViewModel (no en la pantalla) para que
// sobrevivan al giro y para que limpiarlos dependa del resultado del registro.
data class FormularioCliente(
    val nombre: String = "",
    val telefono: String = "",
    val correo: String = "",
    val direccion: String = "",
    val errores: List<String> = emptyList()
)

// Elección del formulario de pedido. cliente = null significa "el último registrado".
data class FormularioPedido(
    val cliente: Cliente? = null,
    val producto: Producto? = null,
    val cantidad: Int = 1
)

// Filas ya preparadas para mostrarse.
data class OpcionProducto(val producto: Producto, val etiqueta: String) // "Pepperoni · $8.990"
data class FilaPedido(val id: Int, val titulo: String, val detalle: String, val total: String, val estado: String)

// Todo lo que muestran las pantallas de clientes y de pedidos.
data class EstadoRegistro(
    val clientes: List<Cliente>,          // los más recientes primero
    val pedidos: List<FilaPedido>,        // los más recientes primero
    val productos: List<OpcionProducto>,
    val formularioCliente: FormularioCliente,
    val formularioPedido: FormularioPedido, // con el cliente ya resuelto
    val operacion: EstadoOperacion
) {
    val puedeRegistrarCliente: Boolean get() = !operacion.enCurso
    val puedeRegistrarPedido: Boolean
        get() = !operacion.enCurso && formularioPedido.cliente != null && formularioPedido.producto != null
    val puedeDisminuirCantidad: Boolean get() = formularioPedido.cantidad > 1
    val puedeAumentarCantidad: Boolean get() = formularioPedido.cantidad < CANTIDAD_MAXIMA_PEDIDO
}

// Los dos formularios juntos, para combinarlos con los datos de los repositorios.
private data class Formularios(
    val cliente: FormularioCliente = FormularioCliente(),
    val pedido: FormularioPedido = FormularioPedido()
)

// ViewModel de los formularios de registro de clientes y de pedidos.
// Depende de tres interfaces; no conoce la fuente de datos ni la pantalla.
class RegistroViewModel(
    private val clientes: ClienteRepository,
    private val pedidos: PedidoRepository,
    productos: ProductoRepository // solo para elegir el producto del pedido
) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)
    private val formularios = MutableStateFlow(Formularios())

    // null mientras se cargan los datos iniciales.
    val estado: StateFlow<EstadoRegistro?> =
        combine(
            clientes.clientes, pedidos.pedidos, productos.productos, formularios, operaciones.estado
        ) { listaClientes, listaPedidos, listaProductos, formulario, operacion ->
            EstadoRegistro(
                clientes = listaClientes.asReversed(),
                pedidos = listaPedidos.asReversed().map { it.aFila() },
                productos = listaProductos.map { OpcionProducto(it, "${it.nombreVisible()} · ${formatearCLP(it.precio)}") },
                formularioCliente = formulario.cliente,
                // Si no se ha elegido un cliente, se propone el último registrado.
                formularioPedido = formulario.pedido.copy(cliente = formulario.pedido.cliente ?: listaClientes.lastOrNull()),
                operacion = operacion
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    // ===================== Formulario de cliente =====================

    fun cambiarNombre(valor: String) = editarCliente { it.copy(nombre = valor) }
    fun cambiarTelefono(valor: String) = editarCliente { it.copy(telefono = valor) }
    fun cambiarCorreo(valor: String) = editarCliente { it.copy(correo = valor) }
    fun cambiarDireccion(valor: String) = editarCliente { it.copy(direccion = valor) }

    fun registrarCliente() {
        val datos = formularios.value.cliente
        // Validación inmediata con la regla compartida de :utilidades, sin esperar al
        // repositorio. El repositorio vuelve a validar: la regla no depende de la pantalla.
        val errores = erroresCliente(datos.nombre, datos.telefono, datos.correo, datos.direccion)
        editarCliente { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        operaciones.ejecutar("Registrando cliente...") {
            when (val resultado = clientes.registrar(datos.nombre, datos.telefono, datos.correo, datos.direccion)) {
                is ResultadoCliente.Registrado -> {
                    editarCliente { FormularioCliente() } // solo se limpia si se registró
                    Aviso("Cliente ${resultado.cliente.nombre} registrado.", esError = false)
                }
                is ResultadoCliente.YaRegistrado ->
                    Aviso("${resultado.cliente.nombre} ya estaba registrado; no se duplicó.", esError = true)
                is ResultadoCliente.Invalido -> {
                    editarCliente { it.copy(errores = resultado.errores) }
                    Aviso("Revisa los datos del cliente.", esError = true)
                }
            }
        }
    }

    // ===================== Formulario de pedido =====================

    fun elegirCliente(cliente: Cliente) = editarPedido { it.copy(cliente = cliente) }
    fun elegirProducto(producto: Producto) = editarPedido { it.copy(producto = producto) }
    fun disminuirCantidad() = editarPedido { it.copy(cantidad = (it.cantidad - 1).coerceAtLeast(1)) }
    fun aumentarCantidad() = editarPedido { it.copy(cantidad = (it.cantidad + 1).coerceAtMost(CANTIDAD_MAXIMA_PEDIDO)) }

    fun registrarPedido() {
        // Se usa el formulario ya resuelto (con el último cliente si no se eligió otro).
        val formulario = estado.value?.formularioPedido ?: return
        val cliente = formulario.cliente ?: return
        val producto = formulario.producto ?: return

        operaciones.ejecutar("Registrando pedido...") {
            when (val resultado = pedidos.registrar(cliente, producto, formulario.cantidad)) {
                is ResultadoPedido.Registrado -> {
                    editarPedido { it.copy(cantidad = 1) }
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

    fun avisoMostrado() = operaciones.avisoMostrado()

    // ===================== Apoyo =====================

    private fun editarCliente(cambio: (FormularioCliente) -> FormularioCliente) =
        formularios.update { it.copy(cliente = cambio(it.cliente)) }

    private fun editarPedido(cambio: (FormularioPedido) -> FormularioPedido) =
        formularios.update { it.copy(pedido = cambio(it.pedido)) }

    private fun PedidoRegistrado.aFila(): FilaPedido {
        val productos = lineas.joinToString { "${it.cantidad} x ${it.producto.nombre}" }
        val origen = if (esCombinado) " (combinado: " + pedidosOrigen.joinToString(" + ") { "N° $it" } + ")" else ""
        return FilaPedido(id, "N° $id · ${cliente.nombre}", productos + origen, formatearCLP(totales.total), estado.etiqueta)
    }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { RegistroViewModel(datos.clientes, datos.pedidos, datos.productos) }
        }
    }
}
