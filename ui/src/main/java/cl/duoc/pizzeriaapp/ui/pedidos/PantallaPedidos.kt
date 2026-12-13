package cl.duoc.pizzeriaapp.ui.pedidos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.Titulo
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Pantalla de PedidosActivity: formulario de pedido y lista de pedidos registrados.
// Recibe el estado de PedidosViewModel y avisa de cada acción con una función.

class AccionesPedido(
    val onElegirCliente: (Cliente) -> Unit,
    val onElegirProducto: (Producto) -> Unit,
    val onCantidad: (String) -> Unit,
    val onNotas: (String) -> Unit,
    val onRegistrar: () -> Unit,
    val onAvanzar: (id: Int) -> Unit,
    val onCancelar: (id: Int) -> Unit,
    val onCompartir: (texto: String) -> Unit // la Activity lo envía con un intent implícito
)

// LazyColumn (dentro de ListaPantalla): solo dibuja los pedidos visibles, y la lista se
// actualiza sola cada vez que el ViewModel publica un estado nuevo.
@Composable
fun PantallaPedidos(estado: EstadoPedidos, acciones: AccionesPedido, modifier: Modifier = Modifier) {
    // Pedido que espera confirmación para cancelarse (null = sin diálogo). rememberSaveable
    // mantiene el diálogo abierto si se gira el teléfono.
    var pedidoACancelar by rememberSaveable { mutableStateOf<Int?>(null) }

    ListaPantalla(modifier) {
        item { FormularioPedido(estado, acciones) }
        item { Titulo("Pedidos (${estado.pedidos.size})") }
        items(estado.pedidos, key = { "pedido-${it.id}" }) { pedido ->
            TarjetaPedido(
                pedido,
                destacado = pedido.id == estado.destacado,
                habilitado = estado.puedeCambiarPedidos,
                onAvanzar = { acciones.onAvanzar(pedido.id) },
                onCancelar = { pedidoACancelar = pedido.id },
                onCompartir = { acciones.onCompartir(pedido.textoCompartir) }
            )
        }
    }

    pedidoACancelar?.let { id ->
        ConfirmarCancelacion(
            id,
            onConfirmar = {
                pedidoACancelar = null
                acciones.onCancelar(id)
            },
            onDescartar = { pedidoACancelar = null }
        )
    }
}

@Composable
private fun FormularioPedido(estado: EstadoPedidos, acciones: AccionesPedido) {
    val formulario = estado.formulario

    Seccion("Nuevo pedido") {
        Text("Cliente", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(estado.clientes, key = { it.toString() }) { cliente ->
                FilterChip(
                    selected = cliente == formulario.cliente,
                    onClick = { acciones.onElegirCliente(cliente) },
                    label = { Text(cliente.nombre) }
                )
            }
        }

        Text("Producto (★ = en promoción)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(estado.productos, key = { it.producto.toString() }) { opcion ->
                FilterChip(
                    selected = opcion.producto == formulario.producto,
                    onClick = { acciones.onElegirProducto(opcion.producto) },
                    label = { Text(opcion.etiqueta) }
                )
            }
        }

        // Validación en tiempo real: el error llega en el estado y cambia con cada letra.
        CampoTexto(
            etiqueta = "Cantidad",
            valor = formulario.cantidad,
            teclado = KeyboardType.Number,
            onCambio = acciones.onCantidad,
            error = estado.errores.cantidad,
            ayuda = "Máximo $CANTIDAD_MAXIMA_PEDIDO unidades por pedido." // distinto del error de rango
        )
        CampoTexto(
            etiqueta = "Notas (opcional)",
            valor = formulario.notas,
            onCambio = acciones.onNotas,
            error = estado.errores.notas,
            ayuda = "${formulario.notas.trim().length}/$LARGO_MAXIMO_NOTAS caracteres",
            unaLinea = false
        )

        Button(onClick = acciones.onRegistrar, enabled = estado.puedeRegistrar, modifier = Modifier.fillMaxWidth()) {
            Text("Confirmar pedido")
        }
        estado.faltaElegir?.let { texto ->
            Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Cada pedido: título (cliente), descripción breve (estado) y botones para actualizarlo,
// cancelarlo o compartirlo. Solo aparecen los botones que el estado permite.
@Composable
private fun TarjetaPedido(
    pedido: FilaPedido,
    destacado: Boolean,
    habilitado: Boolean,
    onAvanzar: () -> Unit,
    onCancelar: () -> Unit,
    onCompartir: () -> Unit
) {
    // El pedido abierto desde un enlace de confirmación se resalta con el color secundario.
    val colores = if (destacado) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    } else {
        CardDefaults.cardColors()
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = colores) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pedido.numero, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(pedido.cliente, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onCompartir) {
                    Icon(Icons.Filled.Share, contentDescription = "Compartir ${pedido.numero}")
                }
            }
            Text(pedido.estado, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(pedido.detalle, style = MaterialTheme.typography.bodySmall)

            if (pedido.puedeCancelar || pedido.accionAvanzar != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (pedido.puedeCancelar) {
                        OutlinedButton(onClick = onCancelar, enabled = habilitado) { Text("Cancelar") }
                    }
                    pedido.accionAvanzar?.let { texto ->
                        Button(onClick = onAvanzar, enabled = habilitado) { Text(texto) }
                    }
                }
            }
        }
    }
}

// Cancelar no se puede deshacer: se pide confirmación con un diálogo de Material 3.
@Composable
private fun ConfirmarCancelacion(id: Int, onConfirmar: () -> Unit, onDescartar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDescartar,
        title = { Text("¿Cancelar el pedido N° $id?") },
        text = { Text("El pedido quedará cancelado y no se podrá retomar.") },
        confirmButton = { TextButton(onClick = onConfirmar) { Text("Cancelar pedido") } },
        dismissButton = { TextButton(onClick = onDescartar) { Text("Volver") } }
    )
}

@Preview(showBackground = true)
@Composable
private fun TarjetaPedidoPreview() {
    PizzeriaAppTheme {
        TarjetaPedido(
            FilaPedido(
                id = 1003, numero = "Pedido N° 1003", cliente = "Luis Soto", estado = "Listo",
                detalle = "1 x Napolitana · $11.890", accionAvanzar = "Enviar a reparto",
                puedeCancelar = true, textoCompartir = ""
            ),
            destacado = false, habilitado = true, onAvanzar = {}, onCancelar = {}, onCompartir = {}
        )
    }
}
