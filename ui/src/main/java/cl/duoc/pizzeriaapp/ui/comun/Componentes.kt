package cl.duoc.pizzeriaapp.ui.comun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

// Componentes visuales reutilizados por las pantallas. Solo presentación.

// Ancho máximo del contenido (semana 8). En un teléfono vertical no influye (la pantalla es más
// angosta); en horizontal o en una tableta evita líneas y tarjetas demasiado anchas, que cuestan
// leer, y deja el contenido centrado, como recomienda Material Design para pantallas grandes.
val ANCHO_MAXIMO_CONTENIDO = 720.dp

// Etiqueta de la lista principal de cada pantalla, para encontrarla en las pruebas de UI.
const val ETIQUETA_LISTA = "lista_pantalla"

// Estructura común de las pantallas. LazyColumn solo dibuja los elementos visibles.
// Las claves (key) deben ser únicas dentro de cada LazyColumn.
@Composable
internal fun ListaPantalla(modifier: Modifier = Modifier, contenido: LazyListScope.() -> Unit) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ANCHO_MAXIMO_CONTENIDO).fillMaxWidth().fillMaxHeight()
                .testTag(ETIQUETA_LISTA),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = contenido
        )
    }
}

// Tarjeta con título: estructura común de formularios e inventario.
@Composable
internal fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            contenido()
        }
    }
}

// OutlinedTextField de Material 3 con el estilo común de la app.
// - error: mensaje del campo (validación en tiempo real); lo pinta en rojo y lo muestra debajo.
// - ayuda: texto de apoyo bajo el campo cuando no hay error (por ejemplo, "Entre 1 y 10").
@Composable
internal fun CampoTexto(
    etiqueta: String,
    valor: String,
    teclado: KeyboardType = KeyboardType.Text,
    onCambio: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    ayuda: String? = null,
    unaLinea: Boolean = true
) {
    val textoInferior = error ?: ayuda
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = unaLinea,
        isError = error != null,
        supportingText = if (textoInferior != null) { { Text(textoInferior) } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        modifier = modifier.fillMaxWidth()
    )
}

// Campo de contraseña (EFT): oculta el texto con puntos y tiene un botón para mostrarlo.
// - KeyboardType.Password: el teclado no guarda ni sugiere lo que se escribe.
// - autoCorrectEnabled = false: sin autocorrección (cambiaría la contraseña).
@Composable
internal fun CampoContrasena(
    etiqueta: String,
    valor: String,
    visible: Boolean,
    onCambio: (String) -> Unit,
    onAlternarVisible: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    ayuda: String? = null
) {
    val textoInferior = error ?: ayuda
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        isError = error != null,
        supportingText = if (textoInferior != null) { { Text(textoInferior) } } else null,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            TextButton(onClick = onAlternarVisible) { Text(if (visible) "Ocultar" else "Mostrar") }
        },
        modifier = modifier.fillMaxWidth()
    )
}

// Fila de chips para elegir una opción (EFT). LazyRow: se desplaza de lado si no caben, y
// solo dibuja los visibles. clave identifica cada chip (sirve para conservar su estado).
@Composable
internal fun <T> SelectorChips(
    opciones: List<T>,
    seleccionado: (T) -> Boolean,
    etiqueta: (T) -> String,
    onElegir: (T) -> Unit,
    clave: (T) -> Any,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(opciones, key = clave) { opcion ->
            FilterChip(
                selected = seleccionado(opcion),
                onClick = { onElegir(opcion) },
                label = { Text(etiqueta(opcion)) },
                enabled = habilitado
            )
        }
    }
}

@Composable
internal fun Titulo(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}
