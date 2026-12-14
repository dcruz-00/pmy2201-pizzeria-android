package cl.duoc.pizzeriaapp.ui.pedidos

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.SelectorChips
import cl.duoc.pizzeriaapp.ui.comun.Titulo
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Pantalla de PedidosActivity: formulario de pedido y lista de pedidos registrados.
// Recibe el estado de PedidosViewModel y avisa de cada acción con una función.
// EFT: el formulario es un carrito (varias líneas, tamaño, entrega) y la lista tiene búsqueda,
// filtros por estado, orden y la opción de eliminar.

class AccionesPedido(
    val onElegirCliente: (Cliente) -> Unit,
    val onElegirProducto: (Producto) -> Unit,
    val onElegirTamano: (Tamano) -> Unit,
    val onCantidad: (String) -> Unit,
    val onAgregarLinea: () -> Unit,
    val onQuitarLinea: (indice: Int) -> Unit,
    val onElegirEntrega: (TipoEntrega) -> Unit,
    val onDireccion: (String) -> Unit,
    val onHora: (String) -> Unit,
    val onNotas: (String) -> Unit,
    val onRegistrar: () -> Unit,
    val onBuscar: (String) -> Unit,
    val onFiltrar: (FiltroEstado) -> Unit,
    val onOrdenar: (OrdenPedidos) -> Unit,
    val onAvanzar: (id: Int) -> Unit,
    val onCancelar: (id: Int) -> Unit,
    val onEliminar: (id: Int) -> Unit,
    val onAlternarSeguimiento: (id: Int) -> Unit,
    val onCompartir: (texto: String) -> Unit // la Activity lo envía con un intent implícito
)

// Acción que espera confirmación en un diálogo.
private enum class Confirmacion { CANCELAR, ELIMINAR }

