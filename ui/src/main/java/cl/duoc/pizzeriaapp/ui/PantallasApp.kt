package cl.duoc.pizzeriaapp.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.pizzeriaapp.ui.acceso.AccesoViewModel
import cl.duoc.pizzeriaapp.ui.actividad.AccionesActividad
import cl.duoc.pizzeriaapp.ui.actividad.ActividadViewModel
import cl.duoc.pizzeriaapp.ui.actividad.PantallaActividad
import cl.duoc.pizzeriaapp.ui.acceso.AccionesAcceso
import cl.duoc.pizzeriaapp.ui.acceso.PantallaAcceso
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
import cl.duoc.pizzeriaapp.ui.portal.PantallaPortal
import cl.duoc.pizzeriaapp.ui.portal.PortalClienteViewModel
import cl.duoc.pizzeriaapp.ui.repartidores.PantallaRepartidores
import cl.duoc.pizzeriaapp.ui.repartidores.RepartidoresViewModel

// Pantallas a las que se llega desde la principal. Cada una es una Activity distinta (en :app);
// :ui no conoce las Activities: solo avisa a dónde ir y la Activity arma el intent explícito.
enum class Destino(val titulo: String, val icono: ImageVector) {
    PEDIDOS("Pedidos", Icons.Filled.ShoppingCart),
    CLIENTES("Clientes", Icons.Filled.Person),
    REPARTIDORES("Repartidores", Icons.Filled.LocationOn),
    PRODUCTOS("Productos", Icons.AutoMirrored.Filled.List),
    ACTIVIDAD("Actividad", Icons.Filled.DateRange) // EFT: registro de actividad
}

// Un Composable de entrada por Activity. Son los únicos que conocen los ViewModels: observan
// su estado y entregan a cada pantalla solo los datos que muestra y las funciones de sus acciones.
// collectAsStateWithLifecycle deja de observar cuando la Activity pasa a segundo plano.

// EFT: pantalla de acceso (inicio de sesión y recuperación de contraseña).
@Composable
fun AppAcceso(viewModel: AccesoViewModel) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = "Acceso",
        cargando = estado == null,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado
    ) {
        estado?.let {
            PantallaAcceso(
                it,
                AccionesAcceso(
                    onCorreo = viewModel::cambiarCorreo,
                    onContrasena = viewModel::cambiarContrasena,
                    onCodigo = viewModel::cambiarCodigo,
                    onNueva = viewModel::cambiarNueva,
                    onConfirmacion = viewModel::cambiarConfirmacion,
                    onAlternarContrasenas = viewModel::alternarContrasenas,
                    onIniciarSesion = viewModel::iniciarSesion,
                    onIrARecuperar = viewModel::irARecuperar,
                    onSolicitarCodigo = viewModel::solicitarCodigo,
                    onRestablecer = viewModel::restablecer,
                    onVolver = viewModel::volverAlInicio
                )
            )
        }
    }
}

// EFT: registro de actividad.
@Composable
fun AppActividad(viewModel: ActividadViewModel, onVolver: () -> Unit, onRevisarAlertas: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = "Actividad",
        cargando = estado == null,
        onVolver = onVolver,
        acciones = {
            // EFT: pide a WorkManager una revisión de alertas en este momento (para la demostración).
            IconButton(onClick = onRevisarAlertas) {
                Icon(Icons.Filled.Notifications, contentDescription = "Revisar alertas ahora")
            }
        }
    ) {
        estado?.let {
            PantallaActividad(
                it,
                AccionesActividad(
                    onCategoria = viewModel::filtrarCategoria,
                    onPeriodo = viewModel::filtrarPeriodo,
                    onBuscar = viewModel::buscar
                )
            )
        }
    }
}

// EFT: portal del cliente.
@Composable
fun AppPortalCliente(viewModel: PortalClienteViewModel, onCerrarSesion: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = "Mis pedidos",
        cargando = estado == null,
        acciones = { BotonCerrarSesion(onCerrarSesion) }
    ) {
        estado?.let { PantallaPortal(it, onAlternarSeguimiento = viewModel::alternarSeguimiento) }
    }
}

// Botón de la barra superior para cerrar sesión (EFT).
@Composable
fun BotonCerrarSesion(onCerrarSesion: () -> Unit) {
    IconButton(onClick = onCerrarSesion) {
        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión")
    }
}

@Composable
fun AppInicio(viewModel: MainViewModel, onIrA: (Destino) -> Unit, onCerrarSesion: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    MarcoPantalla(
        titulo = "Pizzería",
        cargando = estado == null,
        operacion = estado?.operacion,
        onAvisoMostrado = viewModel::avisoMostrado,
        acciones = { BotonCerrarSesion(onCerrarSesion) }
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
                    onPreferencias = viewModel::cambiarPreferencias,
                    onRegistrar = viewModel::registrar,
                    onCancelarEdicion = viewModel::cancelarEdicion,
                    onEditar = viewModel::editarCliente,
                    onEliminar = viewModel::eliminar,
                    onAlternarHistorial = viewModel::alternarHistorial,
                    onBuscar = viewModel::buscar,
                    onOrdenar = viewModel::ordenar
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
                    onElegirTamano = viewModel::elegirTamano,
                    onCantidad = viewModel::cambiarCantidad,
                    onAgregarLinea = viewModel::agregarLinea,
                    onQuitarLinea = viewModel::quitarLinea,
                    onElegirEntrega = viewModel::elegirTipoEntrega,
                    onDireccion = viewModel::cambiarDireccion,
                    onHora = viewModel::cambiarHora,
                    onNotas = viewModel::cambiarNotas,
                    onRegistrar = viewModel::registrar,
                    onBuscar = viewModel::buscar,
                    onFiltrar = viewModel::filtrarPorEstado,
                    onOrdenar = viewModel::ordenar,
                    onAvanzar = viewModel::avanzarEstado,
                    onCancelar = viewModel::cancelar,
                    onEliminar = viewModel::eliminar,
                    onAlternarSeguimiento = viewModel::alternarSeguimiento,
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
