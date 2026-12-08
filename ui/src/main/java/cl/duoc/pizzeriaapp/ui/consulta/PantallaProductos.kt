package cl.duoc.pizzeriaapp.ui.consulta

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.Titulo

// Gestión de productos: catálogo con precios y promociones, e inventario de ingredientes.
// Solo muestra las filas que prepara ConsultaViewModel.
@Composable
fun PantallaProductos(estado: EstadoConsulta, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Titulo("Catálogo (${estado.productos.size})") }
        items(estado.productos, key = { "producto-${it.nombre}-${it.categoria}" }) { producto -> TarjetaProducto(producto) }
        item { TarjetaInventario(estado.stock, estado.ultimosMovimientos) }
    }
}

@Composable
private fun TarjetaProducto(producto: FilaProducto) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(producto.nombre, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(producto.precio, style = MaterialTheme.typography.titleSmall)
            }
            Text(producto.categoria, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TarjetaInventario(stock: List<FilaStock>, movimientos: List<String>) {
    Seccion("Inventario") {
        for (fila in stock) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fila.ingrediente)
                Text(
                    fila.cantidad,
                    color = if (fila.enAlerta) MaterialTheme.colorScheme.error else Color.Unspecified
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text("Últimos movimientos", style = MaterialTheme.typography.titleSmall)
        for (movimiento in movimientos) {
            Text("• $movimiento", style = MaterialTheme.typography.bodySmall)
        }
    }
}
