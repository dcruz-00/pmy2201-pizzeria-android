package cl.duoc.pizzeriaapp

import android.app.Application
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos

// Punto de composición de la app: crea UN contenedor de datos que vive mientras la app esté
// abierta. Así todas las Activities y sus ViewModels comparten los mismos repositorios (y los
// mismos datos), y cada Activity puede recrearse (al girar) sin perderlos.
// Se registra en AndroidManifest.xml con android:name=".PizzeriaApplication".
class PizzeriaApplication : Application() {
    val datos: ContenedorDatos by lazy { ContenedorDatos() }
}
