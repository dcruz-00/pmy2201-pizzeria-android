package cl.duoc.pizzeriaapp.proveedor

import android.database.Cursor

// Convierte el resultado de una consulta al Content Provider en texto CSV: encabezado con los
// nombres de las columnas y una línea por pedido. Sirve para cualquier consulta (todas las
// columnas o solo algunas).
fun Cursor.aCsv(): String = buildString {
    appendLine(FilasPedidos.lineaCsv(columnNames.toList()))
    while (moveToNext()) {
        val campos = (0 until columnCount).map { i -> if (isNull(i)) null else getString(i) }
        appendLine(FilasPedidos.lineaCsv(campos))
    }
}
