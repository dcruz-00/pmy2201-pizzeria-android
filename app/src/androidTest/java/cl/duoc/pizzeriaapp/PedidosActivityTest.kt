package cl.duoc.pizzeriaapp

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.pizzeriaapp.actividades.PedidosActivity
import cl.duoc.pizzeriaapp.ui.comun.ETIQUETA_LISTA
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.startsWith
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Pantalla de pedidos: validación en tiempo real, intents implícitos (compartir y exportar,
// que pasa por el Content Provider) y el enlace de confirmación con su intent filter.
// Ninguna prueba registra ni cambia pedidos, así no afectan a las otras clases de prueba.
@RunWith(AndroidJUnit4::class)
class PedidosActivityTest {

    @get:Rule(order = 0)
    val sesion = ReglaSesion() // EFT: sesión del personal antes de abrir la pantalla

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule() // la Activity se abre en cada prueba, con su intent

    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun iniciar() {
        concederPermisoNotificaciones()
        Intents.init()
        // El selector de apps ("Compartir") no se abre: se responde de inmediato.
        intending(hasAction(Intent.ACTION_CHOOSER))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
    }

    @After
    fun terminar() = Intents.release()

    private fun abrir(intent: Intent = Intent(contexto, PedidosActivity::class.java)) =
        ActivityScenario.launch<PedidosActivity>(intent).also { compose.esperarTexto("Nuevo pedido") }

    @Test
    fun la_cantidad_se_valida_mientras_se_escribe() {
        abrir().use {
            // Chips de Luis Soto (cliente) y de Pepperoni (primer producto): el formulario va antes
            // que la lista, por eso son el primer nodo con cada texto. No hay selección por defecto.
            compose.esperarTexto("Elige un cliente y un producto.")
            compose.onAllNodesWithText("Luis Soto").onFirst().performClick()
            compose.onAllNodesWithText("Pepperoni", substring = true).onFirst().performClick()
            val confirmar = compose.onNodeWithText("Confirmar pedido")

            compose.onNodeWithText("Cantidad").performTextReplacement("12")
            compose.esperarTexto("Entre 1 y 10 unidades.")
            confirmar.performScrollTo().assertIsNotEnabled()

            compose.onNodeWithText("Cantidad").performTextReplacement("abc")
            compose.esperarTexto("Solo números enteros.")
            confirmar.assertIsNotEnabled()

            compose.onNodeWithText("Cantidad").performTextReplacement("2")
            compose.esperarTexto("Máximo 10 unidades por pedido.") // vuelve la ayuda
            confirmar.assertIsEnabled()
        }
    }

    @Test
    fun compartir_un_pedido_usa_un_intent_implicito_action_send() {
        abrir().use {
            // La LazyColumn solo compone lo visible: primero se desplaza hasta la tarjeta.
            val compartir = hasContentDescription("Compartir Pedido N° 1003")
            compose.onNodeWithTag(ETIQUETA_LISTA).performScrollToNode(compartir)
            compose.onNode(compartir).performClick()
            intended(
                allOf(
                    hasAction(Intent.ACTION_CHOOSER),
                    hasExtra(
                        Intent.EXTRA_INTENT,
                        allOf(hasAction(Intent.ACTION_SEND), hasExtra(Intent.EXTRA_TEXT, startsWith("Pedido N° 1003")))
                    )
                )
            )
        }
    }

    @Test
    fun exportar_lee_el_content_provider_y_comparte_un_csv() {
        abrir().use {
            compose.onNodeWithText("Exportar").performClick()
            intended(
                allOf(
                    hasAction(Intent.ACTION_CHOOSER),
                    hasExtra(
                        Intent.EXTRA_INTENT,
                        allOf(
                            hasAction(Intent.ACTION_SEND),
                            hasExtra(Intent.EXTRA_TEXT, startsWith("_id;cliente;correo;productos;total;estado"))
                        )
                    )
                )
            )
        }
    }

    @Test
    fun el_intent_filter_resuelve_el_enlace_a_esta_activity() {
        val enlace = Intent(Intent.ACTION_VIEW, Uri.parse("pizzeriaapp://pedido/1003"))
            .setPackage(contexto.packageName)
        val actividades = contexto.packageManager.queryIntentActivities(enlace, 0)
        assertEquals(listOf(PedidosActivity::class.java.name), actividades.map { it.activityInfo.name })
    }

    @Test
    fun el_enlace_de_confirmacion_avisa_el_estado_del_pedido() {
        val enlace = Intent(Intent.ACTION_VIEW, Uri.parse("pizzeriaapp://pedido/1003"), contexto, PedidosActivity::class.java)
        abrir(enlace).use {
            compose.esperarTexto("Pedido N° 1003 de Luis Soto", subcadena = true)
        }
    }
}
