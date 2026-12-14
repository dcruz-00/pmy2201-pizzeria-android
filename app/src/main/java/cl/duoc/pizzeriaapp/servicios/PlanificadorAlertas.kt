package cl.duoc.pizzeriaapp.servicios

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import cl.duoc.pizzeriaapp.alertas.MINUTOS_AVISO_PROGRAMADA
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

// Cuándo se revisan las alertas (EFT). Tres disparadores:
// 1. Periódico, cada 15 minutos (el mínimo que permite Android para trabajo periódico):
//    cubre las reglas que dependen del paso del tiempo (pedido atrasado) con la app cerrada.
// 2. Inmediato, cuando cambian los pedidos o la sesión (lo pide PizzeriaApplication).
// 3. Puntual, 30 minutos antes de cada entrega programada (más exacto que el periódico).
// Cada trabajo tiene un nombre único: programarlo de nuevo no lo duplica.
object PlanificadorAlertas {

    private const val PERIODICA = "revision_alertas_periodica"
    private const val INMEDIATA = "revision_alertas_inmediata"
    private const val MANUAL = "revision_alertas_manual"
    private const val MINUTOS_PERIODO = 15L

    // KEEP: si ya está programada (por ejemplo, al abrir la app otra vez), se deja como está.
    fun programarRevisionPeriodica(contexto: Context) {
        val trabajo = PeriodicWorkRequestBuilder<RevisionAlertasWorker>(MINUTOS_PERIODO, TimeUnit.MINUTES).build()
        WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(PERIODICA, ExistingPeriodicWorkPolicy.KEEP, trabajo)
    }

    // REPLACE: si hay una pendiente, se reemplaza por esta (no se acumulan revisiones).
    fun revisarAhora(contexto: Context) {
        val trabajo = OneTimeWorkRequestBuilder<RevisionAlertasWorker>().build()
        WorkManager.getInstance(contexto).enqueueUniqueWork(INMEDIATA, ExistingWorkPolicy.REPLACE, trabajo)
    }

    // Revisión pedida con la campana de Actividad. Tiene su propio nombre para que una revisión
    // automática no la reemplace; devuelve su id para que la pantalla siga su resultado.
    fun revisarManual(contexto: Context): UUID {
        val trabajo = OneTimeWorkRequestBuilder<RevisionAlertasWorker>().build()
        WorkManager.getInstance(contexto).enqueueUniqueWork(MANUAL, ExistingWorkPolicy.REPLACE, trabajo)
        return trabajo.id
    }

    // Un trabajo por pedido programado ("programada-1004"), con el retraso hasta el aviso.
    fun programarAvisosDeEntrega(contexto: Context, pedidos: List<PedidoRegistrado>, ahora: Long = System.currentTimeMillis()) {
        val workManager = WorkManager.getInstance(contexto)
        for (pedido in pedidos) {
            val retraso = retrasoAvisoProgramado(pedido, ahora) ?: continue
            val trabajo = OneTimeWorkRequestBuilder<RevisionAlertasWorker>()
                .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork("programada-${pedido.id}", ExistingWorkPolicy.KEEP, trabajo)
        }
    }
}

// Milisegundos desde ahora hasta 30 minutos antes de la hora programada; null si el pedido no
// tiene hora para hoy, ya terminó o ese momento ya pasó (entonces lo cubre la revisión inmediata).
fun retrasoAvisoProgramado(pedido: PedidoRegistrado, ahora: Long, zona: ZoneId = ZoneId.systemDefault()): Long? {
    val hora = pedido.entrega.horaProgramada ?: return null
    if (pedido.estado.esFinal) return null
    val hoy = Instant.ofEpochMilli(ahora).atZone(zona).toLocalDate()
    if (pedido.fecha != hoy) return null
    val aviso = pedido.fecha.atTime(hora).minusMinutes(MINUTOS_AVISO_PROGRAMADA).atZone(zona).toInstant().toEpochMilli()
    return (aviso - ahora).takeIf { it > 0 }
}
