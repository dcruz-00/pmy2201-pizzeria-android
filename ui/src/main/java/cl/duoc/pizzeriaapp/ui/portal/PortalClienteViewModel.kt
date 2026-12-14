package cl.duoc.pizzeriaapp.ui.portal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.CategoriaEvento
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Evento
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.promociones.FIN_PROMOCION
import cl.duoc.pizzeriaapp.promociones.NOMBRE_PROMOCION
import cl.duoc.pizzeriaapp.promociones.estaEnPeriodoPromocion
import cl.duoc.pizzeriaapp.promociones.promocion
import cl.duoc.pizzeriaapp.repositorio.AutenticacionRepository
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.EventoRepository
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.ui.clientes.resumenCompras
import cl.duoc.pizzeriaapp.ui.pedidos.descripcionEntrega
import cl.duoc.pizzeriaapp.ui.pedidos.descripcionEstado
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import cl.duoc.pizzeriaapp.utilidades.formatearFecha
import cl.duoc.pizzeriaapp.utilidades.formatearMomento
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import kotlin.math.roundToInt

// ===================== Portal del cliente (EFT) =====================
// Lo que ve un cliente al iniciar sesión: sus pedidos en curso con su avance, su historial,
// las promociones vigentes y sus datos. Solo lectura: los pedidos los registra el personal.

// Etapas que recorre un pedido según su entrega (para la barra de avance).
fun etapasDe(tipo: TipoEntrega): List<EstadoPedido> = when (tipo) {
    TipoEntrega.DESPACHO -> listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO, EstadoPedido.EN_CAMINO, EstadoPedido.ENTREGADO)
    TipoEntrega.RETIRO -> listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO, EstadoPedido.ENTREGADO)
}

// Avance de 0 a 1: en preparación ya cuenta como primer paso (el pedido existe).
fun avancePedido(pedido: PedidoRegistrado): Float {
    val etapas = etapasDe(pedido.entrega.tipo)
    val indice = etapas.indexOf(pedido.estado)
    return if (indice < 0) 0f else (indice + 1).toFloat() / etapas.size
}

data class PedidoCliente(
    val id: Int,
    val titulo: String,            // "Pedido N° 1004 · 15-12-2026"
    val estado: String,            // "En camino con Pedro"
    val avance: Float,             // 0..1 para la barra
    val etapas: String,            // "En preparación › Listo › En camino › Entregado"
    val entrega: String,
    val detalle: String,           // productos · total
    val seguimiento: List<String>  // "15-12-2026 14:32 · Listo → En camino con Pedro." (más recientes primero)
)

data class PromocionCliente(val producto: String, val antes: String, val ahora: String, val porcentaje: Int)

data class EstadoPortal(
    val cliente: UsuarioSesion,
    val datos: Cliente?,                       // null si el cliente ya no existe
    val enCurso: List<PedidoCliente>,
    val historial: List<PedidoCliente>,
    val resumen: String,                       // "3 pedidos · $45.000 en compras"
    val promocionVigente: String?,             // "Temporada de verano: hasta el 28-02-2027" (null = no hay)
    val promociones: List<PromocionCliente>,
    val seguimientoAbierto: Set<Int>
)

fun pedidoCliente(pedido: PedidoRegistrado, eventos: List<Evento>): PedidoCliente = PedidoCliente(
    id = pedido.id,
    titulo = "Pedido N° ${pedido.id} · ${formatearFecha(pedido.fecha)}",
    estado = descripcionEstado(pedido),
    avance = avancePedido(pedido),
    etapas = etapasDe(pedido.entrega.tipo).joinToString(" › ") { it.etiqueta },
    entrega = descripcionEntrega(pedido),
    detalle = "${pedido.lineas.joinToString { "${it.cantidad} x ${it.descripcion}" }} · ${formatearCLP(pedido.totales.total)}",
    // Para el cliente: solo eventos de pedidos (no alertas internas del local) y sin quién hizo
    // cada cambio. "Cambio de estado: Listo → En camino con Pedro."
    seguimiento = eventos.filter { it.tipo.categoria == CategoriaEvento.PEDIDOS }.map {
        "${formatearMomento(it.momento)} · ${it.tipo.etiqueta}: ${it.descripcion.substringAfter(": ", it.descripcion)}"
    }
)

// Productos anotados con @Promocionable con su precio de catálogo y el precio con descuento.
fun promocionesDe(productos: List<Producto>): List<PromocionCliente> = productos.mapNotNull { producto ->
    val promo = producto.promocion() ?: return@mapNotNull null
    val conDescuento = (producto.precio * (100 - promo.porcentaje) / 100.0).roundToInt()
    PromocionCliente(producto.nombre, formatearCLP(producto.precio), formatearCLP(conDescuento), promo.porcentaje)
}

// hoy es parámetro para que las pruebas fijen la fecha.
class PortalClienteViewModel(
    autenticacion: AutenticacionRepository,
    clientes: ClienteRepository,
    pedidos: PedidoRepository,
    productos: ProductoRepository,
    eventos: EventoRepository,
    private val hoy: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val abiertos = MutableStateFlow(emptySet<Int>())

    // null mientras se carga o si no hay sesión (la Activity vuelve al acceso).
    val estado: StateFlow<EstadoPortal?> =
        combine(
            combine(autenticacion.sesion, clientes.clientes) { sesion, lista -> sesion to lista },
            pedidos.pedidos, productos.productos, eventos.eventos, abiertos
        ) { (sesion, listaClientes), listaPedidos, listaProductos, listaEventos, seguimiento ->
            val usuario = sesion ?: return@combine null
            val clienteId = usuario.clienteId
            // Solo los pedidos de este cliente: el filtro está en el ViewModel, que es lo único
            // que este rol puede ver (las pantallas del personal ni se abren con su sesión).
            val propios = listaPedidos.filter { it.cliente.id == clienteId }.sortedByDescending { it.id }
            val eventosPorPedido = listaEventos.filter { it.clienteId == clienteId }.groupBy { it.pedidoId }
            fun fila(p: PedidoRegistrado) = pedidoCliente(p, eventosPorPedido[p.id].orEmpty())
            val resumen = resumenCompras(propios)
            EstadoPortal(
                cliente = usuario,
                datos = listaClientes.firstOrNull { it.id == clienteId },
                enCurso = propios.filter { !it.estado.esFinal }.map(::fila),
                historial = propios.filter { it.estado.esFinal }.map(::fila),
                resumen = "${if (resumen.pedidos == 1) "1 pedido" else "${resumen.pedidos} pedidos"} · " +
                        "${formatearCLP(resumen.gastado)} en compras",
                promocionVigente = if (estaEnPeriodoPromocion(hoy())) "$NOMBRE_PROMOCION: hasta el ${formatearFecha(FIN_PROMOCION)}" else null,
                promociones = promocionesDe(listaProductos),
                seguimientoAbierto = seguimiento
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    fun alternarSeguimiento(id: Int) = abiertos.update { if (id in it) it - id else it + id }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer {
                PortalClienteViewModel(datos.autenticacion, datos.clientes, datos.pedidos, datos.productos, datos.eventos)
            }
        }
    }
}
