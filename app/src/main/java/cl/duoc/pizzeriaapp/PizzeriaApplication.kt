package cl.duoc.pizzeriaapp

import android.app.Application
import android.util.Log
import cl.duoc.pizzeriaapp.receptores.ConexionWifiReceiver
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import cl.duoc.pizzeriaapp.servicios.PlanificadorAlertas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

// Punto de composición de la app: crea UN contenedor de datos que vive mientras la app esté
// abierta. Así todas las Activities y sus ViewModels comparten los mismos repositorios (y los
// mismos datos), y cada Activity puede recrearse (al girar) sin perderlos. Desde la EFT los
// datos están en Room, así que además se conservan al cerrar la app.
// Se registra en AndroidManifest.xml con android:name=".PizzeriaApplication".
class PizzeriaApplication : Application() {
    // EFT: el contenedor abre la base de datos Room (pizzeria.db) con el Context de la app.
    // Los códigos de recuperación se "envían" como notificación (no hay servidor de correo).
    val datos: ContenedorDatos by lazy {
        ContenedorDatos(this, enviadorCodigos = { correo, nombre, codigo, minutos ->
            Notificaciones.avisarCodigo(this, correo, nombre, codigo, minutos)
        })
    }

    // EFT: corrutinas que viven lo mismo que el proceso de la app (no dependen de una pantalla).
    // SupervisorJob: si una falla, no cancela a las demás.
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Los canales deben existir antes de la primera notificación (semana 8).
        Notificaciones.crearCanales(this)
        // Aviso de Wi-Fi: activo mientras el proceso de la app viva (semana 8).
        ConexionWifiReceiver.registrar(this)
        // EFT: notificaciones automáticas.
        PlanificadorAlertas.programarRevisionPeriodica(this)
        revisarAlertasAlCambiarDatos()
    }

    // Cada vez que cambian los pedidos o la sesión, se pide una revisión inmediata y se
    // reprograman los avisos de entregas programadas. collectLatest + delay agrupa cambios
    // seguidos (por ejemplo, avanzar dos pedidos) en una sola revisión.
    private fun revisarAlertasAlCambiarDatos() {
        ambito.launch {
            combine(datos.pedidos.pedidos, datos.autenticacion.sesion) { pedidos, _ -> pedidos }
                .catch { error -> Log.e(ETIQUETA, "No se pudieron observar los pedidos para las alertas", error) }
                .collectLatest { pedidos ->
                    delay(ESPERA_AGRUPAR_MS)
                    PlanificadorAlertas.programarAvisosDeEntrega(this@PizzeriaApplication, pedidos)
                    PlanificadorAlertas.revisarAhora(this@PizzeriaApplication)
                }
        }
    }

    private companion object {
        const val ETIQUETA = "PizzeriaApp"
        const val ESPERA_AGRUPAR_MS = 2_000L
    }
}
