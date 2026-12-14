package cl.duoc.pizzeriaapp.ui

import android.content.ContextWrapper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import java.time.LocalDate

// Contenedor para las pruebas de la JVM (EFT): Room de verdad, en una base en memoria (vacía en
// cada prueba; se carga la demostración) con el SQLite compilado para la JVM y fecha fija dentro
// del período de promoción. Room no usa el Context en una base en memoria con driver propio, por
// eso basta uno vacío. Es la misma función de :datos: las pruebas de un módulo no ven las de otro.
fun nuevoContenedor(): ContenedorDatos =
    ContenedorDatos(
        ContextWrapper(null),
        enMemoria = true,
        hoy = { LocalDate.of(2026, 12, 15) },
        driver = BundledSQLiteDriver()
    )
