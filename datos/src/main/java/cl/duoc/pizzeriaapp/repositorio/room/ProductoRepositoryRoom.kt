package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.inventario.MovimientoInventario
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.EstadoInventario
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal class ProductoRepositoryRoom(fuente: FuenteDatosRoom) : ProductoRepository {

    private val dao = fuente.bd.inventario()

    // El catálogo está definido en el código (clases de producto con @Promocionable), no en
    // la base de datos: no cambia mientras la app corre.
    override val productos: Flow<List<Producto>> = flowOf(fuente.catalogo.todos())

    // Stock y movimientos son dos tablas que cambian juntas (al registrar un pedido): se
    // observan y leen juntas para no mostrar un movimiento nuevo con el stock anterior.
    override val inventario: Flow<EstadoInventario> =
        fuente.observarTablas("inventario", "movimientos_inventario") {
            EstadoInventario(
                dao.stock().associate { it.ingrediente to it.cantidad },
                dao.movimientos().map { MovimientoInventario(it.descripcion, it.cambios) }
            )
        }
}
