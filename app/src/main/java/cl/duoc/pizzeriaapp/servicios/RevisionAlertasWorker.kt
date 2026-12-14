package cl.duoc.pizzeriaapp.servicios

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cl.duoc.pizzeriaapp.PizzeriaApplication
import kotlinx.coroutines.CancellationException

// Tarea de WorkManager (EFT): revisa las reglas de alertas y notifica las nuevas.
// WorkManager la ejecuta aunque la app esté cerrada, respeta el ahorro de batería y la vuelve
// a programar si el teléfono se reinicia. CoroutineWorker: doWork es suspend y corre fuera
// del hilo principal.
class RevisionAlertasWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result = try {
        val datos = (applicationContext as PizzeriaApplication).datos
        for (alerta in datos.alertas.revisar()) {
            Notificaciones.avisarAlerta(applicationContext, alerta)
        }
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Error inesperado (por ejemplo, de la base de datos): se reintenta más tarde, con
        // espera creciente, hasta 3 veces.
        if (runAttemptCount < MAX_REINTENTOS) Result.retry() else Result.failure()
    }

    private companion object {
        const val MAX_REINTENTOS = 3
    }
}
