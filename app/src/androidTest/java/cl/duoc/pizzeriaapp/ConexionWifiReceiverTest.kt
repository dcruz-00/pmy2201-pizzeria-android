package cl.duoc.pizzeriaapp

import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Broadcast Receiver de la semana 8 con Android real (sugerencia del feedback de la S8): apaga y
// enciende el Wi-Fi del emulador, igual que la prueba manual con adb, y comprueba que el
// broadcast del sistema llegue a ConexionWifiReceiver y que este muestre su notificación.
// DetectorWifiTest prueba la regla sin Android; esta prueba verifica el registro del receptor
// en PizzeriaApplication, su IntentFilter y el aviso real.
// El broadcast CONNECTIVITY_ACTION solo lo puede enviar el sistema, por eso se cambia el Wi-Fi en
// vez de enviarlo desde la prueba. Requiere un emulador o teléfono con Wi-Fi conectado.
@RunWith(AndroidJUnit4::class)
class ConexionWifiReceiverTest {

    private val instrumentacion = InstrumentationRegistry.getInstrumentation()
    private val contexto = instrumentacion.targetContext
    private val gestor = contexto.getSystemService(NotificationManager::class.java)
    private val conectividad = contexto.getSystemService(ConnectivityManager::class.java)

    @Before
    fun preparar() {
        concederPermisoNotificaciones()
        assumeTrue("El dispositivo no tiene Wi-Fi", contexto.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI))
        // La app ya está corriendo (la prueba vive en su proceso), así que PizzeriaApplication ya
        // registró el receptor.
        assumeTrue("El Wi-Fi no está conectado al empezar", esperar(10_000) { hayWifi() })
    }

    // Pase lo que pase, el Wi-Fi queda encendido para las otras pruebas.
    @After
    fun restaurar() = shell("svc wifi enable")

    @Test
    fun al_volver_el_wifi_el_receptor_sincroniza_y_avisa() {
        shell("svc wifi disable")
        assertTrue("El Wi-Fi no se apagó", esperar(15_000) { !hayWifi() })
        // Deja llegar el broadcast de la desconexión: el receptor solo avisa al pasar de "sin
        // Wi-Fi" a "con Wi-Fi".
        SystemClock.sleep(2_000)
        gestor.cancel(Notificaciones.ID_SINCRONIZACION)

        shell("svc wifi enable")

        assertTrue(
            "No llegó la notificación de sincronización tras reconectar el Wi-Fi",
            esperar(30_000) { avisoSincronizacion() != null }
        )
        val titulo = avisoSincronizacion()!!.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        assertEquals("Wi-Fi conectado: pedidos sincronizados", titulo)
    }

    private fun avisoSincronizacion() = gestor.activeNotifications.find { it.id == Notificaciones.ID_SINCRONIZACION }

    private fun hayWifi(): Boolean {
        val capacidades = conectividad.getNetworkCapabilities(conectividad.activeNetwork) ?: return false
        return capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    // Comando de adb shell desde la prueba (UiAutomation corre con los permisos de shell). Se lee
    // la salida completa para esperar a que el comando termine.
    private fun shell(comando: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentacion.uiAutomation.executeShellCommand(comando))
            .use { it.readBytes() }
    }

    private fun esperar(tiempoMs: Long, condicion: () -> Boolean): Boolean {
        val limite = SystemClock.elapsedRealtime() + tiempoMs
        while (SystemClock.elapsedRealtime() < limite) {
            if (condicion()) return true
            SystemClock.sleep(200)
        }
        return condicion()
    }
}
