package cl.duoc.pizzeriaapp.proveedor

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import cl.duoc.pizzeriaapp.PizzeriaApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

// Content Provider de solo lectura que comparte los pedidos del día con otras apps
// (por ejemplo, una app de gestión que exporta la lista).
// - Lo protege el permiso LEER_PEDIDOS (manifest): sin él, Android rechaza la consulta con
//   SecurityException antes de llegar a query().
// - Lee del mismo repositorio que las pantallas: siempre entrega los datos actuales.
// - Insertar, actualizar o borrar no se permite: los pedidos solo cambian desde la app.
class PedidosProvider : ContentProvider() {

    private val rutas = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(ContratoPedidos.AUTORIDAD, ContratoPedidos.RUTA_PEDIDOS, LISTA)
        addURI(ContratoPedidos.AUTORIDAD, "${ContratoPedidos.RUTA_PEDIDOS}/#", PEDIDO) // # = número
    }

    // onCreate corre antes que PizzeriaApplication.onCreate: no se toca nada aquí. Los datos
    // se piden en cada consulta, cuando la app ya está creada.
    override fun onCreate(): Boolean = true

    // projection: columnas pedidas (null = todas). selection y sortOrder no se usan: se entregan
    // en orden de registro y el filtro por pedido va en la URI.
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val app = requireNotNull(context).applicationContext as PizzeriaApplication
        // query() es síncrona y Android la llama en un hilo de fondo cuando consulta otra app.
        // runBlocking espera al repositorio. Por eso la app misma la llama desde Dispatchers.IO.
        val pedidos = runBlocking { app.datos.pedidos.pedidos.first() }
        val elegidos = when (rutas.match(uri)) {
            LISTA -> pedidos
            PEDIDO -> pedidos.filter { it.id.toLong() == ContentUris.parseId(uri) }
            else -> throw IllegalArgumentException("URI no soportada: $uri")
        }

        val columnas = projection?.toList() ?: FilasPedidos.COLUMNAS
        val indices = columnas.map { nombre ->
            FilasPedidos.COLUMNAS.indexOf(nombre).also { require(it >= 0) { "Columna desconocida: $nombre" } }
        }
        return MatrixCursor(columnas.toTypedArray(), elegidos.size).apply {
            for (pedido in elegidos) {
                val valores = FilasPedidos.valores(pedido)
                addRow(indices.map { valores[it] })
            }
        }
    }

    override fun getType(uri: Uri): String? = when (rutas.match(uri)) {
        LISTA -> ContratoPedidos.TIPO_LISTA
        PEDIDO -> ContratoPedidos.TIPO_PEDIDO
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = soloLectura()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = soloLectura()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = soloLectura()

    private fun soloLectura(): Nothing =
        throw UnsupportedOperationException("El proveedor de pedidos es de solo lectura.")

    private companion object {
        const val LISTA = 1
        const val PEDIDO = 2
    }
}
