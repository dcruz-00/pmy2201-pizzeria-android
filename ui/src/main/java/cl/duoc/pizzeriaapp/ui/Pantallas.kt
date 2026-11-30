package cl.duoc.pizzeriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.inventario.Inventario
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.promociones.esPromocionable
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.formatearCLP

// Unidades que se pueden elegir por pedido desde el formulario.
private const val CANTIDAD_MAXIMA_FORMULARIO = 10

// ===================== Pantallas =====================
// Cada pantalla recibe solo lo que muestra y avisa de las acciones con funciones.
// AppPizzeria decide cuál se ve y anima el cambio entre ellas.

// Pantalla principal: bienvenida y resumen.
@Composable
fun PantallaInicio(resumen: ResumenPizzeria, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Greeting() }
        item { TarjetaResumen(resumen) }
        item {
            Text(
                "Usa el menú ⋮ de la barra superior para gestionar clientes, productos y pedidos.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

// Gestión de clientes: formulario de registro y listado (los más recientes primero).
@Composable
fun PantallaClientes(
    estado: EstadoPantalla,
    onRegistrarCliente: (String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    ListaPantalla(modifier) {
        item { FormularioCliente(!estado.procesando, onRegistrarCliente) }
        item { Titulo("Clientes (${estado.clientes.size})") }
        items(estado.clientes.asReversed(), key = { "cliente-$it" }) { cliente -> TarjetaCliente(cliente) }
    }
}

// Gestión de productos: catálogo con precios y promociones, e inventario de ingredientes.
@Composable
fun PantallaProductos(estado: EstadoPantalla, modifier: Modifier = Modifier) {
    ListaPantalla(modifier) {
        item { Titulo("Catálogo (${estado.productos.size})") }
        items(estado.productos, key = { "producto-$it" }) { producto -> TarjetaProducto(producto) }
        item { TarjetaInventario(estado.stock, estado.ultimosMovimientos) }
    }
}

// Gestión de pedidos: formulario de nuevo pedido y listado (los más recientes primero).
@Composable
fun PantallaPedidos(
    estado: EstadoPantalla,
    onRegistrarPedido: (Cliente, Producto, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    ListaPantalla(modifier) {
        item {
            FormularioPedido(estado.clientes, estado.productos, estado.resumen.ultimoCliente, !estado.procesando, onRegistrarPedido)
        }
        item { Titulo("Pedidos (${estado.pedidos.size})") }
        items(estado.pedidos.asReversed(), key = { "pedido-${it.id}" }) { pedido -> TarjetaPedido(pedido) }
    }
}

// Estructura común de las pantallas. LazyColumn solo dibuja los elementos visibles.
// Las claves (key) deben ser únicas dentro de cada LazyColumn.
@Composable
private fun ListaPantalla(modifier: Modifier = Modifier, contenido: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = contenido
    )
}

// ===================== Componentes =====================

// Mensaje de bienvenida (función Greeting de la plantilla, desde la semana 4).
// El texto está en ui/src/main/res/values/strings.xml.
@Composable
fun Greeting(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.mensaje_bienvenida),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

// Mensaje de resumen (Paso 5): se recalcula con cada estado nuevo del ViewModel.
@Composable
private fun TarjetaResumen(resumen: ResumenPizzeria) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Resumen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(mensajeResumen(resumen), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun FormularioCliente(habilitado: Boolean, onRegistrar: (String, String, String, String) -> Unit) {
    // rememberSaveable conserva lo escrito si se gira la pantalla.
    var nombre by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    var direccion by rememberSaveable { mutableStateOf("") }
    var errores by remember { mutableStateOf(emptyList<String>()) }

    Seccion("Registrar cliente") {
        CampoTexto("Nombre", nombre) { nombre = it }
        CampoTexto("Teléfono", telefono, KeyboardType.Phone) { telefono = it }
        CampoTexto("Correo", correo, KeyboardType.Email) { correo = it }
        CampoTexto("Dirección", direccion) { direccion = it }
        for (error in errores) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                // Validación inmediata con el módulo :utilidades. El módulo :datos vuelve a
                // validar al registrar, así la regla no depende de que la pantalla la cumpla.
                errores = erroresCliente(nombre, telefono, correo, direccion)
                if (errores.isEmpty()) {
                    onRegistrar(nombre, telefono, correo, direccion)
                    nombre = ""
                    telefono = ""
                    correo = ""
                    direccion = ""
                }
            },
            enabled = habilitado,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Registrar cliente")
        }
    }
}

@Composable
private fun FormularioPedido(
    clientes: List<Cliente>,
    productos: List<Producto>,
    ultimoCliente: Cliente?,
    habilitado: Boolean,
    onRegistrar: (Cliente, Producto, Int) -> Unit
) {
    var clienteElegido by remember { mutableStateOf<Cliente?>(null) }
    var productoElegido by remember { mutableStateOf<Producto?>(null) }
    var cantidad by rememberSaveable { mutableIntStateOf(1) }

    // Si no se ha elegido un cliente, se propone el último registrado.
    val cliente = clienteElegido ?: ultimoCliente
    val producto = productoElegido

    Seccion("Nuevo pedido") {
        Text("Cliente", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(clientes, key = { it.toString() }) { opcion ->
                FilterChip(
                    selected = opcion == cliente,
                    onClick = { clienteElegido = opcion },
                    label = { Text(opcion.nombre) }
                )
            }
        }

        Text("Producto (★ = en promoción)", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(productos, key = { it.toString() }) { opcion ->
                val promo = if (opcion.esPromocionable()) " ★" else ""
                FilterChip(
                    selected = opcion == producto,
                    onClick = { productoElegido = opcion },
                    label = { Text("${opcion.nombre} · ${formatearCLP(opcion.precio)}$promo") }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Cantidad", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { cantidad-- }, enabled = cantidad > 1) { Text("−") }
            Text("$cantidad", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { cantidad++ }, enabled = cantidad < CANTIDAD_MAXIMA_FORMULARIO) { Text("+") }
        }

        Button(
            onClick = {
                if (cliente != null && producto != null) {
                    onRegistrar(cliente, producto, cantidad)
                    cantidad = 1
                }
            },
            enabled = habilitado && cliente != null && producto != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Registrar pedido")
        }
    }
}

@Composable
private fun TarjetaPedido(pedido: FilaPedido) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "N° ${pedido.id} · ${pedido.cliente}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(formatearCLP(pedido.total), style = MaterialTheme.typography.titleSmall)
            }
            Text(pedido.detalle, style = MaterialTheme.typography.bodySmall)
            Text("Estado: ${pedido.estado}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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

@Composable
private fun TarjetaProducto(producto: Producto) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val promo = if (producto.esPromocionable()) " ★" else ""
                Text("${producto.nombre}$promo", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(formatearCLP(producto.precio), style = MaterialTheme.typography.titleSmall)
            }
            Text(producto.categoria.etiqueta, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TarjetaInventario(stock: Map<String, Int>, movimientos: List<String>) {
    Seccion("Inventario") {
        for ((ingrediente, cantidad) in stock) {
            val alerta = when {
                cantidad == 0 -> " (agotado)"
                cantidad <= Inventario.UMBRAL_STOCK_BAJO -> " (stock bajo)"
                else -> ""
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(ingrediente)
                Text(
                    "$cantidad$alerta",
                    color = if (alerta.isEmpty()) Color.Unspecified else MaterialTheme.colorScheme.error
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text("Últimos movimientos", style = MaterialTheme.typography.titleSmall)
        for (movimiento in movimientos) {
            Text("• $movimiento", style = MaterialTheme.typography.bodySmall)
        }
    }
}

// Tarjeta con título: estructura común de formularios e inventario.
@Composable
private fun Seccion(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            contenido()
        }
    }
}

@Composable
private fun CampoTexto(
    etiqueta: String,
    valor: String,
    teclado: KeyboardType = KeyboardType.Text,
    onCambio: (String) -> Unit
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Titulo(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}
