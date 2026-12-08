package cl.duoc.pizzeriaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.ui.AppPizzeria
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Punto de entrada de la app. Solo crea los ViewModels (con sus repositorios) y muestra la
// interfaz; no tiene lógica de negocio ni de presentación.
class MainActivity : ComponentActivity() {

    private val datos: ContenedorDatos get() = (application as PizzeriaApplication).datos

    // by viewModels crea cada ViewModel con su fábrica la primera vez y entrega el mismo al
    // recrear la Activity (por ejemplo, al girar la pantalla).
    private val mainViewModel: MainViewModel by viewModels { MainViewModel.fabrica(datos) }
    private val registroViewModel: RegistroViewModel by viewModels { RegistroViewModel.fabrica(datos) }
    private val consultaViewModel: ConsultaViewModel by viewModels { ConsultaViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PizzeriaAppTheme {
                AppPizzeria(mainViewModel, registroViewModel, consultaViewModel)
            }
        }
    }
}
