package cl.duoc.pizzeriaapp.servicios

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import cl.duoc.pizzeriaapp.PizzeriaApplication
import kotlinx.coroutines.CancellationException

// Tarea de WorkManager (EFT): revisa las reglas de alertas y notifica las nuevas.
// WorkManager la ejecuta aunque la app esté cerrada, respeta el ahorro de batería y la vuelve
// a programar si el teléfono se reinicia. CoroutineWorker: doWork es suspend y corre fuera
// del hilo principal.
class RevisionAlertasWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        // Sin permiso de notificaciones no se revisa: revisar() marca las alertas como avisadas,
        // y se perderían sin que nadie las viera. Quedan pendientes hasta que se conceda el
        // permiso (ActividadBase pide una revisión apenas se concede).
        if (!Notificaciones.permitidas(applicationContext)) {
            return Result.success(workDataOf(ALERTAS_NUEVAS to SIN_PERMISO))
        }
        return try {
            val datos = (applicationContext as PizzeriaApplication).datos
            val nuevas = datos.alertas.revisar()
            for (alerta in nuevas) Notificaciones.avisarAlerta(applicationContext, alerta)
            // Resultado para quien pidió la revisión a mano (la pantalla de Actividad).
            Result.success(workDataOf(ALERTAS_NUEVAS to nuevas.size))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Error inesperado (por ejemplo, de la base de datos): se reintenta más tarde, con
            // espera creciente, hasta 3 veces.
            if (runAttemptCount < MAX_REINTENTOS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val ALERTAS_NUEVAS = "alertas_nuevas"
        const val SIN_PERMISO = -1
        private const val MAX_REINTENTOS = 3
    }
}

// Mensaje para el usuario según el resultado de una revisión pedida a mano (null = falló).
fun mensajeRevision(nuevas: Int?): String = when (nuevas) {
    null -> "No se pudieron revisar las alertas. Intenta de nuevo."
    RevisionAlertasWorker.SIN_PERMISO -> "Activa las notificaciones para recibir las alertas."
    0 -> "No hay alertas nuevas."
    1 -> "1 alerta nueva."
    else -> "$nuevas alertas nuevas."
}
