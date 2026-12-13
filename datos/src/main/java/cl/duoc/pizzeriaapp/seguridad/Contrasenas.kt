package cl.duoc.pizzeriaapp.seguridad

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Contraseña guardada: nunca el texto, sino el hash, la sal y las iteraciones con que se calculó.
data class HashContrasena(val hash: String, val sal: String, val iteraciones: Int)

// Hash de contraseñas y códigos con PBKDF2-HMAC-SHA256 (EFT).
// - Sal aleatoria de 16 bytes por contraseña: dos usuarios con la misma contraseña tienen
//   hashes distintos, y una tabla precalculada (rainbow table) no sirve.
// - Iteraciones: hacen lento cada intento (unos milisegundos para el usuario, pero millones de
//   intentos para un atacante). 120 000 es un equilibrio para un teléfono; OWASP recomienda
//   600 000 en servidores. Se guardan con cada hash, así se pueden subir sin invalidar las
//   contraseñas existentes.
// - PBKDF2 viene en Android y en Java (javax.crypto): no se agrega ninguna librería.
//   Argon2 o bcrypt son mejores contra hardware especializado, pero requieren dependencias.
object Contrasenas {

    const val ITERACIONES = 120_000
    private const val BYTES_SAL = 16
    private const val BITS_HASH = 256
    private const val ALGORITMO = "PBKDF2WithHmacSHA256"

    private val aleatorio = SecureRandom() // generador criptográfico, no java.util.Random

    fun calcular(texto: String, iteraciones: Int = ITERACIONES): HashContrasena {
        val sal = ByteArray(BYTES_SAL).also { aleatorio.nextBytes(it) }
        return HashContrasena(codificar(derivar(texto, sal, iteraciones)), codificar(sal), iteraciones)
    }

    // MessageDigest.isEqual compara en tiempo constante: no termina antes en el primer byte
    // distinto, así el tiempo de respuesta no revela cuántos bytes coinciden.
    fun verificar(texto: String, guardado: HashContrasena): Boolean {
        val calculado = derivar(texto, decodificar(guardado.sal), guardado.iteraciones)
        return MessageDigest.isEqual(calculado, decodificar(guardado.hash))
    }

    // Código de recuperación de 6 dígitos (000000 a 999999), con el generador criptográfico.
    fun nuevoCodigo(): String = aleatorio.nextInt(1_000_000).toString().padStart(6, '0')

    private fun derivar(texto: String, sal: ByteArray, iteraciones: Int): ByteArray {
        val especificacion = PBEKeySpec(texto.toCharArray(), sal, iteraciones, BITS_HASH)
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(especificacion).encoded
        } finally {
            especificacion.clearPassword() // borra la copia de la contraseña en memoria
        }
    }

    // Bytes <-> texto hexadecimal para guardarlos en la base de datos. No se usa Base64 porque
    // java.util.Base64 existe en Android solo desde la API 26 (minSdk es 24) y android.util.Base64
    // no funciona en las pruebas de la JVM.
    private fun codificar(bytes: ByteArray): String =
        bytes.joinToString("") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private fun decodificar(texto: String): ByteArray =
        ByteArray(texto.length / 2) { i -> texto.substring(2 * i, 2 * i + 2).toInt(16).toByte() }
}
