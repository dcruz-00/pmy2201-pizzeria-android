package cl.duoc.pizzeriaapp

import android.app.Application
import cl.duoc.pizzeriaapp.receptores.ConexionWifiReceiver
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.servicios.Notificaciones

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

    override fun onCreate() {
        super.onCreate()
        // Los canales deben existir antes de la primera notificación (semana 8).
        Notificaciones.crearCanales(this)
        // Aviso de Wi-Fi: activo mientras el proceso de la app viva (semana 8).
        ConexionWifiReceiver.registrar(this)
    }
}
