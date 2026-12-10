package cl.duoc.pizzeriaapp.receptores

import org.junit.Assert.assertEquals
import org.junit.Test

class DetectorWifiTest {

    @Test
    fun solo_avisa_al_pasar_de_sin_wifi_a_wifi() {
        val detector = DetectorWifi()
        // estado inicial sin Wi-Fi, se conecta, sigue conectado, se cae, vuelve
        val avisos = listOf(false, true, true, false, true).map(detector::seConecto)
        assertEquals(listOf(false, true, false, false, true), avisos)
    }

    @Test
    fun si_la_app_abre_ya_conectada_no_avisa() {
        val detector = DetectorWifi()
        assertEquals(false, detector.seConecto(true))
        assertEquals(false, detector.seConecto(true))
    }
}
