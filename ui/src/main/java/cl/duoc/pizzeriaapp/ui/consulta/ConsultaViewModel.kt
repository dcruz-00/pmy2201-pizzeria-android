package cl.duoc.pizzeriaapp.ui.consulta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.inventario.MovimientoInventario
import cl.duoc.pizzeriaapp.inventario.NivelStock
import cl.duoc.pizzeriaapp.inventario.nivelStock
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.ui.comun.nombreVisible
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

const val MOVIMIENTOS_VISIBLES = 5

// Filas ya preparadas para mostrarse: solo textos. La pantalla no calcula nada.
data class FilaProducto(val nombre: String, val precio: String, val categoria: String)
data class FilaStock(val ingrediente: String, val cantidad: String, val enAlerta: Boolean)

data class EstadoConsulta(
    val productos: List<FilaProducto>,
    val stock: List<FilaStock>,
    val ultimosMovimientos: List<String> // el más reciente primero
)

// ViewModel de la pantalla de productos: catálogo e inventario (solo consulta).
class ConsultaViewModel(repositorio: ProductoRepository) : ViewModel() {

    // Se actualiza solo cuando un pedido descuenta ingredientes.
    val estado: StateFlow<EstadoConsulta?> =
        combine(repositorio.productos, repositorio.inventario) { productos, inventario ->
            EstadoConsulta(
                productos = productos.map { it.aFila() },
                stock = inventario.stock.map { (ingrediente, cantidad) -> filaStock(ingrediente, cantidad) },
                ultimosMovimientos = inventario.movimientos.takeLast(MOVIMIENTOS_VISIBLES).reversed().map { it.aTexto() }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    private fun Producto.aFila() = FilaProducto(nombreVisible(), formatearCLP(precio), categoria.etiqueta)

    // El nivel (normal, bajo, agotado) lo decide el modelo; aquí solo se elige el texto.
    private fun filaStock(ingrediente: String, cantidad: Int): FilaStock {
        val alerta = when (nivelStock(cantidad)) {
            NivelStock.NORMAL -> null
            NivelStock.BAJO -> "stock bajo"
            NivelStock.AGOTADO -> "agotado"
        }
        val texto = if (alerta == null) "$cantidad" else "$cantidad ($alerta)"
        return FilaStock(ingrediente, texto, enAlerta = alerta != null)
    }

    private fun MovimientoInventario.aTexto(): String {
        val detalle = cambios.entries
            .joinToString { (ingrediente, cambio) -> "$ingrediente $cambio" }
            .ifEmpty { "sin cambios de stock" }
        return "$descripcion: $detalle"
    }

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { ConsultaViewModel(datos.productos) }
        }
    }
}
