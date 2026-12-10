package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.inventario.Inventario
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import java.time.LocalDate

const val MAX_PEDIDOS_DIA = 50
const val PRIMER_ID_PEDIDO = 1001

// Historial de combinaciones (a + b = resultado).
data class Combinacion(val primero: Pedido, val segundo: Pedido, val resultado: Pedido)

// Resultado de registrar un pedido: o se guardó, o faltaron ingredientes.
sealed interface ResultadoRegistro {
    data class Registrado(val pedido: Pedido) : ResultadoRegistro
    data class SinIngredientes(val faltantes: Map<String, Int>) : ResultadoRegistro
}

// Responsabilidad única: los pedidos del día (registrar, buscar y combinar).
// Depende del inventario porque un pedido solo se guarda si alcanzan los ingredientes.
class RegistroPedidos(private val inventario: Inventario) {

    private val pedidos = mutableListOf<Pedido>()
    private val combinaciones = mutableListOf<Combinacion>()

    var siguienteId = PRIMER_ID_PEDIDO
        private set

    val cantidad: Int get() = pedidos.size

    fun todos(): List<Pedido> = pedidos.toList()

    val historialCombinaciones: List<Combinacion> get() = combinaciones.toList()

    fun buscar(id: Int): Pedido? = pedidos.find { it.id == id }

    // Crea el pedido, valida su costo y, si alcanzan los ingredientes, los descuenta y lo guarda.
    // Lanza IllegalArgumentException si los datos del pedido no son válidos
    // e IllegalStateException si ya se alcanzó el máximo de pedidos del día.
    fun registrar(cliente: Cliente, lineas: List<LineaPedido>, fecha: LocalDate, notas: String?): ResultadoRegistro {
        check(pedidos.size < MAX_PEDIDOS_DIA) { "Se alcanzó el máximo de $MAX_PEDIDOS_DIA pedidos del día." }
        val pedido = Pedido(siguienteId, cliente, lineas, fecha, notas)
        pedido.calcularTotal() // valida que el costo sea correcto antes de tocar el inventario

        val faltantes = inventario.prepararLote(pedido.lineas, "Pedido N° ${pedido.id}")
        if (faltantes.isNotEmpty()) return ResultadoRegistro.SinIngredientes(faltantes)

        pedidos.add(pedido)
        siguienteId++
        return ResultadoRegistro.Registrado(pedido)
    }

    // Combina con el operador +, reemplaza el primero por el resultado y elimina el segundo.
    // Lanza IllegalArgumentException si los pedidos no existen o no se pueden combinar.
    fun combinar(idA: Int, idB: Int): Pedido {
        val pedidoA = requireNotNull(buscar(idA)) { "No existe el pedido N° $idA." }
        val pedidoB = requireNotNull(buscar(idB)) { "No existe el pedido N° $idB." }

        val combinado = pedidoA + pedidoB // operador + sobrecargado
        pedidos[pedidos.indexOf(pedidoA)] = combinado
        pedidos.remove(pedidoB)
        combinaciones.add(Combinacion(pedidoA, pedidoB, combinado))

        // Trazabilidad: el pedido combinado no vuelve a descontar ingredientes,
        // porque ya se descontaron al registrar cada pedido de origen.
        inventario.registrarSinConsumo(
            "Pedido N° ${combinado.id} = N° ${pedidoA.id} + N° ${pedidoB.id} " +
                    "(sin consumo adicional: ya descontado en los pedidos de origen)"
        )
        return combinado
    }

    // Cancela un pedido que todavía no sale a reparto. Los ingredientes no se devuelven al
    // inventario: se descontaron al registrar el pedido y se asume que ya se usaron.
    // Lanza IllegalArgumentException si no existe e IllegalStateException si ya no se puede cancelar.
    fun cancelar(id: Int): Pedido {
        val pedido = requireNotNull(buscar(id)) { "No existe el pedido N° $id." }
        check(pedido.cambiarEstado(EstadoPedido.CANCELADO)) {
            "El pedido N° $id no se puede cancelar: está ${pedido.estado.etiqueta.lowercase()}."
        }
        return pedido
    }

    // Los pedidos cancelados no suman a lo vendido.
    fun totalVendido(): Int =
        pedidos.filter { it.estado != EstadoPedido.CANCELADO }.sumOf { it.calcularTotal().total }
}
