package cl.duoc.pizzeriaapp.ui.inicio

import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import cl.duoc.pizzeriaapp.ui.ResumenRepositoryFalso
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    // by lazy: el ViewModel se crea dentro del test, cuando la regla ya instaló Dispatchers.Main.
    // Si se creara al construir la clase, viewModelScope quedaría ligado al Main real (que no
    // existe en la JVM) y el estado nunca se publicaría.

    private val luis = Cliente("Luis Soto", "+56 (223) 456-789", "luis@mail.cl", "Los Leones 456")
    private val repositorio = ResumenRepositoryFalso(ResumenPizzeria(2, 2, luis))
    private val viewModel by lazy { MainViewModel(repositorio) }

    @Test
    fun el_resumen_cambia_cuando_el_repositorio_emite_datos_nuevos() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
        assertEquals(
            "Hay 2 clientes registrados y 2 pedidos realizados. Último cliente registrado: Luis Soto.",
            viewModel.estado.value?.resumen
        )

        repositorio.resumen.value = ResumenPizzeria(3, 2, luis) // otro ViewModel registró un cliente

        assertEquals(
            "Hay 3 clientes registrados y 2 pedidos realizados. Último cliente registrado: Luis Soto.",
            viewModel.estado.value?.resumen
        )
    }

    @Test
    fun generar_resumen_muestra_progreso_y_luego_el_aviso() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
        val respuestaPendiente = CompletableDeferred<Unit>()
        repositorio.antesDeResponder = { respuestaPendiente.await() }

        viewModel.generarResumen()
        assertEquals("Generando resumen...", viewModel.estado.value?.operacion?.mensajeCarga)

        respuestaPendiente.complete(Unit)
        advanceUntilIdle()
        assertNull(viewModel.estado.value?.operacion?.mensajeCarga)
        assertEquals("Resumen actualizado: 2 clientes y 2 pedidos.", viewModel.estado.value?.operacion?.aviso?.texto)
    }
}
