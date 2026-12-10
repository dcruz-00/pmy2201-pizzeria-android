package cl.duoc.pizzeriaapp.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.pizzeriaapp.ui.comun.MarcoPantalla
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.consulta.PantallaProductos
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.inicio.PantallaInicio
import cl.duoc.pizzeriaapp.ui.registro.AccionesCliente
import cl.duoc.pizzeriaapp.ui.registro.AccionesPedido
import cl.duoc.pizzeriaapp.ui.registro.PantallaClientes
import cl.duoc.pizzeriaapp.ui.registro.PantallaPedidos
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel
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
fun AppClientes(viewModel: RegistroViewModel, onVolver: () -> Unit) {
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
                    onRegistrar = viewModel::registrarCliente
                )
            )
        }
    }
}

@Composable
fun AppPedidos(viewModel: RegistroViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = Destino.PEDIDOS.titulo,
        cargando = estado == null,
        onVolver = onVolver,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado
    ) {
        estado?.let {
            PantallaPedidos(
                it,
                AccionesPedido(
                    onElegirCliente = viewModel::elegirCliente,
                    onElegirProducto = viewModel::elegirProducto,
                    onDisminuir = viewModel::disminuirCantidad,
                    onAumentar = viewModel::aumentarCantidad,
                    onRegistrar = viewModel::registrarPedido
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
