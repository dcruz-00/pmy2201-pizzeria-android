package cl.duoc.pizzeriaapp.bd

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalTime

// SQLite solo guarda números, texto y bytes. Estos conversores le dicen a Room cómo guardar
// los tipos de Kotlin que no son de SQLite. Los enum (EstadoPedido) Room los guarda solo,
// por su nombre.
internal class Convertidores {

    // LocalDate <-> días desde el 1970-01-01. Como número se puede ordenar y comparar en SQL.
    @TypeConverter
    fun desdeFecha(fecha: LocalDate?): Long? = fecha?.toEpochDay()

    @TypeConverter
    fun aFecha(dias: Long?): LocalDate? = dias?.let { LocalDate.ofEpochDay(it) }

    // LocalTime <-> segundos desde la medianoche (EFT: hora programada de entrega).
    @TypeConverter
    fun desdeHora(hora: LocalTime?): Int? = hora?.toSecondOfDay()

    @TypeConverter
    fun aHora(segundos: Int?): LocalTime? = segundos?.let { LocalTime.ofSecondOfDay(it.toLong()) }

    // List<Int> <-> "1001,1002".
    @TypeConverter
    fun desdeLista(lista: List<Int>): String = lista.joinToString(",")

    @TypeConverter
    fun aLista(texto: String): List<Int> =
        if (texto.isBlank()) emptyList() else texto.split(",").map { it.trim().toInt() }

    // Map<String, Int> <-> "masa=-1;mozzarella=-2". Supuesto: los nombres de los ingredientes
    // no tienen "=" ni ";" (son del catálogo, no los escribe el usuario).
    @TypeConverter
    fun desdeMapa(mapa: Map<String, Int>): String =
        mapa.entries.joinToString(";") { (ingrediente, cantidad) -> "$ingrediente=$cantidad" }

    @TypeConverter
    fun aMapa(texto: String): Map<String, Int> =
        if (texto.isBlank()) emptyMap()
        else texto.split(";").associate { par ->
            val (ingrediente, cantidad) = par.split("=")
            ingrediente to cantidad.toInt()
        }
}
