package cl.duoc.pizzeriaapp.servicios

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cl.duoc.pizzeriaapp.PizzeriaApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// Tiempo que tarda el repartidor en llegar si nadie confirma la entrega antes (simulado).
private const val TIEMPO_ENTREGA_MS = 20_000L
private const val ETIQUETA_LOG = "SeguimientoPedido"

// Servicio en primer plano que sigue los pedidos en camino y avisa al cliente cuando su pedido
// sale y cuando llega (semana 8).
// - Primer plano: Android no lo detiene al pasar la app a segundo plano, a cambio de mostrar
//   una notificación fija mientras corre.
// - Tipo shortService (Android 14+): para tareas cortas que no deben interrumpirse; no pide
//   permisos extra y tiene un límite de unos 3 minutos (ver onTimeout). Cada entrega dura 20 s.
// - La lógica está en SeguimientoReparto; aquí solo hay lo propio de Android.
class SeguimientoPedidoService : Service() {

    // Main: onStartCommand y las corrutinas usan el mapa en el mismo hilo, sin carreras.
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val enReparto = mutableMapOf<Int, Job>() // N° de pedido -> su seguimiento
    private lateinit var seguimiento: SeguimientoReparto

    override fun onCreate() {
        super.onCreate()
        val datos = (application as PizzeriaApplication).datos
        seguimiento = SeguimientoReparto(datos.pedidos, TIEMPO_ENTREGA_MS) { aviso ->
            Notificaciones.avisarCliente(this, aviso)
        }
    }

    // Se llama cada vez que alguien usa iniciar(), aunque el servicio ya esté corriendo.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra(EXTRA_PEDIDO, SIN_PEDIDO) ?: SIN_PEDIDO
        if (id != SIN_PEDIDO && id !in enReparto) {
            enReparto[id] = alcance.launch {
                try {
                    seguimiento.seguir(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Un error en un seguimiento no debe cerrar la app ni cortar los otros: se
                    // registra y el pedido queda para confirmarse a mano.
                    Log.e(ETIQUETA_LOG, "Falló el seguimiento del pedido N° $id", e)
                } finally {
                    enReparto.remove(id)
                    actualizarODetener()
                }
            }
        }
        // startForegroundService obliga a llamar a startForeground en pocos segundos, siempre.
        pasarAPrimerPlano()
        if (enReparto.isEmpty()) detener()
        // NOT_STICKY: si Android mata el proceso, no se recrea. El intent con el N° del pedido no
        // se vuelve a entregar, así que no habría qué seguir; el pedido queda en camino en Room
        // y se confirma a mano en la pantalla de pedidos.
        return START_NOT_STICKY
    }

    private fun pasarAPrimerPlano() {
        val notificacion = Notificaciones.deServicio(this, enReparto.size)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Notificaciones.ID_SERVICIO, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(Notificaciones.ID_SERVICIO, notificacion)
        }
    }

    // Al terminar un seguimiento: si quedan pedidos, actualiza el contador; si no, se detiene.
    private fun actualizarODetener() {
        if (enReparto.isEmpty()) {
            detener()
        } else if (Notificaciones.permitidas(this)) {
            try {
                NotificationManagerCompat.from(this)
                    .notify(Notificaciones.ID_SERVICIO, Notificaciones.deServicio(this, enReparto.size))
            } catch (e: SecurityException) {
                // Sin permiso: el contador no se actualiza, el seguimiento continúa.
            }
        }
    }

    private fun detener() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // Android 14+: se cumplió el límite de un shortService. Hay que detenerse de inmediato o la
    // app se cierra con error. Los pedidos que seguían en camino quedan así y se pueden
    // confirmar a mano en la pantalla de pedidos.
    override fun onTimeout(startId: Int) {
        detener()
    }

    override fun onDestroy() {
        alcance.cancel() // detiene los seguimientos pendientes
        super.onDestroy()
    }

    // Servicio "iniciado", no "enlazado": nadie se conecta a él, por eso devuelve null.
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val EXTRA_PEDIDO = "cl.duoc.pizzeriaapp.extra.PEDIDO"
        private const val SIN_PEDIDO = -1

        // Intent explícito hacia el servicio con el N° del pedido que salió a reparto.
        // Debe llamarse con la app visible: desde Android 12 no se puede iniciar un servicio en
        // primer plano desde segundo plano.
        fun iniciar(context: Context, pedidoId: Int) {
            val intent = Intent(context, SeguimientoPedidoService::class.java).putExtra(EXTRA_PEDIDO, pedidoId)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
