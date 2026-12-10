package cl.duoc.pizzeriaapp.ui.inicio

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.Destino
import cl.duoc.pizzeriaapp.ui.R
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Pantalla principal (semana 8): logo, bienvenida, resumen breve de la app y un botón por
// cada pantalla. Recibe el texto ya armado por MainViewModel; al tocar un botón solo avisa
// el destino, y la Activity abre la pantalla con un intent explícito.
@Composable
fun PantallaInicio(
    estado: EstadoInicio,
    onIrA: (Destino) -> Unit,
    onGenerarResumen: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListaPantalla(modifier) {
        item { Encabezado() }
        item { TarjetaResumen(estado.resumen) }
        item { BotonesDestino(onIrA) }
        item {
            OutlinedButton(
                onClick = onGenerarResumen,
                enabled = !estado.operacion.enCurso,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Generar resumen")
            }
        }
    }
}

// Logo (Image, el equivalente de ImageView en Compose) y bienvenida, centrados.
@Composable
private fun Encabezado() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.logo_pizzeria),
            contentDescription = "Logo de la pizzería",
            modifier = Modifier.size(120.dp)
        )
        Greeting()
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
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

// Resumen breve de la app (Text, el equivalente de TextView en Compose).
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

// Ancho desde el que los botones van de a dos por fila (teléfono en horizontal o tableta).
private val ANCHO_DOS_COLUMNAS = 480.dp

// Botones de navegación. BoxWithConstraints entrega el ancho disponible: en una pantalla
// angosta va un botón por fila; en una ancha, dos, para no tener botones larguísimos.
@Composable
private fun BotonesDestino(onIrA: (Destino) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columnas = if (maxWidth >= ANCHO_DOS_COLUMNAS) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (fila in Destino.entries.chunked(columnas)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (destino in fila) {
                        BotonDestino(destino, onClick = { onIrA(destino) }, modifier = Modifier.weight(1f))
                    }
                    // Fila incompleta (número impar de destinos): el espacio mantiene el ancho.
                    if (fila.size < columnas) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BotonDestino(destino: Destino, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier) {
        Icon(destino.icono, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(destino.titulo)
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
            ),
            onIrA = {},
            onGenerarResumen = {}
        )
    }
}
