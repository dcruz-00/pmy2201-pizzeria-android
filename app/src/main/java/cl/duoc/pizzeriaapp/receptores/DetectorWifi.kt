package cl.duoc.pizzeriaapp.receptores

// Regla del aviso de Wi-Fi, separada del BroadcastReceiver para probarla con JUnit.
// El sistema envía el broadcast de conectividad muchas veces (al registrar el receptor, al
// cambiar los datos móviles, etc.). Solo interesa el paso de "sin Wi-Fi" a "con Wi-Fi".
class DetectorWifi {

    private var habiaWifi: Boolean? = null // null = todavía no se conoce el estado

    // Devuelve true solo cuando el dispositivo se acaba de conectar a una red Wi-Fi.
    // El primer aviso solo registra el estado inicial: si la app abre ya conectada, no avisa.
    fun seConecto(hayWifi: Boolean): Boolean {
        val conecto = habiaWifi == false && hayWifi
        habiaWifi = hayWifi
        return conecto
    }
}
