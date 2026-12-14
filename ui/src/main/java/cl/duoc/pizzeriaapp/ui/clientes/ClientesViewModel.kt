package cl.duoc.pizzeriaapp.ui.clientes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.pedidos.normalizarBusqueda
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.errorPreferencias
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import cl.duoc.pizzeriaapp.utilidades.formatearFecha
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Campos del formulario de cliente. Viven en el ViewModel (no en la pantalla) para que
// sobrevivan al giro y para que limpiarlos dependa del resultado del registro.
// EFT: preferencias de compra y edición (editandoId = id del cliente que se edita; null = nuevo).
data class FormularioCliente(
    val nombre: String = "",
    val telefono: String = "",
    val correo: String = "",
    val direccion: String = "",
    val preferencias: String = "",
    val errores: List<String> = emptyList(),
    val editandoId: Long? = null
) {
    val editando: Boolean get() = editandoId != null
}

// ===================== Lista: orden, búsqueda y filas (EFT) =====================

enum class OrdenClientes(val etiqueta: String) {
    NOMBRE("Nombre"),
    RECIENTES("Más recientes"),
    MAS_PEDIDOS("Más pedidos"),
    MAYOR_GASTO("Mayor gasto")
}

// Pedidos de un cliente resumidos para su tarjeta.
data class ResumenCompras(val pedidos: Int, val activos: Int, val gastado: Int)

fun resumenCompras(pedidos: List<PedidoRegistrado>): ResumenCompras = ResumenCompras(
    pedidos = pedidos.size,
    activos = pedidos.count { !it.estado.esFinal },
    // Lo gastado son los pedidos entregados (un cancelado no se cobró; uno en curso todavía no).
    gastado = pedidos.filter { it.estado == EstadoPedido.ENTREGADO }.sumOf { it.totales.total }
)

data class FilaCliente(
    val cliente: Cliente,          // para cargarlo en el formulario al editar
    val id: Long,
    val nombre: String,
    val contacto: String,          // "+56 9 1234 5678 · ana@mail.cl"
    val direccion: String,
    val preferencias: String?,     // null si no tiene
    val resumen: String,           // "3 pedidos · 1 en curso · $45.000 en compras"
    val historial: List<String>,   // "N° 1003 · 15/12/2026 · Entregado · $11.890", más recientes primero
    val puedeEliminar: Boolean,    // sin pedidos en curso
    val motivoNoEliminar: String?  // por qué no se puede eliminar (null si se puede)
)

fun filaCliente(cliente: Cliente, pedidos: List<PedidoRegistrado>): FilaCliente {
    val resumen = resumenCompras(pedidos)
    val textoPedidos = if (resumen.pedidos == 1) "1 pedido" else "${resumen.pedidos} pedidos"
    val enCurso = if (resumen.activos > 0) " · ${resumen.activos} en curso" else ""
    return FilaCliente(
        cliente = cliente,
        id = cliente.id,
        nombre = cliente.nombre,
        contacto = "${cliente.telefono} · ${cliente.correo}",
        direccion = cliente.direccion,
        preferencias = cliente.preferencias.ifBlank { null },
        resumen = "$textoPedidos$enCurso · ${formatearCLP(resumen.gastado)} en compras",
        historial = pedidos.sortedByDescending { it.id }.map {
            "N° ${it.id} · ${formatearFecha(it.fecha)} · ${it.estado.etiqueta} · ${formatearCLP(it.totales.total)}"
        },
        puedeEliminar = resumen.activos == 0,
        motivoNoEliminar = when (resumen.activos) {
            0 -> null
            1 -> "No se puede eliminar: tiene 1 pedido en curso."
            else -> "No se puede eliminar: tiene ${resumen.activos} pedidos en curso."
        }
    )
}

// Busca por nombre, correo o teléfono (sin tildes ni mayúsculas) y ordena.
fun filtrarClientes(
    clientes: List<Cliente>,
    pedidosPorCliente: Map<Long, List<PedidoRegistrado>>,
    busqueda: String,
    orden: OrdenClientes
): List<Cliente> {
    val texto = normalizarBusqueda(busqueda)
    val digitos = busqueda.filter(Char::isDigit)
    val encontrados = clientes.filter { cliente ->
        texto.isEmpty() ||
                normalizarBusqueda(cliente.nombre).contains(texto) ||
                cliente.correo.lowercase().contains(texto) ||
                (digitos.length >= 3 && cliente.telefono.filter(Char::isDigit).contains(digitos))
    }
    fun resumen(c: Cliente) = resumenCompras(pedidosPorCliente[c.id].orEmpty())
    return when (orden) {
        OrdenClientes.NOMBRE -> encontrados.sortedBy { normalizarBusqueda(it.nombre) }
        // El repositorio entrega los clientes en orden de registro: los más recientes van al final.
        OrdenClientes.RECIENTES -> encontrados.asReversed()
        OrdenClientes.MAS_PEDIDOS -> encontrados.sortedWith(compareByDescending<Cliente> { resumen(it).pedidos }.thenBy { it.nombre })
        OrdenClientes.MAYOR_GASTO -> encontrados.sortedWith(compareByDescending<Cliente> { resumen(it).gastado }.thenBy { it.nombre })
    }
}

// Todo lo que muestra la pantalla de clientes.
data class EstadoClientes(
    val clientes: List<FilaCliente>, // filtrados y ordenados
    val totalClientes: Int,
    val busqueda: String,
    val orden: OrdenClientes,
    val expandidos: Set<Long>,       // tarjetas con el historial abierto
    val formulario: FormularioCliente,
    val operacion: EstadoOperacion
) {
    val puedeRegistrar: Boolean get() = !operacion.enCurso
}

