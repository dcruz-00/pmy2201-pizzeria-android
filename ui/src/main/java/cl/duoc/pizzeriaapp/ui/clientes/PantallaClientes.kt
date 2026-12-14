package cl.duoc.pizzeriaapp.ui.clientes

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.SelectorChips
import cl.duoc.pizzeriaapp.ui.comun.Titulo
import cl.duoc.pizzeriaapp.utilidades.LARGO_MAXIMO_PREFERENCIAS

// Pantalla de ClientesActivity: formulario de registro y lista de clientes. Recibe el estado de
// ClientesViewModel y avisa de cada acción con una función. No valida, no calcula ni guarda.
// EFT: edición, eliminación, búsqueda, orden e historial de pedidos de cada cliente.

// Funciones de la pantalla (agrupadas para no pasar parámetros sueltos).
class AccionesCliente(
    val onNombre: (String) -> Unit,
    val onTelefono: (String) -> Unit,
    val onCorreo: (String) -> Unit,
    val onDireccion: (String) -> Unit,
    val onPreferencias: (String) -> Unit,
    val onRegistrar: () -> Unit,
    val onCancelarEdicion: () -> Unit,
    val onEditar: (Cliente) -> Unit,
    val onEliminar: (id: Long) -> Unit,
    val onAlternarHistorial: (id: Long) -> Unit,
    val onBuscar: (String) -> Unit,
    val onOrdenar: (OrdenClientes) -> Unit
)

@Composable
fun PantallaClientes(estado: EstadoClientes, acciones: AccionesCliente, modifier: Modifier = Modifier) {
    // Cliente que espera confirmación para eliminarse (id y nombre; null = sin diálogo).
    var aEliminar by rememberSaveable { mutableStateOf<Long?>(null) }

    ListaPantalla(modifier) {
        item(key = "formulario") { FormularioCliente(estado.formulario, estado.puedeRegistrar, acciones) }
        item(key = "titulo") {
            val conteo = if (estado.clientes.size == estado.totalClientes) "${estado.totalClientes}"
            else "${estado.clientes.size} de ${estado.totalClientes}"
            Titulo("Clientes ($conteo)")
        }
        item(key = "filtros") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto("Buscar por nombre, correo o teléfono", estado.busqueda, onCambio = acciones.onBuscar)
                SelectorChips(
                    opciones = OrdenClientes.entries,
                    seleccionado = { it == estado.orden },
                    etiqueta = { it.etiqueta },
                    onElegir = acciones.onOrdenar,
                    clave = { it.name }
                )
            }
        }
        if (estado.clientes.isEmpty()) {
            item(key = "vacio") { Text("Ningún cliente coincide con la búsqueda.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(estado.clientes, key = { "cliente-${it.id}" }) { fila ->
            TarjetaCliente(
                fila,
                expandido = fila.id in estado.expandidos,
                habilitado = estado.puedeRegistrar,
                acciones = acciones,
                onEliminar = { aEliminar = fila.id },
                modifier = Modifier.animateItem()
            )
        }
    }

    aEliminar?.let { id ->
        val nombre = estado.clientes.firstOrNull { it.id == id }?.nombre ?: "este cliente"
        AlertDialog(
            onDismissRequest = { aEliminar = null },
            title = { Text("¿Eliminar a $nombre?") },
            text = { Text("Se eliminarán también su historial de pedidos y su cuenta de acceso. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { aEliminar = null; acciones.onEliminar(id) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { aEliminar = null }) { Text("Volver") } }
        )
    }
}

@Composable
private fun FormularioCliente(formulario: FormularioCliente, habilitado: Boolean, acciones: AccionesCliente) {
    Seccion(if (formulario.editando) "Editar cliente" else "Registrar cliente") {
        CampoTexto("Nombre", formulario.nombre, onCambio = acciones.onNombre)
        CampoTexto("Teléfono", formulario.telefono, KeyboardType.Phone, acciones.onTelefono)
        CampoTexto("Correo", formulario.correo, KeyboardType.Email, acciones.onCorreo)
        CampoTexto("Dirección", formulario.direccion, onCambio = acciones.onDireccion)
        CampoTexto(
            "Preferencias de compra (opcional)", formulario.preferencias, onCambio = acciones.onPreferencias,
            ayuda = "${formulario.preferencias.trim().length}/$LARGO_MAXIMO_PREFERENCIAS · ej.: sin cebolla, paga con tarjeta",
            unaLinea = false
        )
        for (error in formulario.errores) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = acciones.onRegistrar, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
            Text(if (formulario.editando) "Guardar cambios" else "Registrar cliente")
        }
        if (formulario.editando) {
            TextButton(onClick = acciones.onCancelarEdicion, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
                Text("Cancelar edición")
            }
        }
    }
}

@Composable
private fun TarjetaCliente(
    fila: FilaCliente,
    expandido: Boolean,
    habilitado: Boolean,
    acciones: AccionesCliente,
    onEliminar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(fila.nombre, style = MaterialTheme.typography.titleSmall)
            Text(fila.contacto, style = MaterialTheme.typography.bodySmall)
            Text(fila.direccion, style = MaterialTheme.typography.bodySmall)
            fila.preferencias?.let {
                Text("Preferencias: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(fila.resumen, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)

            // EFT: historial desplegable. Se expande y contrae con animación (expandVertically +
            // fadeIn), en vez de aparecer de golpe.
            AnimatedVisibility(
                visible = expandido,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    if (fila.historial.isEmpty()) {
                        Text("Sin pedidos todavía.", style = MaterialTheme.typography.bodySmall)
                    }
                    for (linea in fila.historial) Text("• $linea", style = MaterialTheme.typography.bodySmall)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                TextButton(onClick = { acciones.onAlternarHistorial(fila.id) }) {
                    Text(if (expandido) "Ocultar historial" else "Ver historial")
                }
                // Se muestra siempre, deshabilitado y con el motivo si no se puede: así el usuario
                // sabe por qué, en vez de no encontrar la opción.
                OutlinedButton(onClick = onEliminar, enabled = habilitado && fila.puedeEliminar) { Text("Eliminar") }
                Button(onClick = { acciones.onEditar(fila.cliente) }, enabled = habilitado) { Text("Editar") }
            }
            fila.motivoNoEliminar?.let { motivo ->
                Text(
                    motivo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}
