package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.inventario.MovimientoInventario
import cl.duoc.pizzeriaapp.modelo.Producto
import kotlinx.coroutines.flow.Flow

// Stock actual y movimientos (del más antiguo al más reciente).
data class EstadoInventario(
    val stock: Map<String, Int>,
    val movimientos: List<MovimientoInventario>
)

// Contrato de acceso al catálogo y al inventario (solo consulta).
interface ProductoRepository {
    val productos: Flow<List<Producto>>
    val inventario: Flow<EstadoInventario>
}
