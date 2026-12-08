package cl.duoc.pizzeriaapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.consulta.ConsultaViewModel
import cl.duoc.pizzeriaapp.ui.consulta.PantallaProductos
import cl.duoc.pizzeriaapp.ui.inicio.MainViewModel
import cl.duoc.pizzeriaapp.ui.inicio.PantallaInicio
import cl.duoc.pizzeriaapp.ui.registro.AccionesCliente
import cl.duoc.pizzeriaapp.ui.registro.AccionesPedido
import cl.duoc.pizzeriaapp.ui.registro.PantallaClientes
import cl.duoc.pizzeriaapp.ui.registro.PantallaPedidos
import cl.duoc.pizzeriaapp.ui.registro.RegistroViewModel

// Pantallas de la app. Cada una tiene el título de la barra superior y el ícono del menú.
enum class Pantalla(val titulo: String, val icono: ImageVector) {
    INICIO("Inicio", Icons.Filled.Home),
    CLIENTES("Clientes", Icons.Filled.Person),
    PRODUCTOS("Productos", Icons.AutoMirrored.Filled.List),
    PEDIDOS("Pedidos", Icons.Filled.ShoppingCart)
}

// Tiempos de las transiciones. La pantalla anterior se desvanece (Fade Out) y recién
// entonces aparece la nueva (Fade In): el retraso del Fade In es igual a la duración del
// Fade Out, así las dos pantallas no se mezclan.
// Mensaje mientras se cargan los datos iniciales (los ViewModels todavía no publican estado).
private const val MENSAJE_CARGA_INICIAL = "Cargando datos..."

private const val DURACION_FADE_OUT_MS = 250
private const val DURACION_FADE_IN_MS = 400

private val entradaPantalla = fadeIn(tween(DURACION_FADE_IN_MS, delayMillis = DURACION_FADE_OUT_MS))
private val salidaPantalla = fadeOut(tween(DURACION_FADE_OUT_MS))

// Estructura principal: barra superior con menú, indicador de progreso, avisos (Snackbar)
// y la pantalla elegida. Es el único Composable que conoce los ViewModels: observa su estado
// y entrega a cada pantalla solo los datos que muestra y las funciones de sus acciones.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPizzeria(
    mainViewModel: MainViewModel,
    registroViewModel: RegistroViewModel,
    consultaViewModel: ConsultaViewModel,
    modifier: Modifier = Modifier
) {
    // collectAsStateWithLifecycle: deja de observar cuando la app pasa a segundo plano.
    val inicio by mainViewModel.estado.collectAsStateWithLifecycle()
    val registro by registroViewModel.estado.collectAsStateWithLifecycle()
    val consulta by consultaViewModel.estado.collectAsStateWithLifecycle()

    // Pantalla actual. Es estado de navegación (no de negocio): queda en la vista, y
    // rememberSaveable la conserva al girar el teléfono.
    var pantalla by rememberSaveable { mutableStateOf(Pantalla.INICIO) }

    val snackbar = remember { SnackbarHostState() }
    var avisoEsError by remember { mutableStateOf(false) }

    // Cada ViewModel publica sus propios avisos; ambos se muestran en el mismo Snackbar.
    MostrarAviso(inicio?.operacion?.aviso, snackbar, { avisoEsError = it }, mainViewModel::avisoMostrado)
    MostrarAviso(registro?.operacion?.aviso, snackbar, { avisoEsError = it }, registroViewModel::avisoMostrado)

    val mensajeCarga = inicio?.operacion?.mensajeCarga ?: registro?.operacion?.mensajeCarga

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(pantalla.titulo) },
                navigationIcon = {
                    // Fuera del inicio, la flecha vuelve a la pantalla principal.
                    if (pantalla != Pantalla.INICIO) {
                        IconButton(onClick = { pantalla = Pantalla.INICIO }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al inicio")
                        }
                    }
                },
                actions = {
                    MenuPrincipal(
                        pantallaActual = pantalla,
                        datosCargados = inicio != null,
                        procesando = mensajeCarga != null,
                        onIrA = { pantalla = it },
                        onGenerarResumen = {
                            pantalla = Pantalla.INICIO // el resumen se ve en la pantalla de inicio
                            mainViewModel.generarResumen()
                        }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        snackbarHost = {
            SnackbarHost(snackbar) { datos ->
                val fondo = if (avisoEsError) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.inverseSurface
                val texto = if (avisoEsError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.inverseOnSurface
                Snackbar(
                    snackbarData = datos,
                    containerColor = fondo,
                    contentColor = texto,
                    dismissActionContentColor = texto
                )
            }
        }
    ) { relleno ->
        Column(modifier = Modifier.fillMaxSize().padding(relleno)) {
            // Progreso de las operaciones (registrar, generar resumen), bajo la barra superior.
            ProgresoOperacion(mensajeCarga)

            ContenidoPrincipal(
                pantalla = pantalla,
                cargando = inicio == null,
                contenidoDe = { opcion ->
                    when (opcion) {
                        Pantalla.INICIO -> inicio?.let { PantallaInicio(it) }
                        Pantalla.CLIENTES -> registro?.let { PantallaClientes(it, accionesCliente(registroViewModel)) }
                        Pantalla.PRODUCTOS -> consulta?.let { PantallaProductos(it) }
                        Pantalla.PEDIDOS -> registro?.let { PantallaPedidos(it, accionesPedido(registroViewModel)) }
                    }
                }
            )
        }
    }
}

// Conecta los eventos de las pantallas con las funciones del ViewModel.
private fun accionesCliente(vm: RegistroViewModel) = AccionesCliente(
    onNombre = vm::cambiarNombre,
    onTelefono = vm::cambiarTelefono,
    onCorreo = vm::cambiarCorreo,
    onDireccion = vm::cambiarDireccion,
    onRegistrar = vm::registrarCliente
)

private fun accionesPedido(vm: RegistroViewModel) = AccionesPedido(
    onElegirCliente = vm::elegirCliente,
    onElegirProducto = vm::elegirProducto,
    onDisminuir = vm::disminuirCantidad,
    onAumentar = vm::aumentarCantidad,
    onRegistrar = vm::registrarPedido
)

// Muestra cada aviso nuevo una vez como Snackbar. Al cerrarse, se avisa al ViewModel
// para que lo borre de su estado.
@Composable
private fun MostrarAviso(
    aviso: Aviso?,
    snackbar: SnackbarHostState,
    onTipo: (esError: Boolean) -> Unit,
    onMostrado: () -> Unit
) {
    LaunchedEffect(aviso) {
        if (aviso != null) {
            onTipo(aviso.esError)
            snackbar.showSnackbar(
                message = aviso.texto,
                withDismissAction = true,
                duration = if (aviso.esError) SnackbarDuration.Long else SnackbarDuration.Short
            )
            onMostrado()
        }
    }
}

// Carga inicial y pantallas con sus transiciones. Está en una función aparte (y no dentro del
// Column de AppPizzeria) para que AnimatedVisibility sea la versión general: dentro de un Column,
// Kotlin elegiría ColumnScope.AnimatedVisibility, que anima expandiendo en vez de solo Fade In/Out.
@Composable
private fun ContenidoPrincipal(
    pantalla: Pantalla,
    cargando: Boolean,
    contenidoDe: @Composable (Pantalla) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Carga inicial: el ViewModel todavía no publica datos.
        AnimatedVisibility(
            visible = cargando,
            enter = fadeIn(),
            exit = salidaPantalla,
            modifier = Modifier.align(Alignment.Center)
        ) {
            CargaInicial()
        }

        // Una AnimatedVisibility por pantalla: solo la elegida es visible. Al cambiar de
        // pantalla, la anterior hace Fade Out y la nueva Fade In. Al terminar la carga
        // inicial, la pantalla de inicio aparece con Fade In.
        for (opcion in Pantalla.entries) {
            AnimatedVisibility(
                visible = !cargando && pantalla == opcion,
                enter = entradaPantalla,
                exit = salidaPantalla
            ) {
                contenidoDe(opcion)
            }
        }
    }
}

