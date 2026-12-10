package cl.duoc.pizzeriaapp.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.pizzeriaapp.ui.clientes.AccionesCliente
import cl.duoc.pizzeriaapp.ui.clientes.ClientesViewModel
import cl.duoc.pizzeriaapp.ui.clientes.PantallaClientes
import cl.duoc.pizzeriaapp.ui.comun.MarcoPantalla
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.consulta.PantallaProductos
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.inicio.PantallaInicio
import cl.duoc.pizzeriaapp.ui.pedidos.AccionesPedido
import cl.duoc.pizzeriaapp.ui.pedidos.PantallaPedidos
import cl.duoc.pizzeriaapp.ui.pedidos.PedidosViewModel
import cl.duoc.pizzeriaapp.ui.repartidores.PantallaRepartidores
import cl.duoc.pizzeriaapp.ui.repartidores.RepartidoresViewModel

// Pantallas a las que se llega desde la principal. Cada una es una Activity distinta (en :app);
// :ui no conoce las Activities: solo avisa a dónde ir y la Activity arma el intent explícito.
enum class Destino(val titulo: String, val icono: ImageVector) {
    PEDIDOS("Pedidos", Icons.Filled.ShoppingCart),
    CLIENTES("Clientes", Icons.Filled.Person),
    REPARTIDORES("Repartidores", Icons.Filled.LocationOn),
    PRODUCTOS("Productos", Icons.AutoMirrored.Filled.List)
}

// Un Composable de entrada por Activity. Son los únicos que conocen los ViewModels: observan
// su estado y entregan a cada pantalla solo los datos que muestra y las funciones de sus acciones.
// collectAsStateWithLifecycle deja de observar cuando la Activity pasa a segundo plano.

@Composable
fun AppInicio(viewModel: MainViewModel, onIrA: (Destino) -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = "Pizzería",
        cargando = estado == null,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado
    ) {
        estado?.let { PantallaInicio(it, onIrA = onIrA, onGenerarResumen = viewModel::generarResumen) }
    }
}

@Composable
fun AppClientes(viewModel: ClientesViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = Destino.CLIENTES.titulo,
        cargando = estado == null,
        onVolver = onVolver,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado
    ) {
        estado?.let {
            PantallaClientes(
                it,
                AccionesCliente(
                    onNombre = viewModel::cambiarNombre,
                    onTelefono = viewModel::cambiarTelefono,
                    onCorreo = viewModel::cambiarCorreo,
                    onDireccion = viewModel::cambiarDireccion,
                    onRegistrar = viewModel::registrar
                )
            )
        }
    }
}

// onCompartir: la Activity envía el texto a otra app con un intent implícito (ACTION_SEND).
// onExportar: la Activity lee los pedidos desde el Content Provider y los comparte como CSV.
@Composable
fun AppPedidos(
    viewModel: PedidosViewModel,
    onVolver: () -> Unit,
    onCompartir: (String) -> Unit,
    onExportar: () -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = Destino.PEDIDOS.titulo,
        cargando = estado == null,
        onVolver = onVolver,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado,
        acciones = { TextButton(onClick = onExportar, enabled = estado != null) { Text("Exportar") } }
    ) {
        estado?.let {
            PantallaPedidos(
                it,
                AccionesPedido(
                    onElegirCliente = viewModel::elegirCliente,
                    onElegirProducto = viewModel::elegirProducto,
                    onCantidad = viewModel::cambiarCantidad,
                    onNotas = viewModel::cambiarNotas,
                    onRegistrar = viewModel::registrar,
                    onAvanzar = viewModel::avanzarEstado,
                    onCancelar = viewModel::cancelar,
                    onCompartir = onCompartir
                )
            )
        }
    }
}

@Composable
fun AppRepartidores(viewModel: RepartidoresViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(titulo = Destino.REPARTIDORES.titulo, cargando = estado == null, onVolver = onVolver) {
        estado?.let { PantallaRepartidores(it) }
    }
}

@Composable
fun AppProductos(viewModel: ConsultaViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(titulo = Destino.PRODUCTOS.titulo, cargando = estado == null, onVolver = onVolver) {
        estado?.let { PantallaProductos(it) }
    }
}
