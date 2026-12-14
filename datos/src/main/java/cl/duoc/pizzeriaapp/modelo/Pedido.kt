package cl.duoc.pizzeriaapp.modelo

import cl.duoc.pizzeriaapp.promociones.esPromocionable
import cl.duoc.pizzeriaapp.promociones.estaEnPeriodoPromocion
import cl.duoc.pizzeriaapp.promociones.promocion
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import cl.duoc.pizzeriaapp.utilidades.formatearFecha
import cl.duoc.pizzeriaapp.utilidades.formatearHora
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.roundToInt

// ===================== Constantes de negocio =====================
// Supuestos:
// - Los precios del catálogo son netos y el IVA (19 %) se suma después de los descuentos.
// - El descuento por cantidad y el de promoción se calculan sobre el subtotal
//   original y se suman (no se aplican uno encima del otro).
const val TASA_IVA = 0.19
const val TASA_DESCUENTO = 0.10
const val MIN_PIZZAS_DESCUENTO = 3 // el descuento aplica con MÁS de 3 pizzas

// Unidades permitidas por línea y por pedido completo (pizzas, bebidas y extras).
val RANGO_UNIDADES = 1..100

// ===================== Estado del pedido =====================
enum class EstadoPedido(val etiqueta: String) {
    EN_PREPARACION("En preparación"),
    LISTO("Listo"),
    EN_CAMINO("En camino"),
    ENTREGADO("Entregado"),
    CANCELADO("Cancelado");

    // Un pedido entregado o cancelado ya no cambia de estado.
    val esFinal: Boolean get() = this == ENTREGADO || this == CANCELADO

    // Solo se cancela antes de salir a reparto.
    val sePuedeCancelar: Boolean get() = this == EN_PREPARACION || this == LISTO
}

// ===================== Tamaño (EFT) =====================
// El precio del catálogo es el de la pizza mediana; los otros tamaños lo multiplican por un
// factor, igual que los ingredientes que consumen. Solo las pizzas tienen tamaño (los combos
// traen una pizza mediana).
enum class Tamano(val etiqueta: String, val factor: Double) {
    INDIVIDUAL("Individual", 0.75),
    MEDIANA("Mediana", 1.0),
    FAMILIAR("Familiar", 1.5)
}

fun Producto.admiteTamano(): Boolean = this is Pizza

// ===================== Preferencia de entrega (EFT) =====================
enum class TipoEntrega(val etiqueta: String) {
    DESPACHO("Despacho a domicilio"),
    RETIRO("Retiro en el local")
}

// direccion: null = la del cliente. horaProgramada: null = lo antes posible.
data class PreferenciaEntrega(
    val tipo: TipoEntrega = TipoEntrega.DESPACHO,
    val direccion: String? = null,
    val horaProgramada: LocalTime? = null
)

// Horario en que se puede programar una entrega y anticipación mínima.
val HORA_APERTURA: LocalTime = LocalTime.of(12, 0)
val HORA_CIERRE: LocalTime = LocalTime.of(23, 0)
const val MINUTOS_ANTICIPACION = 30L

// Error de una hora programada para hoy (null = válida). ahora: hora actual del teléfono.
fun errorHoraProgramada(hora: LocalTime, ahora: LocalTime): String? = when {
    hora < HORA_APERTURA || hora > HORA_CIERRE ->
        "La hora debe estar entre ${formatearHora(HORA_APERTURA)} y ${formatearHora(HORA_CIERRE)}."
    ahora > HORA_CIERRE.minusMinutes(MINUTOS_ANTICIPACION) || hora < ahora.plusMinutes(MINUTOS_ANTICIPACION) ->
        "Programa la entrega con al menos $MINUTOS_ANTICIPACION minutos de anticipación."
    else -> null
}

// Una línea del pedido: un producto, cuántas unidades y (EFT) el tamaño si es pizza.
class LineaPedido(val producto: Producto, val cantidad: Int, val tamano: Tamano = Tamano.MEDIANA) {
    init {
        require(cantidad in RANGO_UNIDADES) {
            "La cantidad debe estar entre ${RANGO_UNIDADES.first} y ${RANGO_UNIDADES.last} (se recibió $cantidad)."
        }
        require(tamano == Tamano.MEDIANA || producto.admiteTamano()) {
            "Solo las pizzas tienen tamaño ('${producto.nombre}' no)."
        }
    }

    val precioUnitario: Int get() = (producto.precio * tamano.factor).roundToInt()
    val subtotal: Int get() = precioUnitario * cantidad
    val pizzas: Int get() = producto.pizzasIncluidas * cantidad

