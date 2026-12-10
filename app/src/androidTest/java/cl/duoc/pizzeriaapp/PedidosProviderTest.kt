package cl.duoc.pizzeriaapp

import android.content.ContentValues
import android.content.pm.PermissionInfo
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.pizzeriaapp.proveedor.ContratoPedidos
import cl.duoc.pizzeriaapp.proveedor.FilasPedidos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Content Provider de pedidos. La prueba corre en el proceso de la app (mismo usuario de
// Android), así que puede consultarlo sin pedir el permiso; el permiso se verifica en su
// configuración. La denegación a otra app se prueba con adb (ver README).
@RunWith(AndroidJUnit4::class)
class PedidosProviderTest {

    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver = contexto.contentResolver

    @Test
    fun la_lista_trae_todas_las_columnas_y_los_pedidos_de_demostracion() {
        resolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null)!!.use { cursor ->
            assertEquals(FilasPedidos.COLUMNAS, cursor.columnNames.toList())
            val ids = buildList { while (cursor.moveToNext()) add(cursor.getInt(0)) }
            assertTrue(ids.containsAll(listOf(1001, 1003)))
        }
    }

    @Test
    fun un_pedido_por_su_numero_y_solo_las_columnas_pedidas() {
        val uri = Uri.withAppendedPath(ContratoPedidos.URI_PEDIDOS, "1003")
        resolver.query(uri, arrayOf(FilasPedidos.CLIENTE, FilasPedidos.TOTAL), null, null, null)!!.use { cursor ->
            assertEquals(1, cursor.count)
            assertEquals(listOf("cliente", "total"), cursor.columnNames.toList())
            cursor.moveToFirst()
            assertEquals("Luis Soto", cursor.getString(0))
        }
        val inexistente = Uri.withAppendedPath(ContratoPedidos.URI_PEDIDOS, "9999")
        resolver.query(inexistente, null, null, null, null)!!.use { assertEquals(0, it.count) }
    }

    @Test
    fun tipos_mime_y_solo_lectura() {
        assertEquals(ContratoPedidos.TIPO_LISTA, resolver.getType(ContratoPedidos.URI_PEDIDOS))
        assertThrows(UnsupportedOperationException::class.java) {
            resolver.insert(ContratoPedidos.URI_PEDIDOS, ContentValues())
        }
    }

    @Test
    fun el_proveedor_exige_el_permiso_propio_de_nivel_signature() {
        val proveedor = contexto.packageManager.resolveContentProvider(ContratoPedidos.AUTORIDAD, 0)!!
        assertEquals(ContratoPedidos.PERMISO_LEER, proveedor.readPermission)
        assertEquals(ContratoPedidos.PERMISO_LEER, proveedor.writePermission)

        val permiso = contexto.packageManager.getPermissionInfo(ContratoPedidos.PERMISO_LEER, 0)
        @Suppress("DEPRECATION") // protection (API 28) no existe en la API 24 mínima
        assertEquals(PermissionInfo.PROTECTION_SIGNATURE, permiso.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
    }
}
