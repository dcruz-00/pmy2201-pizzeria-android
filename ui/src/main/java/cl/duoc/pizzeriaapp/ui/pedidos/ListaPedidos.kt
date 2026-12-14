package cl.duoc.pizzeriaapp.ui.pedidos

import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import cl.duoc.pizzeriaapp.utilidades.formatearHora
import cl.duoc.pizzeriaapp.utilidades.formatearMomento
import java.text.Normalizer

// Funciones puras de la lista de pedidos: filtros, orden y textos de cada tarjeta.
// No dependen de Android ni del ViewModel, así se prueban directo.

// ===================== Filtros y orden (EFT) =====================

enum class FiltroEstado(val etiqueta: String) {
    TODOS("Todos"),
    ACTIVOS("Activos"), // los que todavía no terminan (ni entregados ni cancelados)
    EN_PREPARACION("En preparación"),
    LISTO("Listos"),
    EN_CAMINO("En camino"),
    ENTREGADO("Entregados"),
    CANCELADO("Cancelados");

    fun incluye(estado: EstadoPedido): Boolean = when (this) {
        TODOS -> true
        ACTIVOS -> !estado.esFinal
        else -> estado.name == name // mismo nombre que la constante de EstadoPedido
    }
}

enum class OrdenPedidos(val etiqueta: String) {
    RECIENTES("Más recientes"),
    ANTIGUOS("Más antiguos"),
    MAYOR_TOTAL("Mayor total"),
    MENOR_TOTAL("Menor total")
}

data class FiltroPedidos(
    val estado: FiltroEstado = FiltroEstado.TODOS,
    val busqueda: String = "",
    val orden: OrdenPedidos = OrdenPedidos.RECIENTES
)

// Texto sin tildes y en minúsculas: "Pérez" y "perez" coinciden al buscar.
fun normalizarBusqueda(texto: String): String =
    Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

// Busca por nombre del cliente o por N° de pedido ("1003" o "N° 1003").
fun coincideBusqueda(pedido: PedidoRegistrado, busqueda: String): Boolean {
    val texto = normalizarBusqueda(busqueda)
    if (texto.isEmpty()) return true
    val numero = texto.filter(Char::isDigit)
    return normalizarBusqueda(pedido.cliente.nombre).contains(texto) ||
            (numero.isNotEmpty() && pedido.id.toString().contains(numero))
}

// Aplica estado, búsqueda y orden. Los N° crecen con el tiempo, así que ordenar por N° es
// ordenar por fecha de registro. En empates de total, el más reciente primero.
fun aplicarFiltro(pedidos: List<PedidoRegistrado>, filtro: FiltroPedidos): List<PedidoRegistrado> {
    val filtrados = pedidos.filter { filtro.estado.incluye(it.estado) && coincideBusqueda(it, filtro.busqueda) }
    return when (filtro.orden) {
        OrdenPedidos.RECIENTES -> filtrados.sortedByDescending { it.id }
        OrdenPedidos.ANTIGUOS -> filtrados.sortedBy { it.id }
        OrdenPedidos.MAYOR_TOTAL -> filtrados.sortedWith(compareByDescending<PedidoRegistrado> { it.totales.total }.thenByDescending { it.id })
        OrdenPedidos.MENOR_TOTAL -> filtrados.sortedWith(compareBy<PedidoRegistrado> { it.totales.total }.thenByDescending { it.id })
    }
}

// ===================== Textos de cada tarjeta =====================

// Texto del botón que avanza el pedido según su estado actual (EFT: el retiro en el local
// pasa de Listo a Entregado).
fun textoAccionAvanzar(estado: EstadoPedido, retiro: Boolean = false): String? = when (estado) {
    EstadoPedido.EN_PREPARACION -> "Marcar listo"
    EstadoPedido.LISTO -> if (retiro) "Entregar en el local" else "Enviar a reparto"
    EstadoPedido.EN_CAMINO -> "Confirmar entrega"
    EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO -> null
}

fun descripcionEstado(pedido: PedidoRegistrado): String =
    if (pedido.estado == EstadoPedido.EN_CAMINO && pedido.repartidor != null) {
        "${pedido.estado.etiqueta} con ${pedido.repartidor}"
    } else {
        pedido.estado.etiqueta
    }

// "Despacho a Av. Providencia 123 · 20:30" o "Retiro en el local · lo antes posible".
fun descripcionEntrega(pedido: PedidoRegistrado): String {
    val donde = when (pedido.entrega.tipo) {
        TipoEntrega.DESPACHO -> "Despacho a ${pedido.direccionEntrega}"
        TipoEntrega.RETIRO -> TipoEntrega.RETIRO.etiqueta
    }
    val cuando = pedido.entrega.horaProgramada?.let { "a las ${formatearHora(it)}" } ?: "lo antes posible"
    return "$donde · $cuando"
}

// Texto que se comparte con otra app (correo, mensajería...).
fun textoCompartir(pedido: PedidoRegistrado): String = buildString {
    appendLine("Pedido N° ${pedido.id} — Pizzería")
    appendLine("Cliente: ${pedido.cliente.nombre}")
    appendLine("Entrega: ${descripcionEntrega(pedido)}")
    for (linea in pedido.lineas) appendLine("• ${linea.cantidad} x ${linea.descripcion}")
    appendLine("Total: ${formatearCLP(pedido.totales.total)}")
    append("Estado: ${descripcionEstado(pedido)}")
    if (pedido.notas != null) append("\nNotas: ${pedido.notas}")
}

data class FilaPedido(
    val id: Int,
    val numero: String,           // "Pedido N° 1003"
    val cliente: String,          // título de la tarjeta
    val estado: String,           // descripción breve: "En camino con Pedro"
    val entrega: String,          // EFT: "Despacho a ... · 20:30"
    val detalle: String,          // productos (y origen si es combinado) · total
    val accionAvanzar: String?,   // texto del botón para pasar al estado siguiente; null = estado final
    val puedeCancelar: Boolean,
    val puedeEliminar: Boolean,   // EFT: solo entregados o cancelados
    val textoCompartir: String,   // lo que se envía con el intent implícito ACTION_SEND
    val seguimiento: List<String> = emptyList() // EFT: eventos del pedido, más recientes primero
)

// "15-12-2026 14:32 · Pedido N° 1003: Listo → En camino con Pedro. (Administración)"
fun lineaSeguimiento(evento: Evento): String =
    "${formatearMomento(evento.momento)} · ${evento.descripcion} (${evento.autor})"

fun filaPedido(pedido: PedidoRegistrado, seguimiento: List<String> = emptyList()): FilaPedido {
    val productos = pedido.lineas.joinToString { "${it.cantidad} x ${it.descripcion}" }
    val origen = if (pedido.esCombinado) " (combinado: " + pedido.pedidosOrigen.joinToString(" + ") { "N° $it" } + ")" else ""
    return FilaPedido(
        id = pedido.id,
        numero = "Pedido N° ${pedido.id}",
        cliente = pedido.cliente.nombre,
        estado = descripcionEstado(pedido),
        entrega = descripcionEntrega(pedido),
        detalle = "$productos$origen · ${formatearCLP(pedido.totales.total)}",
        accionAvanzar = textoAccionAvanzar(pedido.estado, retiro = pedido.entrega.tipo == TipoEntrega.RETIRO),
        puedeCancelar = pedido.estado.sePuedeCancelar,
        puedeEliminar = pedido.estado.esFinal,
        textoCompartir = textoCompartir(pedido),
        seguimiento = seguimiento
    )
}
