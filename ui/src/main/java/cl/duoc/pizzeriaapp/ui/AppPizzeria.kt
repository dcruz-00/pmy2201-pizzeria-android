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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.datos.cargarDemostracion
import cl.duoc.pizzeriaapp.datos.crearPizzeriaInicial
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.ui.theme.PizzeriaAppTheme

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
private const val DURACION_FADE_OUT_MS = 250
private const val DURACION_FADE_IN_MS = 400

private val entradaPantalla = fadeIn(tween(DURACION_FADE_IN_MS, delayMillis = DURACION_FADE_OUT_MS))
private val salidaPantalla = fadeOut(tween(DURACION_FADE_OUT_MS))

// Estructura principal: barra superior con menú, indicador de progreso, avisos (Snackbar)
// y la pantalla elegida. No guarda datos ni llama a la lógica: recibe el estado que publica
// el ViewModel y avisa de las acciones del usuario con funciones. MainActivity conecta ambas partes.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPizzeria(
    estado: EstadoPantalla?,
    onRegistrarCliente: (nombre: String, telefono: String, correo: String, direccion: String) -> Unit,
    onRegistrarPedido: (cliente: Cliente, producto: Producto, cantidad: Int) -> Unit,
    onGenerarResumen: () -> Unit,
    onAvisoMostrado: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Pantalla actual. rememberSaveable la conserva al girar el teléfono.
    var pantalla by rememberSaveable { mutableStateOf(Pantalla.INICIO) }

    val snackbar = remember { SnackbarHostState() }
    var avisoEsError by remember { mutableStateOf(false) }

    // Cada aviso nuevo se muestra una vez como Snackbar. Al cerrarse, se avisa al ViewModel
    // para que lo borre del estado.
    val aviso = estado?.aviso
    LaunchedEffect(aviso) {
        if (aviso != null) {
            avisoEsError = aviso.esError
            snackbar.showSnackbar(
                message = aviso.texto,
                withDismissAction = true,
                duration = if (aviso.esError) SnackbarDuration.Long else SnackbarDuration.Short
            )
            onAvisoMostrado()
        }
    }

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
                        datosCargados = estado != null,
                        procesando = estado?.procesando ?: true,
                        onIrA = { pantalla = it },
                        onGenerarResumen = {
                            pantalla = Pantalla.INICIO // el resumen se ve en la pantalla de inicio
                            onGenerarResumen()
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
            ProgresoOperacion(estado?.mensajeCarga)

            ContenidoPrincipal(estado, pantalla, onRegistrarCliente, onRegistrarPedido)
        }
    }
}

// Carga inicial y pantallas con sus transiciones. Está en una función aparte (y no dentro del
// Column de AppPizzeria) para que AnimatedVisibility sea la versión general: dentro de un Column,
// Kotlin elegiría ColumnScope.AnimatedVisibility, que anima expandiendo en vez de solo Fade In/Out.
@Composable
private fun ContenidoPrincipal(
    estado: EstadoPantalla?,
    pantalla: Pantalla,
    onRegistrarCliente: (String, String, String, String) -> Unit,
    onRegistrarPedido: (Cliente, Producto, Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Carga inicial: todavía no hay estado.
        AnimatedVisibility(
            visible = estado == null,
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
                visible = estado != null && pantalla == opcion,
                enter = entradaPantalla,
                exit = salidaPantalla
            ) {
                if (estado != null) {
                    when (opcion) {
                        Pantalla.INICIO -> PantallaInicio(estado.resumen)
                        Pantalla.CLIENTES -> PantallaClientes(estado, onRegistrarCliente)
                        Pantalla.PRODUCTOS -> PantallaProductos(estado)
                        Pantalla.PEDIDOS -> PantallaPedidos(estado, onRegistrarPedido)
                    }
                }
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
    // (en ese momento mensaje ya es null).
    var ultimoMensaje by remember { mutableStateOf("") }
    if (mensaje != null) ultimoMensaje = mensaje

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

// Vista previa en Android Studio con los datos de demostración.
@Preview(showBackground = true)
@Composable
private fun AppPizzeriaPreview() {
    val pizzeria = crearPizzeriaInicial().apply { cargarDemostracion() }
    PizzeriaAppTheme {
        AppPizzeria(
            estado = pizzeria.crearEstado(aviso = null),
            onRegistrarCliente = { _, _, _, _ -> },
            onRegistrarPedido = { _, _, _ -> },
            onGenerarResumen = {},
            onAvisoMostrado = {}
        )
    }
}
