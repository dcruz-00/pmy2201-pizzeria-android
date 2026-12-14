package cl.duoc.pizzeriaapp.utilidades

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Funciones puras de validación y formato: no leen de la consola ni muestran nada.
// Así se pueden usar desde la interfaz de Android y desde las pruebas unitarias.

private val LOCALE_CL: Locale = Locale.forLanguageTag("es-CL")

// ===================== Expresiones regulares =====================
// Se usan con matches() o matchEntire(): TODA la entrada debe cumplir el patrón.
// Con find(), una parte válida dentro de un texto más largo podía aceptarse.

// Correo: nombre@dominio.extension (puede haber subdominios: a@mail.empresa.cl).
private val REGEX_CORREO = Regex("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")

// Teléfono chileno: 9 dígitos que empiezan entre 2 y 9, con +56 o 56 opcional.
// El grupo 1 captura los 9 dígitos sin el código de país.
private val REGEX_TELEFONO_CL = Regex("(?:\\+?56)?([2-9]\\d{8})")

// Separa los 9 dígitos en tres bloques de 3 para darles formato.
private val REGEX_BLOQUES_TELEFONO = Regex("(\\d{3})(\\d{3})(\\d{3})")

// Separadores que el usuario suele escribir: espacios, guiones, paréntesis y puntos.
private val REGEX_SEPARADORES = Regex("[\\s\\-().]")

// Nombre: letras (incluye tildes y ñ), espacios, apóstrofo, punto o guion; de 2 a 50 caracteres.
private val REGEX_NOMBRE = Regex("[\\p{L} .'-]{2,50}")

// Fecha dd-mm-aaaa (también se acepta dd/mm/aaaa).
private val REGEX_FECHA = Regex("(\\d{2})[-/](\\d{2})[-/](\\d{4})")

private val REGEX_ESPACIOS = Regex("\\s+")

// Hora "H:MM" o "HH:MM" (EFT).
private val REGEX_HORA = Regex("(\\d{1,2}):(\\d{2})")

private val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

// Un pedido puede ser para hoy o programarse hasta 30 días después.
const val DIAS_MAX_PROGRAMACION = 30L

// ===================== Formato =====================

fun formatearCLP(monto: Int): String = "$" + String.format(LOCALE_CL, "%,d", monto)

fun formatearFecha(fecha: LocalDate): String = fecha.format(FORMATO_FECHA)

// "09:05" (EFT: hora programada de entrega). Formato de 24 horas, como se usa en Chile.
fun formatearHora(hora: LocalTime): String = "%02d:%02d".format(hora.hour, hora.minute)

// Momento de un evento (milisegundos desde 1970) -> "15-12-2026 14:32" en la zona del teléfono.
// zona es parámetro para que las pruebas no dependan de la zona horaria del computador.
fun formatearMomento(millis: Long, zona: ZoneId = ZoneId.systemDefault()): String {
    val fechaHora = Instant.ofEpochMilli(millis).atZone(zona)
    return "${formatearFecha(fechaHora.toLocalDate())} ${formatearHora(fechaHora.toLocalTime())}"
}

// "20:30" -> LocalTime; null si no tiene el formato HH:MM o no es una hora válida.
fun leerHora(texto: String): LocalTime? {
    val partes = REGEX_HORA.matchEntire(texto.trim())?.destructured ?: return null
    val (horas, minutos) = partes
    val h = horas.toInt()
    val m = minutos.toInt()
    return if (h in 0..23 && m in 0..59) LocalTime.of(h, m) else null
}

// "  Ana   Pérez " -> "Ana Pérez"
fun normalizarNombre(nombre: String): String = nombre.trim().replace(REGEX_ESPACIOS, " ")

// ===================== Validaciones =====================

fun esNombreValido(nombre: String): Boolean = REGEX_NOMBRE.matches(normalizarNombre(nombre))

fun esCorreoValido(correo: String): Boolean = REGEX_CORREO.matches(correo)

// Devuelve el teléfono con formato +56 (XXX) XXX-XXX, o null si no es un número chileno válido.
// Ej.: "9 1234 5678", "+56912345678" y "56-9-1234-5678" -> "+56 (912) 345-678".
// "912345678abc" -> null (con find() se habría aceptado la parte numérica).
fun formatearTelefono(entrada: String): String? {
    val limpio = entrada.replace(REGEX_SEPARADORES, "")
    val numero = REGEX_TELEFONO_CL.matchEntire(limpio)?.groupValues?.get(1) ?: return null
    val (bloque1, bloque2, bloque3) = REGEX_BLOQUES_TELEFONO.matchEntire(numero)!!.destructured
    return "+56 ($bloque1) $bloque2-$bloque3"
}

