package cl.duoc.pizzeriaapp.ui.repartidores

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Titulo
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Seguimiento de repartidores: quién está disponible y qué pedido lleva cada uno.
// Solo muestra las filas que prepara RepartidoresViewModel.
@Composable
fun PantallaRepartidores(estado: EstadoRepartidores, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Titulo("Disponibles: ${estado.disponibles} de ${estado.repartidores.size}") }
        items(estado.repartidores, key = { "repartidor-${it.nombre}" }) { fila -> TarjetaRepartidor(fila) }
    }
}

@Composable
private fun TarjetaRepartidor(fila: FilaRepartidor) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(fila.nombre, style = MaterialTheme.typography.titleSmall)
                Text(fila.detalle, style = MaterialTheme.typography.bodySmall)
            }
            // Etiqueta de estado. El color lo distingue y el texto lo dice, para no depender solo del color.
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (fila.disponible) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Text(
                    fila.estado,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PantallaRepartidoresPreview() {
    PizzeriaAppTheme {
        PantallaRepartidores(
            EstadoRepartidores(
                listOf(
                    FilaRepartidor("Pedro", "bicicleta · a 0,8 km · +56 (955) 556-666", "En reparto: pedido N° 1003", false),
                    FilaRepartidor("Carlos", "moto · a 1,2 km · +56 (911) 112-222", "Disponible", true)
                ),
                disponibles = 1
            )
        )
    }
}