// Menú desplegable de la barra superior (botón ⋮). Lleva a la gestión de clientes,
// productos y pedidos, y permite generar el resumen.
@Composable
private fun MenuPrincipal(
    pantallaActual: Pantalla,
    datosCargados: Boolean,
    procesando: Boolean,
    onIrA: (Pantalla) -> Unit,
    onGenerarResumen: () -> Unit
) {
    var abierto by remember { mutableStateOf(false) }

    // El Box hace que el menú se despliegue junto al botón que lo abre.
    Box {
        IconButton(onClick = { abierto = true }, enabled = datosCargados) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Abrir menú")
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            for (opcion in Pantalla.entries) {
                DropdownMenuItem(
                    text = { Text(opcion.titulo) },
                    leadingIcon = { Icon(opcion.icono, contentDescription = null) },
                    // La pantalla actual aparece deshabilitada: indica dónde está el usuario.
                    enabled = opcion != pantallaActual,
                    onClick = {
                        abierto = false
                        onIrA(opcion)
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Generar resumen") },
                leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                enabled = !procesando,
                onClick = {
                    abierto = false
                    onGenerarResumen()
                }
            )
        }
    }
}

// Indicador circular con mensaje, mientras se cargan los datos iniciales.
@Composable
private fun CargaInicial() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator()
        Text(MENSAJE_CARGA_INICIAL, style = MaterialTheme.typography.bodyLarge)
    }
}

// Barra de progreso con mensaje ("Registrando pedido...") mientras una operación está en curso.
// Aparece y desaparece con Fade In/Out.
@Composable
private fun ProgresoOperacion(mensaje: String?) {
    // Se guarda el último mensaje para que el texto siga visible mientras la barra se desvanece
    // (en ese momento mensaje ya es null). Se actualiza en un efecto y no durante la composición
    // (retroalimentación S6): la composición solo lee estado, nunca lo modifica.
    var ultimoMensaje by remember { mutableStateOf("") }
    LaunchedEffect(mensaje) {
        if (mensaje != null) ultimoMensaje = mensaje
    }

    AnimatedVisibility(visible = mensaje != null, enter = fadeIn(), exit = fadeOut()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = ultimoMensaje,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}
