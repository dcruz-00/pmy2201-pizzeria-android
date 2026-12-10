package cl.duoc.pizzeriaapp.ui.repartidores

import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.ui.RepartidorRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RepartidoresViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val pedro = RepartidorRegistrado("Pedro", "+56 (955) 556-666", "bicicleta", 0.8, disponible = false, pedidoEnCurso = 1003)
    private val carlos = RepartidorRegistrado("Carlos", "+56 (911) 112-222", "moto", 1.2, disponible = true, pedidoEnCurso = null)

    private val repositorio = RepartidorRepositoryFalso(listOf(pedro, carlos))
    private val viewModel by lazy { RepartidoresViewModel(repositorio) } // ver ConsultaViewModelTest

    @Test
    fun prepara_las_filas_con_distancia_en_formato_chileno_y_pedido_en_curso() {
        assertEquals(
            FilaRepartidor("Pedro", "bicicleta · a 0,8 km · +56 (955) 556-666", "En reparto: pedido N° 1003", false),
            filaRepartidor(pedro)
        )
        assertEquals("Disponible", filaRepartidor(carlos).estado)
    }

    @Test
    fun cuenta_los_disponibles_y_se_actualiza_cuando_cambia_el_repositorio() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
        assertEquals(1, viewModel.estado.value!!.disponibles)

        // Pedro entrega el pedido: el repositorio emite la lista nueva y el estado cambia solo.
        repositorio.repartidores.value = listOf(pedro.copy(disponible = true, pedidoEnCurso = null), carlos)

        val estado = viewModel.estado.value!!
        assertEquals(2, estado.disponibles)
        assertEquals("Disponible", estado.repartidores.first().estado)
    }
}
