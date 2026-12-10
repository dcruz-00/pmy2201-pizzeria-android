package cl.duoc.pizzeriaapp.proveedor

import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class FilasPedidosTest {

    private val datos = ContenedorDatos(latenciaMs = 0, hoy = { LocalDate.of(2026, 11, 15) })

    @Test
    fun cada_pedido_se_convierte_en_una_fila_con_todas_las_columnas() = runBlocking {
        val luis = datos.pedidos.pedidos.first().first { it.id == 1003 }

        val fila = FilasPedidos.valores(luis)

        assertEquals(FilasPedidos.COLUMNAS.size, fila.size)
        val porColumna = FilasPedidos.COLUMNAS.zip(fila).toMap()
        assertEquals(1003, porColumna[FilasPedidos.ID])
        assertEquals("Luis Soto", porColumna[FilasPedidos.CLIENTE])
        assertEquals("1 x Napolitana", porColumna[FilasPedidos.PRODUCTOS])
        assertEquals("EN_PREPARACION", porColumna[FilasPedidos.ESTADO])
        assertEquals(null, porColumna[FilasPedidos.REPARTIDOR])
    }

    @Test
    fun csv_usa_punto_y_coma_y_protege_los_campos_especiales() {
        assertEquals("1003;Luis Soto;;11890", FilasPedidos.lineaCsv(listOf(1003, "Luis Soto", null, 11890)))
        assertEquals("\"a;b\";\"dijo \"\"hola\"\"\"", FilasPedidos.lineaCsv(listOf("a;b", "dijo \"hola\"")))
    }
}
