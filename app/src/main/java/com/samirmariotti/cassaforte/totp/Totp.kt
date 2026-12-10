package com.samirmariotti.cassaforte.totp

import android.net.Uri
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Implementazione TOTP (RFC 6238) e parsing dei link otpauth://. */
object Totp {

    data class Params(
        val issuer: String,
        val label: String,
        val secret: String,
        val algorithm: String,
        val digits: Int,
        val period: Int
    )

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun normalizeSecret(raw: String): String =
        raw.uppercase().filter { it in ALPHABET }

    fun isValidSecret(raw: String): Boolean = try {
        decodeBase32(raw).isNotEmpty()
    } catch (t: Throwable) {
        false
    }

    fun decodeBase32(raw: String): ByteArray {
        val clean = normalizeSecret(raw)
        val out = ByteArrayOutputStream((clean.length * 5) / 8)
        var buffer = 0
        var bits = 0
        for (c in clean) {
            val value = ALPHABET.indexOf(c)
            require(value >= 0) { "Carattere Base32 non valido" }
            buffer = ((buffer shl 5) or value) and 0xFFFF
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xFF)
                bits -= 8
            }
        }
        return out.toByteArray()
    }

    fun code(
        secretBase32: String,
        timeMillis: Long = System.currentTimeMillis(),
        period: Int = 30,
        digits: Int = 6,
        algorithm: String = "SHA1"
    ): String {
        require(period in 15..120) { "Periodo non valido" }
        require(digits in 6..10) { "Cifre non valide" }
        val secret = decodeBase32(secretBase32)
        val counter = timeMillis / 1000L / period

        val macAlgorithm = when (algorithm.uppercase()) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }
        val mac = Mac.getInstance(macAlgorithm)
        mac.init(SecretKeySpec(secret, macAlgorithm))
        val hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array())

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val modulus = pow10(digits)
        return (binary % modulus).toString().padStart(digits, '0')
    }

    fun remainingSeconds(period: Int, timeMillis: Long): Int {
        val p = period.coerceAtLeast(1)
        return p - ((timeMillis / 1000L) % p).toInt()
    }

    fun parseOtpauth(raw: String): Params? {
        return try {
            val uri = Uri.parse(raw.trim())
            if (!uri.scheme.equals("otpauth", true)) return null
            if (!uri.host.equals("totp", true)) return null

            val secret = uri.getQueryParameter("secret")?.trim() ?: return null
            if (!isValidSecret(secret)) return null

            val path = Uri.decode(uri.path.orEmpty().trimStart('/'))
            val pathIssuer = if (path.contains(':')) path.substringBefore(':').trim() else ""
            val pathLabel = if (path.contains(':')) path.substringAfter(':').trim() else path
            val issuer = uri.getQueryParameter("issuer")?.trim().orEmpty().ifEmpty { pathIssuer }

            val digits = (uri.getQueryParameter("digits")?.toIntOrNull() ?: 6).coerceIn(6, 10)
            val period = (uri.getQueryParameter("period")?.toIntOrNull() ?: 30).coerceIn(15, 120)
            val algorithm = when (uri.getQueryParameter("algorithm")?.uppercase()) {
                "SHA256" -> "SHA256"
                "SHA512" -> "SHA512"
                else -> "SHA1"
            }

            Params(
                issuer = issuer,
                label = pathLabel,
                secret = normalizeSecret(secret),
                algorithm = algorithm,
                digits = digits,
                period = period
            )
        } catch (t: Throwable) {
            null
        }
    }

    fun prettyCode(code: String): String {
        if (code.length < 6) return code
        val half = code.length / 2
        return code.substring(0, half) + " " + code.substring(half)
    }

    private fun pow10(digits: Int): Int {
        var result = 1
        repeat(digits) { result *= 10 }
        return result
    }
}
