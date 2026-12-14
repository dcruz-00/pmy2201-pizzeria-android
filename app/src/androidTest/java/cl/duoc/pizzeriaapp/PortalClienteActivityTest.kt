package cl.duoc.pizzeriaapp

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.pizzeriaapp.actividades.AccesoActivity
import cl.duoc.pizzeriaapp.actividades.MainActivity
import cl.duoc.pizzeriaapp.actividades.PortalClienteActivity
import cl.duoc.pizzeriaapp.datos.CUENTA_CLIENTE
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// EFT: portal del cliente y control de acceso por rol en la app real.
@RunWith(AndroidJUnit4::class)
class PortalClienteActivityTest {

    @get:Rule(order = 0)
    val sesion = ReglaSesion(cuenta = CUENTA_CLIENTE) // Ana, rol cliente

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Before
    fun iniciar() = Intents.init()

    @After
    fun terminar() = Intents.release()

    @Test
    fun el_cliente_ve_su_portal_con_sus_pedidos() {
        ActivityScenario.launch(PortalClienteActivity::class.java).use {
            compose.esperarTexto("Hola, Ana Pérez")
            compose.esperarTexto("En curso", subcadena = true)
        }
    }

    @Test
    fun un_cliente_no_puede_abrir_la_pantalla_del_personal() {
        ActivityScenario.launch(MainActivity::class.java).use {
            // ActividadBase revisa el rol en onStart y lo devuelve al acceso.
            compose.waitUntil(5_000) {
                Intents.getIntents().any { it.component?.className == AccesoActivity::class.java.name }
            }
            intended(hasComponent(AccesoActivity::class.java.name))
        }
    }
}
