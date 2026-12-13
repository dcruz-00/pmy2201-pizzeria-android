package cl.duoc.pizzeriaapp

import android.app.Activity
import android.app.Instrumentation
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.pizzeriaapp.actividades.ClientesActivity
import cl.duoc.pizzeriaapp.actividades.MainActivity
import cl.duoc.pizzeriaapp.actividades.PedidosActivity
import cl.duoc.pizzeriaapp.actividades.ProductosActivity
import cl.duoc.pizzeriaapp.actividades.RepartidoresActivity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Pantalla principal: elementos de la UI y navegación con intents explícitos.
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule(order = 0)
    val sesion = ReglaSesion() // EFT: sesión del personal antes de abrir la pantalla

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun iniciar() {
        Intents.init() // desde aquí Espresso registra cada intent que lanza la app
        compose.esperarTexto("Resumen")
    }

    @After
    fun terminar() = Intents.release()

    @Test
    fun muestra_logo_resumen_y_botones() {
        compose.onNodeWithContentDescription("Logo de la pizzería").assertIsDisplayed()
        compose.onNodeWithText("Hay ", substring = true).assertIsDisplayed() // texto del resumen
        for (titulo in listOf("Pedidos", "Clientes", "Repartidores", "Productos", "Generar resumen")) {
            compose.onNodeWithText(titulo).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun cada_boton_abre_su_activity_con_un_intent_explicito() {
        // intending: los intents hacia actividades de la app se "responden" sin abrirlas, así la
        // prueba sigue en la pantalla principal y puede tocar el botón siguiente.
        intending(hasComponent(PedidosActivity::class.java.name)).respondWith(resultadoVacio())
        intending(hasComponent(ClientesActivity::class.java.name)).respondWith(resultadoVacio())
        intending(hasComponent(RepartidoresActivity::class.java.name)).respondWith(resultadoVacio())
        intending(hasComponent(ProductosActivity::class.java.name)).respondWith(resultadoVacio())

        val destinos = mapOf(
            "Pedidos" to PedidosActivity::class.java,
            "Clientes" to ClientesActivity::class.java,
            "Repartidores" to RepartidoresActivity::class.java,
            "Productos" to ProductosActivity::class.java
        )
        for ((boton, actividad) in destinos) {
            compose.onNodeWithText(boton).performScrollTo().performClick()
            // hasComponent: el intent nombra la clase exacta (eso lo hace explícito).
            intended(hasComponent(actividad.name))
        }
    }

    private fun resultadoVacio() = Instrumentation.ActivityResult(Activity.RESULT_OK, null)
}
