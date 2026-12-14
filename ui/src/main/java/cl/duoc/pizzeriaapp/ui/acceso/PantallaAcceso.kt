package cl.duoc.pizzeriaapp.ui.acceso

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.ui.R
import cl.duoc.pizzeriaapp.ui.comun.CampoContrasena
import cl.duoc.pizzeriaapp.ui.comun.CampoTexto
import cl.duoc.pizzeriaapp.ui.comun.ListaPantalla
import cl.duoc.pizzeriaapp.ui.comun.Seccion

// Pantalla de AccesoActivity (EFT): un formulario por paso. El cambio de paso se anima con
// Fade Out del formulario anterior y Fade In del nuevo (AnimatedContent).

private const val DURACION_CAMBIO_PASO_MS = 300

class AccionesAcceso(
    val onCorreo: (String) -> Unit,
    val onContrasena: (String) -> Unit,
    val onCodigo: (String) -> Unit,
    val onNueva: (String) -> Unit,
    val onConfirmacion: (String) -> Unit,
    val onAlternarContrasenas: () -> Unit,
    val onIniciarSesion: () -> Unit,
    val onIrARecuperar: () -> Unit,
    val onSolicitarCodigo: () -> Unit,
    val onRestablecer: () -> Unit,
    val onVolver: () -> Unit
)

@Composable
fun PantallaAcceso(estado: EstadoAcceso, acciones: AccionesAcceso, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Encabezado() }
        item {
            AnimatedContent(
                targetState = estado.paso,
                transitionSpec = {
                    fadeIn(tween(DURACION_CAMBIO_PASO_MS)) togetherWith fadeOut(tween(DURACION_CAMBIO_PASO_MS))
                },
                label = "paso de acceso"
            ) { paso ->
                when (paso) {
                    PasoAcceso.INICIAR_SESION -> FormularioInicio(estado, acciones)
                    PasoAcceso.SOLICITAR_CODIGO -> FormularioSolicitud(estado, acciones)
                    PasoAcceso.RESTABLECER -> FormularioRestablecer(estado, acciones)
                }
            }
        }
    }
}

@Composable
private fun Encabezado() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.logo_pizzeria),
            contentDescription = "Logo de la pizzería",
            modifier = Modifier.size(96.dp)
        )
        Text("Pizzería", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FormularioInicio(estado: EstadoAcceso, acciones: AccionesAcceso) {
    val f = estado.formulario
    Seccion("Iniciar sesión") {
        Indicacion(estado.indicacion)
        CampoTexto("Correo", f.correo, KeyboardType.Email, acciones.onCorreo, error = estado.errores.correo)
        CampoContrasena(
            "Contraseña", f.contrasena, f.mostrarContrasenas, acciones.onContrasena, acciones.onAlternarContrasenas,
            error = estado.errores.contrasena
        )
        Button(onClick = acciones.onIniciarSesion, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Ingresar")
        }
        TextButton(onClick = acciones.onIrARecuperar, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("¿Olvidaste tu contraseña o eres cliente nuevo?")
        }
        // Los clientes no se registran solos: los registra el local y ellos activan su cuenta.
        Indicacion("¿Eres cliente? Pide en la pizzería que te registren con tu correo y activa tu cuenta con el enlace de arriba.")
    }
}

@Composable
private fun FormularioSolicitud(estado: EstadoAcceso, acciones: AccionesAcceso) {
    Seccion("Recuperar o activar cuenta") {
        Indicacion(
            "Escribe el correo de tu cuenta. Si eres cliente y todavía no tienes contraseña, usa el " +
                    "correo con que te registraron en la pizzería: así activas tu acceso. Si el correo " +
                    "no está registrado, no llegará ningún código."
        )
        CampoTexto("Correo", estado.formulario.correo, KeyboardType.Email, acciones.onCorreo, error = estado.errores.correo)
        Button(onClick = acciones.onSolicitarCodigo, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Enviar código")
        }
        TextButton(onClick = acciones.onVolver, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Volver a iniciar sesión")
        }
    }
}

@Composable
private fun FormularioRestablecer(estado: EstadoAcceso, acciones: AccionesAcceso) {
    val f = estado.formulario
    Seccion("Nueva contraseña") {
        Indicacion(estado.indicacion)
        CampoTexto(
            "Código de 6 dígitos", f.codigo, KeyboardType.NumberPassword, acciones.onCodigo,
            error = estado.errores.codigo, ayuda = "Vence en 10 minutos."
        )
        CampoContrasena(
            "Contraseña nueva", f.nueva, f.mostrarContrasenas, acciones.onNueva, acciones.onAlternarContrasenas,
            error = estado.errores.nueva, ayuda = "Mínimo 8 caracteres, con letras y números."
        )
        CampoContrasena(
            "Repite la contraseña", f.confirmacion, f.mostrarContrasenas, acciones.onConfirmacion,
            acciones.onAlternarContrasenas, error = estado.errores.confirmacion
        )
        Button(onClick = acciones.onRestablecer, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Cambiar contraseña")
        }
        TextButton(onClick = acciones.onSolicitarCodigo, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Enviar otro código")
        }
        TextButton(onClick = acciones.onVolver, enabled = estado.puedeEnviar, modifier = Modifier.fillMaxWidth()) {
            Text("Volver a iniciar sesión")
        }
    }
}

@Composable
private fun Indicacion(texto: String?) {
    if (texto != null) {
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start
        )
    }
}
