package cl.duoc.pizzeriaapp.ui.registro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.Titulo

// Pantallas de clientes y pedidos. Ambas usan RegistroViewModel: reciben su estado y avisan
// de cada acción con una función. No validan, no calculan y no guardan datos.

// ===================== Clientes =====================

// Funciones del formulario de cliente (agrupadas para no pasar cinco parámetros sueltos).
class AccionesCliente(
    val onNombre: (String) -> Unit,
    val onTelefono: (String) -> Unit,
    val onCorreo: (String) -> Unit,
    val onDireccion: (String) -> Unit,
    val onRegistrar: () -> Unit
)

@Composable
fun PantallaClientes(estado: EstadoRegistro, acciones: AccionesCliente, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { FormularioCliente(estado.formularioCliente, estado.puedeRegistrarCliente, acciones) }
        item { Titulo("Clientes (${estado.clientes.size})") }
        items(estado.clientes, key = { "cliente-$it" }) { cliente -> TarjetaCliente(cliente) }
    }
}

@Composable
private fun FormularioCliente(formulario: FormularioCliente, habilitado: Boolean, acciones: AccionesCliente) {
    Seccion("Registrar cliente") {
        CampoTexto("Nombre", formulario.nombre, onCambio = acciones.onNombre)
        CampoTexto("Teléfono", formulario.telefono, KeyboardType.Phone, acciones.onTelefono)
        CampoTexto("Correo", formulario.correo, KeyboardType.Email, acciones.onCorreo)
        CampoTexto("Dirección", formulario.direccion, onCambio = acciones.onDireccion)
        for (error in formulario.errores) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = acciones.onRegistrar, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
            Text("Registrar cliente")
        }
    }
}

@Composable
private fun TarjetaCliente(cliente: Cliente) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(cliente.nombre, style = MaterialTheme.typography.titleSmall)
            Text("${cliente.telefono} · ${cliente.correo}", style = MaterialTheme.typography.bodySmall)
            Text(cliente.direccion, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ===================== Pedidos =====================

class AccionesPedido(
    val onElegirCliente: (Cliente) -> Unit,
    val onElegirProducto: (Producto) -> Unit,
    val onDisminuir: () -> Unit,
    val onAumentar: () -> Unit,
    val onRegistrar: () -> Unit
)

@Composable
fun PantallaPedidos(estado: EstadoRegistro, acciones: AccionesPedido, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { FormularioPedido(estado, acciones) }
        item { Titulo("Pedidos (${estado.pedidos.size})") }
        items(estado.pedidos, key = { "pedido-${it.id}" }) { pedido -> TarjetaPedido(pedido) }
    }
}

@Composable
private fun FormularioPedido(estado: EstadoRegistro, acciones: AccionesPedido) {
    val formulario = estado.formularioPedido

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

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Cantidad", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = acciones.onDisminuir, enabled = estado.puedeDisminuirCantidad) { Text("−") }
            Text("${formulario.cantidad}", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = acciones.onAumentar, enabled = estado.puedeAumentarCantidad) { Text("+") }
        }

        Button(onClick = acciones.onRegistrar, enabled = estado.puedeRegistrarPedido, modifier = Modifier.fillMaxWidth()) {
            Text("Registrar pedido")
        }
    }
}

@Composable
private fun TarjetaPedido(pedido: FilaPedido) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pedido.titulo, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(pedido.total, style = MaterialTheme.typography.titleSmall)
            }
            Text(pedido.detalle, style = MaterialTheme.typography.bodySmall)
            Text("Estado: ${pedido.estado}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