// LazyColumn (dentro de ListaPantalla): solo dibuja los pedidos visibles, y la lista se
// actualiza sola cada vez que el ViewModel publica un estado nuevo.
@Composable
fun PantallaPedidos(estado: EstadoPedidos, acciones: AccionesPedido, modifier: Modifier = Modifier) {
    // Pedido y acción que esperan confirmación (null = sin diálogo). rememberSaveable mantiene
    // el diálogo abierto si se gira el teléfono.
    var pendienteId by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendienteAccion by rememberSaveable { mutableStateOf<Confirmacion?>(null) }

    ListaPantalla(modifier) {
        item(key = "formulario") { FormularioPedido(estado, acciones) }
        item(key = "titulo") {
            val conteo = if (estado.pedidos.size == estado.totalPedidos) "${estado.totalPedidos}"
            else "${estado.pedidos.size} de ${estado.totalPedidos}"
            Titulo("Pedidos ($conteo)")
        }
        item(key = "filtros") { FiltrosPedidos(estado, acciones) }
        if (estado.pedidos.isEmpty()) {
            item(key = "vacio") {
                Text(
                    if (estado.totalPedidos == 0) "Todavía no hay pedidos." else "Ningún pedido coincide con el filtro.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(estado.pedidos, key = { "pedido-${it.id}" }) { pedido ->
            TarjetaPedido(
                pedido,
                destacado = pedido.id == estado.destacado,
                habilitado = estado.puedeCambiarPedidos,
                seguimientoAbierto = pedido.id in estado.seguimientoAbierto,
                onAlternarSeguimiento = { acciones.onAlternarSeguimiento(pedido.id) },
                onAvanzar = { acciones.onAvanzar(pedido.id) },
                onCancelar = { pendienteId = pedido.id; pendienteAccion = Confirmacion.CANCELAR },
                onEliminar = { pendienteId = pedido.id; pendienteAccion = Confirmacion.ELIMINAR },
                onCompartir = { acciones.onCompartir(pedido.textoCompartir) },
                // EFT: al filtrar, ordenar o eliminar, las tarjetas se desplazan, aparecen y
                // desaparecen con animación en vez de saltar.
                modifier = Modifier.animateItem()
            )
        }
    }

    val id = pendienteId
    val accion = pendienteAccion
    if (id != null && accion != null) {
        val cerrar = { pendienteId = null; pendienteAccion = null }
        when (accion) {
            Confirmacion.CANCELAR -> Confirmar(
                titulo = "¿Cancelar el pedido N° $id?",
                texto = "El pedido quedará cancelado y no se podrá retomar.",
                confirmar = "Cancelar pedido",
                onConfirmar = { cerrar(); acciones.onCancelar(id) },
                onDescartar = cerrar
            )
            Confirmacion.ELIMINAR -> Confirmar(
                titulo = "¿Eliminar el pedido N° $id?",
                texto = "Se borrará de la lista y del historial. No se puede deshacer.",
                confirmar = "Eliminar",
                onConfirmar = { cerrar(); acciones.onEliminar(id) },
                onDescartar = cerrar
            )
        }
    }
}

@Composable
private fun FormularioPedido(estado: EstadoPedidos, acciones: AccionesPedido) {
    val formulario = estado.formulario

    Seccion("Nuevo pedido") {
        Etiqueta("Cliente")
        SelectorChips(
            opciones = estado.clientes,
            seleccionado = { it == formulario.cliente },
            etiqueta = { it.nombre },
            onElegir = acciones.onElegirCliente,
            clave = { it.correo } // único en la base de datos
        )

        Etiqueta("Producto (★ = en promoción)")
        SelectorChips(
            opciones = estado.productos,
            seleccionado = { it.producto == formulario.producto },
            etiqueta = { it.etiqueta },
            onElegir = { acciones.onElegirProducto(it.producto) },
            clave = { it.producto.toString() }
        )

        if (estado.muestraTamano) {
            Etiqueta("Tamaño")
            SelectorChips(
                opciones = Tamano.entries,
                seleccionado = { it == formulario.tamano },
                etiqueta = { it.etiqueta },
                onElegir = acciones.onElegirTamano,
                clave = { it.name }
            )
        }

        // Validación en tiempo real: el error llega en el estado y cambia con cada letra.
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CampoTexto(
                etiqueta = "Cantidad",
                valor = formulario.cantidad,
                teclado = KeyboardType.Number,
                onCambio = acciones.onCantidad,
                error = estado.errores.cantidad,
                ayuda = "Máximo $CANTIDAD_MAXIMA_PEDIDO.", // distinto del error de rango
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = acciones.onAgregarLinea,
                enabled = estado.puedeAgregar,
                modifier = Modifier.padding(top = 8.dp)
            ) { Text("Agregar") }
        }

        Carrito(estado, acciones)

        HorizontalDivider()
        Etiqueta("Entrega")
        SelectorChips(
            opciones = TipoEntrega.entries,
            seleccionado = { it == formulario.tipoEntrega },
            etiqueta = { it.etiqueta },
            onElegir = acciones.onElegirEntrega,
            clave = { it.name }
        )
        if (formulario.tipoEntrega == TipoEntrega.DESPACHO) {
            CampoTexto(
                etiqueta = "Dirección de entrega (opcional)",
                valor = formulario.direccion,
                onCambio = acciones.onDireccion,
                error = estado.errores.direccion,
                ayuda = formulario.cliente?.let { "Vacía = ${it.direccion}" } ?: "Vacía = la del cliente"
            )
        }
        CampoTexto(
            etiqueta = "Hora programada (opcional)",
            valor = formulario.hora,
            teclado = KeyboardType.Number,
            onCambio = acciones.onHora,
            error = estado.errores.hora,
            ayuda = "HH:MM. Vacía = lo antes posible."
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

// Líneas que se registrarán al confirmar, con el total estimado.
@Composable
private fun Carrito(estado: EstadoPedidos, acciones: AccionesPedido) {
    if (estado.carrito.isEmpty()) return
    Etiqueta(if (estado.carritoEsSeleccion) "Se pedirá (o agrega más productos)" else "Tu pedido")
    estado.carrito.forEachIndexed { indice, linea ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(linea.descripcion, modifier = Modifier.weight(1f))
            Text(linea.subtotal, style = MaterialTheme.typography.bodyMedium)
            if (!estado.carritoEsSeleccion) {
                IconButton(onClick = { acciones.onQuitarLinea(indice) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Quitar ${linea.descripcion}")
                }
            }
        }
    }
    estado.totalEstimado?.let { total ->
        Text("Total con IVA y descuentos: $total", fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FiltrosPedidos(estado: EstadoPedidos, acciones: AccionesPedido) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CampoTexto(
            etiqueta = "Buscar por cliente o N°",
            valor = estado.filtro.busqueda,
            onCambio = acciones.onBuscar
        )
        SelectorChips(
            opciones = estado.opcionesFiltro,
            seleccionado = { it.filtro == estado.filtro.estado },
            etiqueta = { it.etiqueta },
            onElegir = { acciones.onFiltrar(it.filtro) },
            clave = { it.filtro.name }
        )
        SelectorChips(
            opciones = OrdenPedidos.entries,
            seleccionado = { it == estado.filtro.orden },
            etiqueta = { it.etiqueta },
            onElegir = acciones.onOrdenar,
            clave = { it.name }
        )
    }
}

@Composable
private fun Etiqueta(texto: String) {
    Text(texto, style = MaterialTheme.typography.labelLarge)
}

// Cada pedido: título (cliente), estado, entrega, detalle y botones para actualizarlo,
// cancelarlo, eliminarlo o compartirlo. Solo aparecen los botones que el estado permite.
@Composable
private fun TarjetaPedido(
    pedido: FilaPedido,
    destacado: Boolean,
    habilitado: Boolean,
    seguimientoAbierto: Boolean,
    onAlternarSeguimiento: () -> Unit,
    onAvanzar: () -> Unit,
    onCancelar: () -> Unit,
    onEliminar: () -> Unit,
    onCompartir: () -> Unit,
    modifier: Modifier = Modifier
) {
    // El pedido abierto desde un enlace de confirmación se resalta con el color secundario.
    val colores = if (destacado) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    } else {
        CardDefaults.cardColors()
    }
    Card(modifier = modifier.fillMaxWidth(), colors = colores) {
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
            Text(pedido.entrega, style = MaterialTheme.typography.bodySmall)
            Text(pedido.detalle, style = MaterialTheme.typography.bodySmall)

            // EFT: seguimiento del pedido (sus eventos), desplegable con animación.
            AnimatedVisibility(
                visible = seguimientoAbierto,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (linea in pedido.seguimiento) {
                        Text("• $linea", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (pedido.seguimiento.isNotEmpty()) {
                TextButton(onClick = onAlternarSeguimiento) {
                    Text(if (seguimientoAbierto) "Ocultar seguimiento" else "Ver seguimiento (${pedido.seguimiento.size})")
                }
            }

            if (pedido.puedeCancelar || pedido.puedeEliminar || pedido.accionAvanzar != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    if (pedido.puedeEliminar) {
                        OutlinedButton(onClick = onEliminar, enabled = habilitado) { Text("Eliminar") }
                    }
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

// Cancelar y eliminar no se pueden deshacer: se pide confirmación con un diálogo de Material 3.
@Composable
private fun Confirmar(titulo: String, texto: String, confirmar: String, onConfirmar: () -> Unit, onDescartar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDescartar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { TextButton(onClick = onConfirmar) { Text(confirmar) } },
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
                entrega = "Despacho a Los Leones 456 · a las 20:30",
                detalle = "1 x Napolitana mediana · $11.890", accionAvanzar = "Enviar a reparto",
                puedeCancelar = true, puedeEliminar = false, textoCompartir = ""
            ),
            destacado = false, habilitado = true, seguimientoAbierto = false, onAlternarSeguimiento = {},
            onAvanzar = {}, onCancelar = {}, onEliminar = {}, onCompartir = {}
        )
    }
}