// Convierte "dd-mm-aaaa" en LocalDate. Devuelve null si el formato no calza
// o si la fecha no existe (por ejemplo, 31-02-2026).
fun convertirFecha(texto: String): LocalDate? {
    val (dia, mes, anio) = REGEX_FECHA.matchEntire(texto.trim())?.destructured ?: return null
    return try {
        LocalDate.of(anio.toInt(), mes.toInt(), dia.toInt())
    } catch (e: DateTimeException) {
        null
    }
}

// Fechas permitidas para un pedido: desde hoy hasta 30 días después.
fun rangoFechasPedido(hoy: LocalDate = LocalDate.now()): ClosedRange<LocalDate> =
    hoy..hoy.plusDays(DIAS_MAX_PROGRAMACION)

// Largo permitido para una dirección (sin espacios al inicio o al final).
val RANGO_LARGO_DIRECCION = 3..100

// Revisa los datos de un formulario de cliente y devuelve un mensaje por cada campo
// inválido (lista vacía = todo correcto). Se revisan todos los campos de una vez
// para que el usuario corrija todo en un solo intento.
fun erroresCliente(nombre: String, telefono: String, correo: String, direccion: String): List<String> =
    buildList {
        if (!esNombreValido(nombre)) add("Nombre: solo letras y espacios, entre 2 y 50 caracteres.")
        if (formatearTelefono(telefono) == null) add("Teléfono: número chileno de 9 dígitos (ej.: 9 1234 5678).")
        if (!esCorreoValido(correo.trim())) add("Correo: formato nombre@dominio.cl.")
        if (direccion.trim().length !in RANGO_LARGO_DIRECCION) {
            add("Dirección: entre ${RANGO_LARGO_DIRECCION.first} y ${RANGO_LARGO_DIRECCION.last} caracteres.")
        }
    }
// ===================== Formulario de pedido (semana 8) =====================
// Cada función devuelve el mensaje de error del campo, o null si es válido. El ViewModel las
// llama cada vez que cambia el texto (validación en tiempo real), así el error aparece y
// desaparece mientras el usuario escribe, sin esperar a que confirme.

// Preferencias de compra de un cliente (EFT): texto libre opcional.
const val LARGO_MAXIMO_PREFERENCIAS = 150

fun errorPreferencias(texto: String): String? =
    if (texto.trim().length > LARGO_MAXIMO_PREFERENCIAS) "Preferencias: máximo $LARGO_MAXIMO_PREFERENCIAS caracteres." else null

fun errorCantidad(texto: String, maximo: Int): String? {
    val cantidad = texto.trim().toIntOrNull()
    return when {
        texto.isBlank() -> "Ingresa la cantidad."
        cantidad == null -> "Solo números enteros."
        cantidad !in 1..maximo -> "Entre 1 y $maximo unidades."
        else -> null
    }
}

// Las notas son opcionales; solo se limita el largo.
fun errorNotas(texto: String, maximo: Int): String? {
    val largo = texto.trim().length
    return if (largo > maximo) "Máximo $maximo caracteres (tienes $largo)." else null
}

// ===================== Inicio de sesión y contraseñas (EFT) =====================

// Largo permitido de una contraseña. 64 como máximo evita entradas enormes que harían más
// lento el hash, y alcanza para frases largas.
val RANGO_LARGO_CONTRASENA = 8..64

private val REGEX_LETRA = Regex("\\p{L}")
private val REGEX_DIGITO = Regex("\\d")

// Código de recuperación: exactamente 6 dígitos.
private val REGEX_CODIGO = Regex("\\d{6}")

fun errorCorreo(texto: String): String? = when {
    texto.isBlank() -> "Ingresa tu correo."
    !esCorreoValido(texto.trim()) -> "Correo: formato nombre@dominio.cl."
    else -> null
}

// Al iniciar sesión solo se pide que no esté vacía: las reglas de una contraseña nueva no se
// revelan ni se aplican a contraseñas que ya existen.
fun errorContrasenaIngresada(texto: String): String? =
    if (texto.isEmpty()) "Ingresa tu contraseña." else null

// Reglas de una contraseña nueva: largo, al menos una letra y un número, sin espacios al
// inicio ni al final (suelen ser un error al copiar y pegar).
fun errorContrasenaNueva(texto: String): String? = when {
    texto.length !in RANGO_LARGO_CONTRASENA ->
        "Entre ${RANGO_LARGO_CONTRASENA.first} y ${RANGO_LARGO_CONTRASENA.last} caracteres."
    !REGEX_LETRA.containsMatchIn(texto) || !REGEX_DIGITO.containsMatchIn(texto) ->
        "Debe tener al menos una letra y un número."
    texto != texto.trim() -> "Sin espacios al inicio ni al final."
    else -> null
}

fun errorConfirmacion(contrasena: String, confirmacion: String): String? = when {
    confirmacion.isEmpty() -> "Repite la contraseña."
    confirmacion != contrasena -> "Las contraseñas no coinciden."
    else -> null
}

fun errorCodigo(texto: String): String? =
    if (REGEX_CODIGO.matches(texto.trim())) null else "El código tiene 6 dígitos."
