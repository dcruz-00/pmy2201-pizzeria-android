package cl.duoc.pizzeriaapp.ui.comun

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Retroalimentación S7: una excepción no controlada en una operación se convierte en un aviso
// de error, en vez de cerrar la app.
@OptIn(ExperimentalCoroutinesApi::class)
class ControlOperacionesTest {

    @Test
    fun una_excepcion_inesperada_se_muestra_como_aviso_de_error() = runTest {
        val control = ControlOperaciones(CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

        control.ejecutar("Guardando...") { throw IllegalStateException("se cayó la fuente de datos") }

        val estado = control.estado.value
        assertNull(estado.mensajeCarga) // el progreso no queda pegado
        assertTrue(estado.aviso!!.esError)
        assertEquals(
            "Ocurrió un error inesperado (se cayó la fuente de datos). Intenta de nuevo.",
            estado.aviso!!.texto
        )
    }

    @Test
    fun despues_de_un_error_se_puede_volver_a_operar() = runTest {
        val control = ControlOperaciones(CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        control.ejecutar("Guardando...") { throw IllegalStateException() }
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", control.estado.value.aviso?.texto)

        control.ejecutar("Guardando...") { Aviso("Listo.", esError = false) }

        assertFalse(control.estado.value.aviso!!.esError)
    }
}
