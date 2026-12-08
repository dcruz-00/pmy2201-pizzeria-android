package cl.duoc.pizzeriaapp.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

// viewModelScope usa Dispatchers.Main, que en la JVM (pruebas unitarias) no existe.
// Esta regla lo reemplaza por un despachador de prueba antes de cada test y lo restaura después.
@OptIn(ExperimentalCoroutinesApi::class)
class ReglaDespachadorMain(
    private val despachador: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(despachador)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
