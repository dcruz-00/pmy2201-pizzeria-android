package cl.duoc.pizzeriaapp.proveedor

import android.net.Uri

// Contrato público del Content Provider de pedidos: lo que necesita saber otra app para leerlos.
// Una app de gestión externa copiaría estas constantes (o usaría las mismas cadenas).
//
// Ejemplo de consulta desde otra app (firmada con la misma llave, ver PERMISO_LEER):
//   contentResolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null)
object ContratoPedidos {
    const val AUTORIDAD = "cl.duoc.pizzeriaapp.pedidos"
    const val RUTA_PEDIDOS = "pedidos"

    // Permiso propio, declarado en el manifest con protectionLevel="signature".
    const val PERMISO_LEER = "cl.duoc.pizzeriaapp.permission.LEER_PEDIDOS"

    // Tipos MIME: "dir" para la lista y "item" para un pedido.
    const val TIPO_LISTA = "vnd.android.cursor.dir/vnd.cl.duoc.pizzeriaapp.pedido"
    const val TIPO_PEDIDO = "vnd.android.cursor.item/vnd.cl.duoc.pizzeriaapp.pedido"

    // content://cl.duoc.pizzeriaapp.pedidos/pedidos       -> todos los pedidos
    // content://cl.duoc.pizzeriaapp.pedidos/pedidos/1001  -> el pedido N° 1001
    // get(): se arma al usarse (Uri es de Android y no existe en las pruebas JVM).
    val URI_PEDIDOS: Uri get() = Uri.parse("content://$AUTORIDAD/$RUTA_PEDIDOS")
}
