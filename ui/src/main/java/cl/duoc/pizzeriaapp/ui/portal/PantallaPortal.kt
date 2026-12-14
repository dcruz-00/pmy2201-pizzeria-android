package cl.duoc.pizzeriaapp.ui.portal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.Titulo

// Pantalla del portal del cliente (EFT). Se actualiza sola: cuando el local avanza un pedido,
// la barra de avance se mueve con animación sin que el cliente recargue nada.

private const val DURACION_AVANCE_MS = 600

@Composable
fun PantallaPortal(estado: EstadoPortal, onAlternarSeguimiento: (Int) -> Unit, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item(key = "saludo") {
            Seccion("Hola, ${estado.cliente.nombre}") {
                Text(estado.resumen, color = MaterialTheme.colorScheme.primary)
                estado.datos?.let { datos ->
                    Text("Dirección: ${datos.direccion}", style = MaterialTheme.typography.bodySmall)
                    if (datos.preferencias.isNotBlank()) {
                        Text("Tus preferencias: ${datos.preferencias}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item(key = "titulo-curso") { Titulo("En curso (${estado.enCurso.size})") }
        if (estado.enCurso.isEmpty()) {
            item(key = "sin-curso") { Text("No tienes pedidos en curso.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(estado.enCurso, key = { "curso-${it.id}" }) { pedido ->
            TarjetaPedidoCliente(
                pedido, pedido.id in estado.seguimientoAbierto, { onAlternarSeguimiento(pedido.id) },
                mostrarAvance = true, modifier = Modifier.animateItem()
            )
        }

        if (estado.promociones.isNotEmpty() && estado.promocionVigente != null) {
            item(key = "promos") {
                Seccion(estado.promocionVigente) {
                    for (promo in estado.promociones) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(promo.producto, modifier = Modifier.weight(1f))
                            Text(promo.antes, textDecoration = TextDecoration.LineThrough, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(promo.ahora, fontWeight = FontWeight.Bold)
                            Text("-${promo.porcentaje} %", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text("Los precios no incluyen IVA.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item(key = "titulo-historial") { Titulo("Historial (${estado.historial.size})") }
        items(estado.historial, key = { "historial-${it.id}" }) { pedido ->
            TarjetaPedidoCliente(
                pedido, pedido.id in estado.seguimientoAbierto, { onAlternarSeguimiento(pedido.id) },
                mostrarAvance = false, modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun TarjetaPedidoCliente(
    pedido: PedidoCliente,
    seguimientoAbierto: Boolean,
    onAlternarSeguimiento: () -> Unit,
    mostrarAvance: Boolean,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(pedido.titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(pedido.estado, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (mostrarAvance) {
                // EFT: animateFloatAsState interpola la barra desde el avance anterior al nuevo.
                val avance by animateFloatAsState(pedido.avance, tween(DURACION_AVANCE_MS), label = "avance del pedido")
                LinearProgressIndicator(progress = { avance }, modifier = Modifier.fillMaxWidth())
                Text(pedido.etapas, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(pedido.entrega, style = MaterialTheme.typography.bodySmall)
            Text(pedido.detalle, style = MaterialTheme.typography.bodySmall)

            AnimatedVisibility(
                visible = seguimientoAbierto,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (linea in pedido.seguimiento) {
                        Text("• $linea", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (pedido.seguimiento.isNotEmpty()) {
                TextButton(onClick = onAlternarSeguimiento) {
                    Text(if (seguimientoAbierto) "Ocultar seguimiento" else "Ver seguimiento")
                }
            }
        }
    }
}
