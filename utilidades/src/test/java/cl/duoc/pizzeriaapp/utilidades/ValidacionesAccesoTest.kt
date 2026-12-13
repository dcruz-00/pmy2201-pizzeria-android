package cl.duoc.pizzeriaapp.utilidades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Validaciones del inicio de sesión y de la recuperación de contraseña (EFT).
class ValidacionesAccesoTest {

    @Test
    fun contrasena_nueva_exige_largo_letra_y_numero() {
        assertEquals("Entre 8 y 64 caracteres.", errorContrasenaNueva("Ab1"))
        assertEquals("Debe tener al menos una letra y un número.", errorContrasenaNueva("solamenteletras"))
        assertEquals("Debe tener al menos una letra y un número.", errorContrasenaNueva("12345678"))
        assertEquals("Sin espacios al inicio ni al final.", errorContrasenaNueva(" Pizza2026"))
        assertNull(errorContrasenaNueva("Pizza2026"))
        assertNull(errorContrasenaNueva("ñandú con queso 2026")) // frases con espacios y tildes
    }

    @Test
    fun confirmacion_codigo_y_correo() {
        assertEquals("Las contraseñas no coinciden.", errorConfirmacion("Pizza2026", "Pizza2025"))
        assertNull(errorConfirmacion("Pizza2026", "Pizza2026"))
        assertEquals("El código tiene 6 dígitos.", errorCodigo("12345"))
        assertEquals("El código tiene 6 dígitos.", errorCodigo("12a456"))
        assertNull(errorCodigo(" 012345 "))
        assertEquals("Ingresa tu correo.", errorCorreo(" "))
        assertEquals("Correo: formato nombre@dominio.cl.", errorCorreo("ana@"))
        assertNull(errorCorreo("ana@mail.cl"))
        assertEquals("Ingresa tu contraseña.", errorContrasenaIngresada(""))
    }
}
