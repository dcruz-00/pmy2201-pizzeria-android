package cl.duoc.pizzeriaapp.actividades

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppInicio
import cl.duoc.pizzeriaapp.ui.Destino
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel

// Pantalla principal del personal. Muestra el logo, el resumen y un botón por pantalla; cada
// botón abre otra Activity. EFT: ya no es el punto de entrada (lo es AccesoActivity) y exige
// una sesión del personal (rol por defecto de ActividadBase).
class MainActivity : ActividadBase() {

    // by viewModels crea el ViewModel con su fábrica la primera vez y entrega el mismo al
    // recrear la Activity (por ejemplo, al girar la pantalla).
    private val viewModel: MainViewModel by viewModels { MainViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppInicio(viewModel, onIrA = ::abrir, onCerrarSesion = ::cerrarSesion) }
        // EFT: las alertas automáticas llegan como notificación.
        // Solo al crear la pantalla (no al girarla): si se negó, no se insiste cada vez.
        if (savedInstanceState == null) pedirPermisoNotificaciones("Sin permiso de notificaciones no verás las alertas del local.")
    }

    // Intent explícito: nombra la clase exacta de la Activity que se abre, dentro de esta app.
    private fun abrir(destino: Destino) {
        val actividad = when (destino) {
            Destino.PEDIDOS -> PedidosActivity::class.java
            Destino.CLIENTES -> ClientesActivity::class.java
            Destino.REPARTIDORES -> RepartidoresActivity::class.java
            Destino.PRODUCTOS -> ProductosActivity::class.java
            Destino.ACTIVIDAD -> ActividadActivity::class.java
        }
        startActivity(Intent(this, actividad))
    }
}