private data class EstadoLocal(
    val formulario: FormularioCliente = FormularioCliente(),
    val busqueda: String = "",
    val orden: OrdenClientes = OrdenClientes.RECIENTES,
    val expandidos: Set<Long> = emptySet()
)

// ViewModel de ClientesActivity: formulario de registro y edición, y lista de clientes.
// Semana 8: era la mitad de RegistroViewModel; se separó al pasar a una Activity por pantalla,
// para que cada ViewModel tenga una sola responsabilidad (la otra mitad es PedidosViewModel).
// EFT: recibe los pedidos (solo lectura) para el resumen de compras y el historial de cada cliente.
class ClientesViewModel(
    private val clientes: ClienteRepository,
    pedidos: Flow<List<PedidoRegistrado>> = flowOf(emptyList())
) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)
    private val local = MutableStateFlow(EstadoLocal())

    // null mientras se cargan los datos iniciales.
    val estado: StateFlow<EstadoClientes?> =
        combine(clientes.clientes, pedidos, local, operaciones.estado) { lista, listaPedidos, pantalla, operacion ->
            val porCliente = listaPedidos.groupBy { it.cliente.id }
            EstadoClientes(
                clientes = filtrarClientes(lista, porCliente, pantalla.busqueda, pantalla.orden)
                    .map { filaCliente(it, porCliente[it.id].orEmpty()) },
                totalClientes = lista.size,
                busqueda = pantalla.busqueda,
                orden = pantalla.orden,
                expandidos = pantalla.expandidos,
                formulario = pantalla.formulario,
                operacion = operacion
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    fun cambiarNombre(valor: String) = editar { it.copy(nombre = valor) }
    fun cambiarTelefono(valor: String) = editar { it.copy(telefono = valor) }
    fun cambiarCorreo(valor: String) = editar { it.copy(correo = valor) }
    fun cambiarDireccion(valor: String) = editar { it.copy(direccion = valor) }
    fun cambiarPreferencias(valor: String) = editar { it.copy(preferencias = valor) }

    fun buscar(texto: String) = local.update { it.copy(busqueda = texto) }
    fun ordenar(orden: OrdenClientes) = local.update { it.copy(orden = orden) }
    fun alternarHistorial(id: Long) = local.update {
        it.copy(expandidos = if (id in it.expandidos) it.expandidos - id else it.expandidos + id)
    }

    // EFT: carga el cliente en el formulario para editarlo.
    fun editarCliente(cliente: Cliente) = editar {
        FormularioCliente(
            cliente.nombre, cliente.telefono, cliente.correo, cliente.direccion, cliente.preferencias,
            editandoId = cliente.id
        )
    }

    fun cancelarEdicion() = editar { FormularioCliente() }

    // Registra un cliente nuevo o, si se está editando uno, guarda sus cambios.
    fun registrar() {
        val datos = local.value.formulario
        // Validación inmediata con la regla compartida de :utilidades, sin esperar al
        // repositorio. El repositorio vuelve a validar: la regla no depende de la pantalla.
        val errores = erroresCliente(datos.nombre, datos.telefono, datos.correo, datos.direccion) +
                listOfNotNull(errorPreferencias(datos.preferencias))
        editar { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        val id = datos.editandoId
        operaciones.ejecutar(if (id == null) "Registrando cliente..." else "Guardando cambios...") {
            val resultado = if (id == null) {
                clientes.registrar(datos.nombre, datos.telefono, datos.correo, datos.direccion, datos.preferencias)
            } else {
                clientes.actualizar(id, datos.nombre, datos.telefono, datos.correo, datos.direccion, datos.preferencias)
            }
            when (resultado) {
                is ResultadoCliente.Registrado -> {
                    editar { FormularioCliente() } // solo se limpia si se registró
                    Aviso("Cliente ${resultado.cliente.nombre} registrado.", esError = false)
                }
                is ResultadoCliente.Actualizado -> {
                    editar { FormularioCliente() }
                    Aviso("Datos de ${resultado.cliente.nombre} actualizados.", esError = false)
                }
                is ResultadoCliente.YaRegistrado ->
                    if (id == null) {
                        Aviso("${resultado.cliente.nombre} ya estaba registrado; no se duplicó.", esError = true)
                    } else {
                        Aviso("Ese correo ya es de ${resultado.cliente.nombre}.", esError = true)
                    }
                is ResultadoCliente.Invalido -> {
                    editar { it.copy(errores = resultado.errores) }
                    Aviso("Revisa los datos del cliente.", esError = true)
                }
            }
        }
    }

    fun eliminar(id: Long) {
        operaciones.ejecutar("Eliminando cliente...") {
            when (val resultado = clientes.eliminar(id)) {
                is ResultadoEliminacion.Eliminado -> {
                    // Si se estaba editando justo ese cliente, el formulario vuelve a "nuevo".
                    editar { if (it.editandoId == id) FormularioCliente() else it }
                    Aviso(resultado.mensaje, esError = false)
                }
                is ResultadoEliminacion.Rechazado -> Aviso(resultado.motivo, esError = true)
            }
        }
    }

    fun avisoMostrado() = operaciones.avisoMostrado()

    private fun editar(cambio: (FormularioCliente) -> FormularioCliente) =
        local.update { it.copy(formulario = cambio(it.formulario)) }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { ClientesViewModel(datos.clientes, datos.pedidos.pedidos) }
        }
    }
}
