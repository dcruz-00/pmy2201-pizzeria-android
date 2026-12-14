package cl.duoc.pizzeriaapp.servicios

import org.junit.Assert.assertEquals
import org.junit.Test

// EFT: mensaje que ve el usuario al revisar las alertas con la campana.
class MensajeRevisionTest {

    @Test
    fun informa_el_resultado_de_la_revision() {
        assertEquals("Activa las notificaciones para recibir las alertas.", mensajeRevision(RevisionAlertasWorker.SIN_PERMISO))
        assertEquals("No hay alertas nuevas.", mensajeRevision(0))
        assertEquals("1 alerta nueva.", mensajeRevision(1))
        assertEquals("3 alertas nuevas.", mensajeRevision(3))
        assertEquals("No se pudieron revisar las alertas. Intenta de nuevo.", mensajeRevision(null))
    }
}