    // Ingredientes que consume la línea completa. Se redondea hacia arriba: una pizza
    // individual con 1 unidad de queso igual usa 1 (no hay medias unidades en el inventario).
    val ingredientesConsumidos: Map<String, Int>
        get() = producto.ingredientes.mapValues { (_, porUnidad) -> ceil(porUnidad * tamano.factor).toInt() * cantidad }

    // "Pepperoni familiar" o "Coca-Cola 1,5 L".
    val descripcion: String
        get() = if (producto.admiteTamano()) "${producto.nombre} ${tamano.etiqueta.lowercase()}" else producto.nombre
}

// ===================== Totales =====================
data class Totales(
    val subtotal: Int,
    val descuentoCantidad: Int,
    val descuentoPromocion: Int,
    val impuesto: Int,
    val total: Int
)

// Calcula subtotal, descuentos, IVA y total.
// - Descuento por cantidad: 10 % del subtotal con más de 3 pizzas (pizzas y combos cuentan como pizza).
// - Descuento de promoción: solo si la fecha está en el período, y solo sobre los
//   productos cuya clase tiene @Promocionable (se detecta con reflection).
fun calcularTotalPedido(lineas: List<LineaPedido>, fecha: LocalDate): Totales {
    val subtotal = lineas.sumOf { it.subtotal }
    val cantidadPizzas = lineas.sumOf { it.pizzas }

    val descuentoCantidad =
        if (cantidadPizzas > MIN_PIZZAS_DESCUENTO) (subtotal * TASA_DESCUENTO).roundToInt() else 0

    val descuentoPromocion = if (estaEnPeriodoPromocion(fecha)) {
        lineas.sumOf { linea ->
            val promo = linea.producto.promocion()
            if (promo == null) 0 else (linea.subtotal * promo.porcentaje / 100.0).roundToInt()
        }
    } else 0

    val base = subtotal - descuentoCantidad - descuentoPromocion
    val impuesto = (base * TASA_IVA).roundToInt()
    val total = base + impuesto

    require(total > 0) { "Costo de pedido no válido: el total debe ser mayor que 0." }
    return Totales(subtotal, descuentoCantidad, descuentoPromocion, impuesto, total)
}

// "2 x Pepperoni familiar, 1 x Bebida cola 1,5 L" (EFT: registro de actividad y avisos).
fun Pedido.resumenLineas(): String = lineas.joinToString { "${it.cantidad} x ${it.descripcion}" }

