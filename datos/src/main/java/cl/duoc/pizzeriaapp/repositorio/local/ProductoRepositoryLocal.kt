package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.EstadoInventario
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class ProductoRepositoryLocal(fuente: FuenteDatosLocal) : ProductoRepository {

    override val productos: Flow<List<Producto>> =
        fuente.instantanea.map { it.productos }.distinctUntilChanged()

    // Cambia cuando se registra o combina un pedido (descuenta o deja constancia en el inventario).
    override val inventario: Flow<EstadoInventario> =
        fuente.instantanea.map { it.inventario }.distinctUntilChanged()
}
