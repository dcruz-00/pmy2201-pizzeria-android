package cl.duoc.pizzeriaapp.ui.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.R
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Pantalla principal: bienvenida y resumen. Recibe el texto ya armado por MainViewModel.
@Composable
fun PantallaInicio(estado: EstadoInicio, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Greeting() }
        item { TarjetaResumen(estado.resumen) }
        item {
            Text(
                "Usa el menú ⋮ de la barra superior para gestionar clientes, productos y pedidos.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// Mensaje de bienvenida (función Greeting de la plantilla, desde la semana 4).
// El texto está en ui/src/main/res/values/strings.xml.
@Composable
fun Greeting(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.mensaje_bienvenida),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

@Composable
private fun TarjetaResumen(resumen: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Resumen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(resumen, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

// Como la pantalla solo recibe datos, la vista previa no necesita ViewModel ni repositorios.
@Preview(showBackground = true)
@Composable
private fun PantallaInicioPreview() {
    PizzeriaAppTheme {
        PantallaInicio(
            EstadoInicio(
                "Hay 2 clientes registrados y 2 pedidos realizados. Último cliente registrado: Luis Soto.",
                EstadoOperacion()
            )
        )
    }
}
