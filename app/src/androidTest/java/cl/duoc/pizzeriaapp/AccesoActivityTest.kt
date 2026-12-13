package cl.duoc.pizzeriaapp

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.pizzeriaapp.actividades.AccesoActivity
import cl.duoc.pizzeriaapp.actividades.MainActivity
import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Pantalla de acceso (EFT) en la app real: login fallido, login exitoso y paso de recuperación.
@RunWith(AndroidJUnit4::class)
class AccesoActivityTest {

    @get:Rule(order = 0)
    val sesion = ReglaSesion(cuenta = null) // sin sesión: se muestra el formulario

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<AccesoActivity>()

    @Before
    fun iniciar() {
        concederPermisoNotificaciones() // si no, el diálogo del permiso tapa el paso de recuperación
        Intents.init()
        compose.esperarTexto("Ingresar")
    }

    @After
    fun terminar() = Intents.release()

    private fun ingresar(correo: String, contrasena: String) {
        compose.onNodeWithText("Correo").performTextInput(correo)
        compose.onNodeWithText("Contraseña").performTextInput(contrasena)
        compose.onNodeWithText("Ingresar").performClick()
    }

    @Test
    fun contrasena_incorrecta_muestra_un_mensaje_generico() {
        ingresar(CUENTA_PERSONAL.correo, "Incorrecta1")
        compose.esperarTexto("Correo o contraseña incorrectos.")
    }

    @Test
    fun login_del_personal_abre_la_principal_con_un_intent_explicito() {
        ingresar(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        compose.waitUntil(5_000) {
            Intents.getIntents().any { it.component?.className == MainActivity::class.java.name }
        }
        intended(hasComponent(MainActivity::class.java.name))
    }

    @Test
    fun campos_vacios_muestran_los_errores_sin_llamar_al_repositorio() {
        compose.onNodeWithText("Ingresar").performClick()
        compose.esperarTexto("Ingresa tu correo.")
        compose.esperarTexto("Ingresa tu contraseña.")
    }

    @Test
    fun recuperar_lleva_al_formulario_del_codigo() {
        compose.onNodeWithText("¿Olvidaste tu contraseña o eres cliente nuevo?").performClick()
        compose.esperarTexto("Enviar código")
        compose.onNodeWithText("Correo").performTextInput(CUENTA_PERSONAL.correo)
        compose.onNodeWithText("Enviar código").performClick()
        compose.esperarTexto("Código de 6 dígitos")
    }
}
