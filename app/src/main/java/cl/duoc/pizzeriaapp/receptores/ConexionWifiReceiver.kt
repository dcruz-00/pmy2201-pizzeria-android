package cl.duoc.pizzeriaapp.receptores

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.core.content.ContextCompat
import cl.duoc.pizzeriaapp.PizzeriaApplication
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Broadcast Receiver de conectividad (semana 8): cuando el dispositivo se conecta a una red
// Wi-Fi, "sincroniza" los pedidos (vuelve a consultar la fuente de datos, como el botón
// Generar resumen) y avisa con una notificación.
//
// Se registra por código y no en el manifest: desde Android 7 los receptores declarados en el
// manifest ya no reciben CONNECTIVITY_ACTION; solo lo reciben los registrados con
// registerReceiver mientras la app está viva. La alternativa moderna sin broadcasts es
// ConnectivityManager.NetworkCallback, pero la actividad pide un Broadcast Receiver.
class ConexionWifiReceiver : BroadcastReceiver() {

    private val detector = DetectorWifi()

    override fun onReceive(context: Context, intent: Intent) {
        @Suppress("DEPRECATION") // CONNECTIVITY_ACTION está obsoleta desde API 28, pero se sigue enviando
        if (intent.action != ConnectivityManager.CONNECTIVITY_ACTION) return
        if (!detector.seConecto(hayWifi(context))) return

        // onReceive corre en el hilo principal y debe terminar rápido. goAsync() permite
        // terminar el trabajo en una corrutina; finish() avisa a Android que ya terminó.
        val pendiente = goAsync()
        val app = context.applicationContext as PizzeriaApplication
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.datos.resumen.actualizar() // sincronización (simulada) con la fuente de datos
                val activos = app.datos.pedidos.pedidos.first().count { !it.estado.esFinal }
                Notificaciones.avisarSincronizacion(app, activos)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // La sincronización es en segundo plano: si falla, se registra y no se avisa.
                Log.e("ConexionWifi", "Falló la sincronización al conectar a Wi-Fi", e)
            } finally {
                pendiente.finish()
            }
        }
    }

    // Red activa con transporte Wi-Fi. Requiere el permiso ACCESS_NETWORK_STATE.
    private fun hayWifi(context: Context): Boolean {
        val conectividad = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val capacidades = conectividad.getNetworkCapabilities(conectividad.activeNetwork) ?: return false
        return capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    companion object {
        // Intent Filter: el receptor solo escucha el cambio de conectividad. Se llama una vez
        // al iniciar la app (PizzeriaApplication) y queda activo mientras el proceso viva.
        // RECEIVER_NOT_EXPORTED: otras apps no pueden enviarle broadcasts falsos; los del
        // sistema llegan igual.
        fun registrar(context: Context) {
            @Suppress("DEPRECATION")
            val filtro = IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION)
            ContextCompat.registerReceiver(context, ConexionWifiReceiver(), filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }
}
