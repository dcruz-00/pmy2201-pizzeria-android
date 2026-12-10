package cl.duoc.pizzeriaapp.ui.comun

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Mensaje mientras se cargan los datos iniciales (el ViewModel todavía no publica estado).
private const val MENSAJE_CARGA_INICIAL = "Cargando datos..."

// La pantalla aparece con Fade In cuando terminan de cargarse los datos (semana 6).
private const val DURACION_FADE_MS = 400

// Estructura común de todas las Activities (semana 8): barra superior con el título y, fuera
// de la pantalla principal, la flecha para volver; barra de progreso de la operación en curso;
// avisos como Snackbar; e indicador de carga hasta que el ViewModel publica su primer estado.
// Reemplaza a AppPizzeria: cada Activity muestra su pantalla dentro de este marco.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarcoPantalla(
    titulo: String,
    cargando: Boolean,
    modifier: Modifier = Modifier,
    onVolver: (() -> Unit)? = null, // null = pantalla principal, sin flecha
    operacion: EstadoOperacion? = null,
    onAvisoMostrado: () -> Unit = {},
    acciones: @Composable RowScope.() -> Unit = {}, // botones a la derecha de la barra superior
    contenido: @Composable () -> Unit
) {
    val snackbar = remember { SnackbarHostState() }
    val aviso = operacion?.aviso
    // Se recuerda el tipo del último aviso para elegir los colores del Snackbar.
    var avisoEsError by remember { mutableStateOf(false) }
    MostrarAviso(aviso, snackbar, { avisoEsError = it }, onAvisoMostrado)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = {
                    if (onVolver != null) {
                        IconButton(onClick = onVolver) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                },
                actions = acciones,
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
            ProgresoOperacion(operacion?.mensajeCarga)
            ContenidoConCarga(cargando, contenido)
        }
    }
}

// Está en una función aparte (y no dentro del Column de MarcoPantalla) para que
// AnimatedVisibility sea la versión general y no ColumnScope.AnimatedVisibility, que anima
// expandiendo en vez de solo Fade In/Out.
@Composable
private fun ContenidoConCarga(cargando: Boolean, contenido: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = cargando,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            CargaInicial()
        }
        AnimatedVisibility(visible = !cargando, enter = fadeIn(tween(DURACION_FADE_MS)), exit = fadeOut()) {
            contenido()
        }
    }
}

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
