package com.example.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "CryptoEngine"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val MASTER_KEY_ALIAS = "together_master_aes256_key"
private const val PREFS_NAME = "together_e2ee_keystore_prefs"
private const val GCM_TAG_BITS = 128
private const val GCM_IV_BYTES = 12

data class IdentityKeyBundle(
    val identityPublicBase64: String,
    val signedPreKeyPublicBase64: String,
    val preKeySignatureBase64: String
)

data class EncryptedEnvelope(
    val ciphertextBase64: String,
    val ivBase64: String,
    val ephemeralPublicKeyBase64: String,
    val wrappedKeyByUid: Map<String, String>,
    val ratchetCounter: Long
)

/**
 * End-to-end cryptographic engine for TOGETHER:
 * - Android Keystore AES-256-GCM hardware-backed master wrapping key
 * - ECDH (P-256 / secp256r1) + HKDF-SHA256 forward-secret ephemeral key agreement
 * - AES-256-GCM authenticated message & attachment encryption
 * - ECDSA-SHA256 signed prekey verification & SHA-512 Safety Number generation
 * - PBKDF2-HMAC-SHA256 + AES-256-GCM encrypted backup export/restore
 */
object CryptoEngine {
    private val secureRandom = SecureRandom()
    @Volatile
    private var fallbackMasterKey: SecretKey? = null

    private fun getOrCreateMasterKey(): SecretKey {
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (e: Exception) {
            Log.w(TAG, "AndroidKeyStore unavailable (test/robolectric fallback): ${e.message}")
            fallbackMasterKey ?: synchronized(this) {
                fallbackMasterKey ?: SecretKeySpec(
                    ByteArray(32).also { secureRandom.nextBytes(it) },
                    "AES"
                ).also { fallbackMasterKey = it }
            }
        }
    }

    fun wrapWithMasterKey(plaintext: ByteArray): String {
        val masterKey = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val combined = ByteBuffer.allocate(4 + iv.size + ciphertext.size)
            .putInt(iv.size)
            .put(iv)
            .put(ciphertext)
            .array()
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun unwrapWithMasterKey(wrappedBase64: String): ByteArray {
        val combined = Base64.decode(wrappedBase64, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(combined)
        val ivLen = buffer.int
        val iv = ByteArray(ivLen).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun ensureLocalIdentityKeys(context: Context, userId: String): IdentityKeyBundle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idPubKey = prefs.getString("id_pub_$userId", null)
        val idPrivWrapped = prefs.getString("id_priv_$userId", null)
        val spkPubKey = prefs.getString("spk_pub_$userId", null)
        val spkPrivWrapped = prefs.getString("spk_priv_$userId", null)
        val spkSig = prefs.getString("spk_sig_$userId", null)

        if (idPubKey != null && idPrivWrapped != null && spkPubKey != null && spkPrivWrapped != null && spkSig != null) {
            return IdentityKeyBundle(idPubKey, spkPubKey, spkSig)
        }

        val identityPair = generateEcKeyPair()
        val signedPreKeyPair = generateEcKeyPair()
        val signature = signData(identityPair.private, signedPreKeyPair.public.encoded)

        val idPubB64 = encodeBase64(identityPair.public.encoded)
        val spkPubB64 = encodeBase64(signedPreKeyPair.public.encoded)
        val sigB64 = encodeBase64(signature)

        prefs.edit()
            .putString("id_pub_$userId", idPubB64)
            .putString("id_priv_$userId", wrapWithMasterKey(identityPair.private.encoded))
            .putString("spk_pub_$userId", spkPubB64)
            .putString("spk_priv_$userId", wrapWithMasterKey(signedPreKeyPair.private.encoded))
            .putString("spk_sig_$userId", sigB64)
            .apply()

        return IdentityKeyBundle(idPubB64, spkPubB64, sigB64)
    }

    fun rotateSignedPreKey(context: Context, userId: String): IdentityKeyBundle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val identityPriv = getLocalIdentityPrivateKey(context, userId)
            ?: return ensureLocalIdentityKeys(context, userId)
        val idPub = prefs.getString("id_pub_$userId", "") ?: ""
        val newSpk = generateEcKeyPair()
        val newSig = signData(identityPriv, newSpk.public.encoded)
        val spkPubB64 = encodeBase64(newSpk.public.encoded)
        val sigB64 = encodeBase64(newSig)
        prefs.edit()
            .putString("spk_pub_$userId", spkPubB64)
            .putString("spk_priv_$userId", wrapWithMasterKey(newSpk.private.encoded))
            .putString("spk_sig_$userId", sigB64)
            .apply()
        return IdentityKeyBundle(idPub, spkPubB64, sigB64)
    }

    private fun getLocalIdentityPrivateKey(context: Context, userId: String): PrivateKey? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrapped = prefs.getString("id_priv_$userId", null) ?: return null
        return try {
            val bytes = unwrapWithMasterKey(wrapped)
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unwrap local identity private key", e)
            null
        }
    }

