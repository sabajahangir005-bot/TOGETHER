package com.example.crypto

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * RFC 6238 TOTP (Google Authenticator compatible) two-step verification & QR code generator.
 */
object TotpManager {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val TIME_STEP_SECONDS = 30L
    private const val CODE_DIGITS = 6
    private val random = SecureRandom()

    fun generateSecretBase32(byteLength: Int = 20): String {
        val bytes = ByteArray(byteLength)
        random.nextBytes(bytes)
        return encodeBase32(bytes)
    }

    fun buildOtpAuthUri(accountLabel: String, secretBase32: String, issuer: String = "TOGETHER"): String {
        val safeLabel = accountLabel.trim().ifEmpty { "user" }
        return "otpauth://totp/$issuer:$safeLabel?secret=$secretBase32&issuer=$issuer&algorithm=SHA1&digits=$CODE_DIGITS&period=$TIME_STEP_SECONDS"
    }

    fun generateCode(secretBase32: String, timeMillis: Long = System.currentTimeMillis()): String {
        val keyBytes = decodeBase32(secretBase32)
        val counter = (timeMillis / 1000L) / TIME_STEP_SECONDS
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 10.0.pow(CODE_DIGITS).toInt()
        return otp.toString().padStart(CODE_DIGITS, '0')
    }

    fun verifyCode(secretBase32: String, userCode: String, timeMillis: Long = System.currentTimeMillis()): Boolean {
        val normalized = userCode.trim()
        if (normalized.length != CODE_DIGITS || !normalized.all { it.isDigit() }) return false
        for (window in -1L..1L) {
            val checkTime = timeMillis + (window * TIME_STEP_SECONDS * 1000L)
            if (generateCode(secretBase32, checkTime) == normalized) {
                return true
            }
        }
        return false
    }

    fun generateBackupCodes(count: Int = 8): List<String> {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (0 until count).map {
            val part1 = (0 until 4).map { chars[random.nextInt(chars.length)] }.joinToString("")
            val part2 = (0 until 4).map { chars[random.nextInt(chars.length)] }.joinToString("")
            "$part1-$part2"
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBase32(data: ByteArray): String {
        val output = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                bitsLeft -= 5
                output.append(BASE32_ALPHABET[index])
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            output.append(BASE32_ALPHABET[index])
        }
        return output.toString()
    }

    fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase().replace("=", "").replace(" ", "")
        val bytes = mutableListOf<Byte>()
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val valIndex = BASE32_ALPHABET.indexOf(ch)
            if (valIndex < 0) continue
            buffer = (buffer shl 5) or valIndex
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bytes.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return bytes.toByteArray()
    }
}
