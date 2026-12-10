package cl.duoc.pizzeriaapp.ui.clientes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion
import cl.duoc.pizzeriaapp.ui.comun.Titulo

// Pantalla de ClientesActivity: formulario de registro y lista de clientes. Recibe el estado de
// ClientesViewModel y avisa de cada acción con una función. No valida, no calcula ni guarda.

// Funciones del formulario (agrupadas para no pasar cinco parámetros sueltos).
class AccionesCliente(
    val onNombre: (String) -> Unit,
    val onTelefono: (String) -> Unit,
    val onCorreo: (String) -> Unit,
    val onDireccion: (String) -> Unit,
    val onRegistrar: () -> Unit
)

@Composable
fun PantallaClientes(estado: EstadoClientes, acciones: AccionesCliente, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { FormularioCliente(estado.formulario, estado.puedeRegistrar, acciones) }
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