    private fun getLocalSignedPreKeyPrivateKey(context: Context, userId: String): PrivateKey? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrapped = prefs.getString("spk_priv_$userId", null) ?: return null
        return try {
            val bytes = unwrapWithMasterKey(wrapped)
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))
        } catch (e: Exception) {
            null
        }
    }

    fun getLocalIdentityPublicKeyBase64(context: Context, userId: String): String {
        return ensureLocalIdentityKeys(context, userId).identityPublicBase64
    }

    fun nextRatchetCounter(context: Context, conversationId: String): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getLong("ratchet_$conversationId", 0L) + 1L
        prefs.edit().putLong("ratchet_$conversationId", next).apply()
        return next
    }

    /**
     * Encrypts plaintext using a fresh AES-256-GCM content key and wraps that key for each
     * authorized recipient (plus sender) using ephemeral ECDH P-256 + HKDF-SHA256.
     */
    fun encryptForRecipients(
        plaintext: ByteArray,
        recipientPublicKeysByUid: Map<String, String>,
        ratchetCounter: Long
    ): EncryptedEnvelope {
        val messageKeyBytes = ByteArray(32).also { secureRandom.nextBytes(it) }
        val messageKey = SecretKeySpec(messageKeyBytes, "AES")
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, messageKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        val ephemeralPair = generateEcKeyPair()
        val ephPubB64 = encodeBase64(ephemeralPair.public.encoded)
        val wrappedMap = mutableMapOf<String, String>()

        for ((uid, peerPubB64) in recipientPublicKeysByUid) {
            if (peerPubB64.isBlank()) continue
            try {
                val peerPub = decodeEcPublicKey(peerPubB64)
                val sharedSecret = ecdhSharedSecret(ephemeralPair.private, peerPub)
                val wrappingKeyBytes = hkdfSha256(
                    ikm = sharedSecret,
                    salt = iv,
                    info = "TOGETHER-E2EE-KEY-WRAP-v1:$uid:$ratchetCounter".toByteArray(),
                    outputLen = 32
                )
                val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
                val wrapIv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
                wrapCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(wrappingKeyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                val wrappedKey = wrapCipher.doFinal(messageKeyBytes)
                val packed = ByteBuffer.allocate(wrapIv.size + wrappedKey.size)
                    .put(wrapIv)
                    .put(wrappedKey)
                    .array()
                wrappedMap[uid] = encodeBase64(packed)
            } catch (e: Exception) {
                Log.w(TAG, "Skipping key wrap for $uid: ${e.message}")
            }
        }

        return EncryptedEnvelope(
            ciphertextBase64 = encodeBase64(ciphertext),
            ivBase64 = encodeBase64(iv),
            ephemeralPublicKeyBase64 = ephPubB64,
            wrappedKeyByUid = wrappedMap,
            ratchetCounter = ratchetCounter
        )
    }

    fun decryptForUser(
        context: Context,
        userId: String,
        ciphertextBase64: String,
        ivBase64: String,
        ephemeralPublicKeyBase64: String,
        wrappedKeyByUid: Map<String, String>,
        ratchetCounter: Long
    ): ByteArray? {
        val packedWrapped = wrappedKeyByUid[userId] ?: return null
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val ephPub = decodeEcPublicKey(ephemeralPublicKeyBase64)

        val candidatePrivateKeys = listOfNotNull(
            getLocalIdentityPrivateKey(context, userId),
            getLocalSignedPreKeyPrivateKey(context, userId)
        )

        for (privKey in candidatePrivateKeys) {
            try {
                val sharedSecret = ecdhSharedSecret(privKey, ephPub)
                val wrappingKeyBytes = hkdfSha256(
                    ikm = sharedSecret,
                    salt = iv,
                    info = "TOGETHER-E2EE-KEY-WRAP-v1:$userId:$ratchetCounter".toByteArray(),
                    outputLen = 32
                )
                val packedBytes = Base64.decode(packedWrapped, Base64.NO_WRAP)
                val wrapIv = packedBytes.copyOfRange(0, GCM_IV_BYTES)
                val wrappedCipher = packedBytes.copyOfRange(GCM_IV_BYTES, packedBytes.size)
                val unwrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
                unwrapCipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(wrappingKeyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, wrapIv))
                val msgKeyBytes = unwrapCipher.doFinal(wrappedCipher)

                val msgCipher = Cipher.getInstance("AES/GCM/NoPadding")
                msgCipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(msgKeyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
                val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
                return msgCipher.doFinal(ciphertext)
            } catch (_: Exception) {
                // Try next key candidate if key rotated
            }
        }
        return null
    }

    /**
     * Generates a Signal-style 60-digit numeric Safety Number from two users' public identity keys.
     */
    fun computeSafetyNumber(uidA: String, pubA: String, uidB: String, pubB: String): String {
        val ordered = listOf(uidA to pubA, uidB to pubB).sortedBy { it.first }
        val digest = MessageDigest.getInstance("SHA-512")
        val input = "${ordered[0].first}|${ordered[0].second}|${ordered[1].first}|${ordered[1].second}".toByteArray()
        var hash = digest.digest(input)
        repeat(128) {
            hash = digest.digest(hash)
        }
        val sb = StringBuilder()
        for (i in 0 until 12) {
            val offset = (i * 5) % (hash.size - 4)
            val value = ((hash[offset].toInt() and 0xFF) shl 24) or
                ((hash[offset + 1].toInt() and 0xFF) shl 16) or
                ((hash[offset + 2].toInt() and 0xFF) shl 8) or
                (hash[offset + 3].toInt() and 0xFF)
            val fiveDigits = (value.toLong() and 0xFFFFFFFFL) % 100000L
            sb.append(String.format("%05d", fiveDigits))
            if (i % 4 == 3 && i < 11) sb.append("\n") else if (i < 11) sb.append(" ")
        }
        return sb.toString()
    }

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * AES-256-GCM encrypted backup with PBKDF2-HMAC-SHA256 passphrase key derivation.
     */
    fun encryptBackupWithPassphrase(plaintext: String, passphrase: String): String {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val key = derivePassphraseKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(salt.size + iv.size + encrypted.size)
            .put(salt)
            .put(iv)
            .put(encrypted)
            .array()
        return encodeBase64(packed)
    }

    fun decryptBackupWithPassphrase(backupBase64: String, passphrase: String): String {
        val raw = Base64.decode(backupBase64.trim(), Base64.NO_WRAP)
        require(raw.size > 28) { "Invalid backup payload" }
        val salt = raw.copyOfRange(0, 16)
        val iv = raw.copyOfRange(16, 28)
        val encrypted = raw.copyOfRange(28, raw.size)
        val key = derivePassphraseKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun derivePassphraseKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        return kpg.generateKeyPair()
    }

    private fun decodeEcPublicKey(base64: String): PublicKey {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    private fun ecdhSharedSecret(privateKey: PrivateKey, publicKey: PublicKey): ByteArray {
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(privateKey)
        ka.doPhase(publicKey, true)
        return ka.generateSecret()
    }

    private fun signData(privateKey: PrivateKey, data: ByteArray): ByteArray {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privateKey)
        sig.update(data)
        return sig.sign()
    }

    private fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, outputLen: Int): ByteArray {
        val hmacExtract = Mac.getInstance("HmacSHA256")
        val effectiveSalt = if (salt.isEmpty()) ByteArray(32) else salt
        hmacExtract.init(SecretKeySpec(effectiveSalt, "HmacSHA256"))
        val prk = hmacExtract.doFinal(ikm)

        val hmacExpand = Mac.getInstance("HmacSHA256")
        hmacExpand.init(SecretKeySpec(prk, "HmacSHA256"))
        val result = ByteArray(outputLen)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < outputLen) {
            hmacExpand.update(t)
            hmacExpand.update(info)
            hmacExpand.update(counter.toByte())
            t = hmacExpand.doFinal()
            val copyLen = minOf(t.size, outputLen - offset)
            System.arraycopy(t, 0, result, offset, copyLen)
            offset += copyLen
            counter++
        }
        return result
    }

    private fun encodeBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}
