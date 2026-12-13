package cl.duoc.pizzeriaapp.ui.portal

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion

// Pantalla del portal del cliente (EFT). Etapa 2: bienvenida; la etapa 7 la completa.
@Composable
fun PantallaPortal(estado: EstadoPortal, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item {
            Seccion("Hola, ${estado.cliente.nombre}") {
                Text("Aquí verás el estado de tus pedidos, tu historial y las promociones.")
            }
        }
    }
}
