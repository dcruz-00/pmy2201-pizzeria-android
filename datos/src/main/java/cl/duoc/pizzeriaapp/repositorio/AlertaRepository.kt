package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.alertas.Alerta

// EFT: notificaciones automáticas.
interface AlertaRepository {
    // Evalúa las reglas (ver ReglasAlertas) y devuelve solo las alertas NUEVAS para quien tiene
    // la sesión iniciada: el personal ve las del local; un cliente, las suyas y las promociones.
    // Las devueltas quedan marcadas como avisadas y registradas en la actividad. Sin sesión no
    // devuelve nada (y no marca nada: se avisarán cuando alguien inicie sesión).
    suspend fun revisar(): List<Alerta>
}
