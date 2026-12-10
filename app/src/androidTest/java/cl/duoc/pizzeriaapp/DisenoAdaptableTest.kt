package cl.duoc.pizzeriaapp

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.inicio.EstadoInicio
import cl.duoc.pizzeriaapp.ui.inicio.PantallaInicio
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Diseño adaptable de la pantalla principal: se dibuja con distintos anchos (como un teléfono
// vertical y una tableta) y se mide dónde quedan los botones.
@RunWith(AndroidJUnit4::class)
class DisenoAdaptableTest {

    @get:Rule
    val compose = createComposeRule()

    private fun dibujarConAncho(ancho: Dp) {
        compose.setContent {
            PizzeriaAppTheme {
                Box(Modifier.requiredWidth(ancho)) {
                    PantallaInicio(EstadoInicio("Resumen de prueba", EstadoOperacion()), onIrA = {}, onGenerarResumen = {})
                }
            }
        }
    }

    private fun limites(texto: String) = compose.onNodeWithText(texto).getUnclippedBoundsInRoot()

    @Test
    fun en_un_telefono_vertical_los_botones_van_uno_bajo_otro() {
        dibujarConAncho(360.dp)
        assertNotEquals(limites("Pedidos").top, limites("Clientes").top)
    }

    @Test
    fun en_una_tableta_van_de_a_dos_y_el_contenido_no_pasa_del_ancho_maximo() {
        dibujarConAncho(1000.dp)
        assertEquals(limites("Pedidos").top, limites("Clientes").top) // misma fila
        // Botón "Pedidos" + "Clientes" + separación caben en el ancho máximo (720 dp, menos márgenes).
        val ancho = limites("Clientes").right - limites("Pedidos").left
        assertTrue("El contenido mide $ancho", ancho <= 720.dp)
    }
}
