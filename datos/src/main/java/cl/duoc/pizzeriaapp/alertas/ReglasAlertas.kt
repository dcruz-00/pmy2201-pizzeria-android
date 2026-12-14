package cl.duoc.pizzeriaapp.alertas

import cl.duoc.pizzeriaapp.inventario.NivelStock
import cl.duoc.pizzeriaapp.inventario.nivelStock
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.promociones.FIN_PROMOCION
import cl.duoc.pizzeriaapp.promociones.NOMBRE_PROMOCION
import cl.duoc.pizzeriaapp.promociones.estaEnPeriodoPromocion
import cl.duoc.pizzeriaapp.utilidades.formatearFecha
import cl.duoc.pizzeriaapp.utilidades.formatearHora
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

// ===================== Notificaciones automáticas (EFT) =====================
// Reglas que deciden QUÉ avisar. Son funciones puras (sin Android, sin base de datos): reciben
// los pedidos, el stock y la hora, y devuelven las alertas. Así se prueban con JUnit. Quién las
// muestra (WorkManager + notificación) y cómo se evita repetirlas está en otras capas.

const val MINUTOS_PEDIDO_ATRASADO = 20L     // en preparación por más de esto
const val MINUTOS_LISTO_SIN_SALIR = 15L     // listo por más de esto sin salir a reparto ni retirarse
const val MINUTOS_AVISO_PROGRAMADA = 30L    // aviso antes de la hora programada

enum class TipoAlerta { PEDIDO_ATRASADO, LISTO_SIN_SALIR, ENTREGA_PROGRAMADA, STOCK_BAJO, LISTO_PARA_RETIRO, PROMOCION }

// clave: identifica la alerta para no repetirla. Incluye lo que, si cambia, merece un aviso
// nuevo (por ejemplo el momento del último cambio de estado).
// destinatario: rol que debe verla. clienteId: si es para un cliente, cuál (null = todos).
data class Alerta(
    val tipo: TipoAlerta,
    val clave: String,
    val titulo: String,
    val texto: String,
    val destinatario: Rol,
    val pedidoId: Int? = null,
    val clienteId: Long? = null
)

private const val MS_POR_MINUTO = 60_000L

// productosEnPromocion: descripcionPromocion del catálogo ("Primavera 20 %, ...").
fun evaluarAlertas(
    pedidos: List<PedidoRegistrado>,
    stock: Map<String, Int>,
    productosEnPromocion: String,
    ahora: Long,
    zona: ZoneId = ZoneId.systemDefault()
): List<Alerta> = buildList {
    val momento = LocalDateTime.ofInstant(Instant.ofEpochMilli(ahora), zona)
    val hoy = momento.toLocalDate()

    for (pedido in pedidos) {
        val minutosEnEstado = (ahora - pedido.ultimoCambio) / MS_POR_MINUTO
        val id = pedido.id

        // 1. Atrasado en cocina.
        if (pedido.estado == EstadoPedido.EN_PREPARACION && minutosEnEstado > MINUTOS_PEDIDO_ATRASADO) {
            add(
                Alerta(
                    TipoAlerta.PEDIDO_ATRASADO, "atrasado-$id-${pedido.ultimoCambio}",
                    "Pedido N° $id atrasado",
                    "Lleva $minutosEnEstado minutos en preparación (${pedido.cliente.nombre}).",
                    Rol.PERSONAL, id, pedido.cliente.id
                )
            )
        }

        // 2. Listo pero sin salir (despacho) o sin retirar (retiro): personal.
        if (pedido.estado == EstadoPedido.LISTO && minutosEnEstado > MINUTOS_LISTO_SIN_SALIR) {
            val accion = if (pedido.entrega.tipo == TipoEntrega.RETIRO) "el cliente no lo retira" else "no sale a reparto"
            add(
                Alerta(
                    TipoAlerta.LISTO_SIN_SALIR, "listo-$id-${pedido.ultimoCambio}",
                    "Pedido N° $id esperando",
                    "Está listo hace $minutosEnEstado minutos y $accion.",
                    Rol.PERSONAL, id, pedido.cliente.id
                )
            )
        }

        // 3. Entrega programada para hoy en los próximos 30 minutos y todavía no sale.
        val hora = pedido.entrega.horaProgramada
        if (hora != null && pedido.fecha == hoy && !pedido.estado.esFinal && pedido.estado != EstadoPedido.EN_CAMINO) {
            val faltan = Duration.between(momento.toLocalTime(), hora).toMinutes()
            if (faltan in 0..MINUTOS_AVISO_PROGRAMADA) {
                add(
                    Alerta(
                        TipoAlerta.ENTREGA_PROGRAMADA, "programada-$id",
                        "Entrega programada: pedido N° $id",
                        "Debe entregarse a las ${formatearHora(hora)} (en $faltan min) y está ${pedido.estado.etiqueta.lowercase()}.",
                        Rol.PERSONAL, id, pedido.cliente.id
                    )
                )
            }
        }

        // 4. Para el cliente: su pedido de retiro está listo.
        if (pedido.estado == EstadoPedido.LISTO && pedido.entrega.tipo == TipoEntrega.RETIRO) {
            add(
                Alerta(
                    TipoAlerta.LISTO_PARA_RETIRO, "retiro-$id",
                    "Tu pedido N° $id está listo",
                    "${pedido.cliente.nombre}, ya puedes retirarlo en el local.",
                    Rol.CLIENTE, id, pedido.cliente.id
                )
            )
        }
    }

    // 5. Stock bajo o agotado. La clave incluye la cantidad: si baja más, se vuelve a avisar.
    for ((ingrediente, cantidad) in stock) {
        val nivel = nivelStock(cantidad)
        if (nivel != NivelStock.NORMAL) {
            val estado = if (nivel == NivelStock.AGOTADO) "agotado" else "bajo ($cantidad)"
            add(
                Alerta(
                    TipoAlerta.STOCK_BAJO, "stock-$ingrediente-$cantidad",
                    "Stock $estado: $ingrediente",
                    "Repón $ingrediente para no rechazar pedidos.",
                    Rol.PERSONAL
                )
            )
        }
    }

    // 6. Promoción vigente: una vez al día, para los clientes.
    if (estaEnPeriodoPromocion(hoy) && productosEnPromocion.isNotEmpty()) {
        add(
            Alerta(
                TipoAlerta.PROMOCION, "promo-$hoy",
                NOMBRE_PROMOCION,
                "Descuentos hasta el ${formatearFecha(FIN_PROMOCION)}: $productosEnPromocion.",
                Rol.CLIENTE
            )
        )
    }
}
