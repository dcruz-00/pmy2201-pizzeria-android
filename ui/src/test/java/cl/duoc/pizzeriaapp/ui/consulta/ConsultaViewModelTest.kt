package cl.duoc.pizzeriaapp.ui.consulta

import cl.duoc.pizzeriaapp.inventario.MovimientoInventario
import cl.duoc.pizzeriaapp.modelo.Pizza
import cl.duoc.pizzeriaapp.modelo.PizzaTemporada
import cl.duoc.pizzeriaapp.repositorio.EstadoInventario
import cl.duoc.pizzeriaapp.ui.ProductoRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConsultaViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    // by lazy: el ViewModel se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    // Si se creara al construir la clase, viewModelScope quedaría ligado al Main real (que no
    // existe en la JVM) y el estado nunca se publicaría.

    private val repositorio = ProductoRepositoryFalso(
        productos = listOf(
            Pizza("Pepperoni", 8990, mapOf("masa" to 1)),
            PizzaTemporada("Primavera", 9790, mapOf("masa" to 1))
        ),
        inventario = EstadoInventario(
            stock = mapOf("masa" to 10, "tomate" to 3, "pepperoni" to 0),
            movimientos = (1..7).map { MovimientoInventario("Pedido N° ${1000 + it}", mapOf("masa" to -1)) }
        )
    )
    private val viewModel by lazy { ConsultaViewModel(repositorio) }

    @Test
    fun prepara_las_filas_con_promocion_alertas_y_ultimos_movimientos() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
        val estado = viewModel.estado.value!!

        assertEquals(FilaProducto("Primavera ★", "$9.790", "Pizza"), estado.productos[1])
        assertEquals(
            listOf(
                FilaStock("masa", "10", enAlerta = false),
                FilaStock("tomate", "3 (stock bajo)", enAlerta = true),
                FilaStock("pepperoni", "0 (agotado)", enAlerta = true)
            ),
            estado.stock
        )
        assertEquals(MOVIMIENTOS_VISIBLES, estado.ultimosMovimientos.size)
        assertEquals("Pedido N° 1007: masa -1", estado.ultimosMovimientos.first()) // el más reciente primero
    }
}
