package cl.duoc.pizzeriaapp.actividades

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppInicio
import cl.duoc.pizzeriaapp.ui.Destino
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel

// Pantalla principal y punto de entrada de la app (LAUNCHER en el manifest).
// Muestra el logo, el resumen y un botón por pantalla; cada botón abre otra Activity.
class MainActivity : ActividadBase() {

    // by viewModels crea el ViewModel con su fábrica la primera vez y entrega el mismo al
    // recrear la Activity (por ejemplo, al girar la pantalla).
    private val viewModel: MainViewModel by viewModels { MainViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppInicio(viewModel, onIrA = ::abrir) }
    }

    // Intent explícito: nombra la clase exacta de la Activity que se abre, dentro de esta app.
    private fun abrir(destino: Destino) {
        val actividad = when (destino) {
            Destino.PEDIDOS -> PedidosActivity::class.java
            Destino.CLIENTES -> ClientesActivity::class.java
            Destino.REPARTIDORES -> RepartidoresActivity::class.java
            Destino.PRODUCTOS -> ProductosActivity::class.java
        }
        startActivity(Intent(this, actividad))
    }
}
