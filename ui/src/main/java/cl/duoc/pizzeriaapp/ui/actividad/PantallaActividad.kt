package cl.duoc.pizzeriaapp.ui.actividad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.CategoriaEvento
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.SelectorChips
import cl.duoc.pizzeriaapp.ui.comun.Titulo

class AccionesActividad(
    val onCategoria: (CategoriaEvento?) -> Unit,
    val onPeriodo: (Periodo) -> Unit,
    val onBuscar: (String) -> Unit
)

// Pantalla de ActividadActivity (EFT): registro de todo lo que pasó en la app, con filtros.
// Se actualiza sola: cada acción nueva aparece arriba sin recargar.
@Composable
fun PantallaActividad(estado: EstadoActividad, acciones: AccionesActividad, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item(key = "filtros") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto("Buscar (N° de pedido, cliente, usuario...)", estado.filtro.busqueda, onCambio = acciones.onBuscar)
                SelectorChips(
                    opciones = estado.categorias,
                    seleccionado = { it.categoria == estado.filtro.categoria },
                    etiqueta = { it.etiqueta },
                    onElegir = { acciones.onCategoria(it.categoria) },
                    clave = { it.categoria?.name ?: "todas" }
                )
                SelectorChips(
                    opciones = Periodo.entries,
                    seleccionado = { it == estado.filtro.periodo },
                    etiqueta = { it.etiqueta },
                    onElegir = acciones.onPeriodo,
                    clave = { it.name }
                )
            }
        }
        item(key = "titulo") { Titulo("Eventos (${estado.eventos.size} de ${estado.total})") }
        if (estado.eventos.isEmpty()) {
            item(key = "vacio") { Text("No hay eventos con estos filtros.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(estado.eventos, key = { "evento-${it.id}" }) { evento ->
            TarjetaEvento(evento, Modifier.animateItem())
        }
    }
}

@Composable
private fun TarjetaEvento(evento: FilaEvento, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row {
                Text(evento.titulo, style = MaterialTheme.typography.labelLarge, color = colorDe(evento.categoria), modifier = Modifier.weight(1f))
                Text(evento.momento, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(evento.descripcion, style = MaterialTheme.typography.bodyMedium)
            Text(evento.autor, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Color del título según la categoría, para distinguirlas de un vistazo (colores del tema).
@Composable
private fun colorDe(categoria: CategoriaEvento): Color = when (categoria) {
    CategoriaEvento.PEDIDOS -> MaterialTheme.colorScheme.primary
    CategoriaEvento.CLIENTES -> MaterialTheme.colorScheme.secondary
    CategoriaEvento.ACCESO -> MaterialTheme.colorScheme.tertiary
    CategoriaEvento.ALERTAS -> MaterialTheme.colorScheme.error
}
