package cl.duoc.pizzeriaapp.repositorio

import android.content.ContextWrapper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.time.LocalDate

// Contenedor para las pruebas de la JVM (EFT): Room de verdad, en una base en memoria (vacía en
// cada prueba; se carga la demostración) con el SQLite compilado para la JVM y fecha fija dentro
// del período de promoción. Room no usa el Context en una base en memoria con driver propio, por
// eso basta uno vacío.
// reloj y enviador: las pruebas de autenticación controlan la hora y capturan los códigos.
fun nuevoContenedor(
    reloj: () -> Long = { System.currentTimeMillis() },
    enviador: EnviadorCodigos = EnviadorCodigos { _, _, _, _ -> }
): ContenedorDatos =
    ContenedorDatos(
        ContextWrapper(null),
        enMemoria = true,
        hoy = { LocalDate.of(2026, 12, 15) },
        reloj = reloj,
        driver = BundledSQLiteDriver(),
        enviadorCodigos = enviador
    )