// ===================== Pedido =====================
class Pedido(
    val id: Int,
    val cliente: Cliente,
    val lineas: List<LineaPedido>,
    val fecha: LocalDate,
    val notas: String?, // opcional
    val pedidosOrigen: List<Int> = emptyList(), // N° de los pedidos que se combinaron (vacío si es original)
    val entrega: PreferenciaEntrega = PreferenciaEntrega() // EFT
) {
    var estado: EstadoPedido = EstadoPedido.EN_PREPARACION
        private set
    var repartidor: Repartidor? = null
        internal set // solo lo asigna Repartidor.entregarPedido()

    init {
        require(lineas.isNotEmpty()) { "El pedido debe tener al menos un producto." }
        require(totalUnidades in RANGO_UNIDADES) {
            "El pedido debe tener entre ${RANGO_UNIDADES.first} y ${RANGO_UNIDADES.last} unidades (tiene $totalUnidades)."
        }
    }

    // Dirección a la que se despacha (null si el cliente retira en el local).
    val direccionEntrega: String?
        get() = if (entrega.tipo == TipoEntrega.RETIRO) null else entrega.direccion ?: cliente.direccion

    val totalUnidades: Int get() = lineas.sumOf { it.cantidad }
    val cantidadPizzas: Int get() = lineas.sumOf { it.pizzas }

    fun calcularTotal(): Totales = calcularTotalPedido(lineas, fecha)

    val esCombinado: Boolean get() = pedidosOrigen.isNotEmpty()

    // ===================== Sobrecarga del operador + =====================
    // pedidoA + pedidoB devuelve un pedido nuevo con los productos de ambos.
    // - Solo se combinan pedidos del mismo cliente (== usa Cliente.equals),
    //   con la misma fecha y que sigan en preparación.
    // - Las líneas del mismo producto se agrupan (groupBy usa Producto.equals/hashCode)
    //   y se suman sus cantidades.
    // - El total se recalcula con calcularTotal(), incluidos los descuentos.
    // - El pedido resultante conserva el N° del primero.
    operator fun plus(otro: Pedido): Pedido {
        require(this !== otro) { "No se puede combinar un pedido consigo mismo." }
        require(cliente == otro.cliente) { "Solo se pueden combinar pedidos del mismo cliente." }
        require(fecha == otro.fecha) {
            "Solo se pueden combinar pedidos con la misma fecha (${formatearFecha(fecha)} y ${formatearFecha(otro.fecha)})."
        }
        require(estado == EstadoPedido.EN_PREPARACION && otro.estado == EstadoPedido.EN_PREPARACION) {
            "Solo se pueden combinar pedidos que estén en preparación."
        }

        // EFT: se agrupa por producto y tamaño (una pizza mediana y una familiar son líneas distintas).
        val lineasCombinadas = (lineas + otro.lineas)
            .groupBy { it.producto to it.tamano }
            .map { (clave, lineasDelProducto) -> // desestructuración de Map.Entry
                val (producto, tamano) = clave
                LineaPedido(producto, lineasDelProducto.sumOf { it.cantidad }, tamano)
            }
        val notasCombinadas = listOfNotNull(notas, otro.notas).joinToString(" | ").ifEmpty { null }
        val origen = (if (esCombinado) pedidosOrigen else listOf(id)) +
                (if (otro.esCombinado) otro.pedidosOrigen else listOf(otro.id))

        return Pedido(id, cliente, lineasCombinadas, fecha, notasCombinadas, origen, entrega) // entrega del primero
    }

    // ===================== Desestructuración =====================
    // val (cliente, productos, total) = pedido
    operator fun component1(): Cliente = cliente
    operator fun component2(): List<LineaPedido> = lineas
    operator fun component3(): Int = calcularTotal().total

    // Productos del pedido cuya clase está anotada con @Promocionable.
    fun productosPromocionables(): List<Producto> =
        lineas.map { it.producto }.filter { it.esPromocionable() }

    // Solo permite avanzar al estado siguiente:
    // En preparación -> Listo -> En camino -> Entregado.
    // También permite cancelar mientras el pedido no haya salido a reparto.
    // Devuelve false si el cambio no está permitido.
    fun cambiarEstado(nuevo: EstadoPedido): Boolean {
        val permitido = when {
            nuevo == EstadoPedido.CANCELADO -> estado.sePuedeCancelar
            estado == EstadoPedido.EN_PREPARACION -> nuevo == EstadoPedido.LISTO
            // EFT: si el cliente retira en el local, de Listo pasa directo a Entregado.
            estado == EstadoPedido.LISTO -> nuevo == siguienteDeListo
            estado == EstadoPedido.EN_CAMINO -> nuevo == EstadoPedido.ENTREGADO
            else -> false // ENTREGADO y CANCELADO son estados finales
        }
        if (permitido) estado = nuevo
        return permitido
    }

    // Reconstruye un pedido leído de la base de datos (EFT): fija el estado y el repartidor
    // guardados sin pasar por las transiciones, que ya se validaron cuando ocurrieron.
    // internal: solo la capa de datos de este módulo puede usarlo.
    internal fun restaurar(estadoGuardado: EstadoPedido, repartidorAsignado: Repartidor?) {
        estado = estadoGuardado
        repartidor = repartidorAsignado
    }

    val siguienteDeListo: EstadoPedido
        get() = if (entrega.tipo == TipoEntrega.RETIRO) EstadoPedido.ENTREGADO else EstadoPedido.EN_CAMINO

    fun estaCompletado(): Boolean = estado == EstadoPedido.ENTREGADO

    fun generarResumen(): String {
        val (subtotal, descuentoCantidad, descuentoPromocion, impuesto, total) = calcularTotal() // desestructuración de Totales
        val (nombreCliente, correoCliente, telefonoCliente) = cliente // desestructuración de Cliente
        val detalleProductos = lineas.joinToString("\n") { linea ->
            val marca = if (linea.producto.esPromocionable()) " ★" else ""
            "  ${linea.cantidad} x ${linea.descripcion} = ${formatearCLP(linea.subtotal)}$marca"
        }
        val estadoPromocion = if (estaEnPeriodoPromocion(fecha)) "vigente" else "no vigente"
        return """
            |PEDIDO N° $id — ${formatearFecha(fecha)}
            |Origen: ${if (esCombinado) "combinado de " + pedidosOrigen.joinToString(" + ") { "N° $it" } else "pedido original"}
            |Cliente: $nombreCliente
            |  $correoCliente | $telefonoCliente
            |  ${cliente.direccion}
            |Productos (★ = promocionable):
            |$detalleProductos
            |Subtotal:          ${formatearCLP(subtotal)}
            |Dcto. cantidad:   -${formatearCLP(descuentoCantidad)}
            |Dcto. promoción:  -${formatearCLP(descuentoPromocion)} ($estadoPromocion)
            |IVA (${(TASA_IVA * 100).roundToInt()} %):         ${formatearCLP(impuesto)}
            |TOTAL:             ${formatearCLP(total)}
            |Estado: ${estado.etiqueta} | Repartidor: ${repartidor?.nombre ?: "sin asignar"}
            |Notas: ${notas ?: "sin notas"}
        """.trimMargin()
    }
}