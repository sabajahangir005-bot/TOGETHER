package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.crypto.CryptoEngine
import com.example.crypto.TotpManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TogetherCoreTests {

    @Test
    fun `app branding and firebase config strings are populated`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TOGETHER", ctx.getString(R.string.app_name))
        assertTrue(ctx.getString(R.string.firestore_database_id).isNotBlank())
        val webClientResId = ctx.resources.getIdentifier("default_web_client_id", "string", ctx.packageName)
        if (webClientResId != 0) {
            assertTrue(ctx.getString(webClientResId).isNotBlank())
        }
    }

    @Test
    fun `totp base32 generation verification and backup codes work`() {
        val secret = TotpManager.generateSecretBase32()
        assertTrue(secret.length >= 16)
        val nowMs = 1_700_000_000_000L
        val code = TotpManager.generateCode(secret, nowMs)
        assertEquals(6, code.length)
        assertTrue(TotpManager.verifyCode(secret, code, nowMs))
        assertTrue(TotpManager.verifyCode(secret, code, nowMs + 25_000L))
        assertFalse(TotpManager.verifyCode(secret, "000000", nowMs + 300_000L))

        val uri = TotpManager.buildOtpAuthUri("alice", secret)
        assertTrue(uri.startsWith("otpauth://totp/TOGETHER:alice?"))
        assertTrue(uri.contains("secret=$secret"))

        val backups = TotpManager.generateBackupCodes()
        assertEquals(8, backups.size)
        assertEquals(8, backups.distinct().size)
    }

    @Test
    fun `e2ee encryption decrypts for authorized recipients and blocks unauthorized`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val aliceBundle = CryptoEngine.ensureLocalIdentityKeys(ctx, "alice_test_uid")
        val bobBundle = CryptoEngine.ensureLocalIdentityKeys(ctx, "bob_test_uid")

        val secretText = "Zero-trust message with emoji 🔒✨"
        val envelope = CryptoEngine.encryptForRecipients(
            plaintext = secretText.toByteArray(Charsets.UTF_8),
            recipientPublicKeysByUid = mapOf(
                "alice_test_uid" to aliceBundle.identityPublicBase64,
                "bob_test_uid" to bobBundle.identityPublicBase64
            ),
            ratchetCounter = 1L
        )

        val alicePlain = CryptoEngine.decryptForUser(
            context = ctx,
            userId = "alice_test_uid",
            ciphertextBase64 = envelope.ciphertextBase64,
            ivBase64 = envelope.ivBase64,
            ephemeralPublicKeyBase64 = envelope.ephemeralPublicKeyBase64,
            wrappedKeyByUid = envelope.wrappedKeyByUid,
            ratchetCounter = envelope.ratchetCounter
        )
        assertNotNull(alicePlain)
        assertEquals(secretText, String(alicePlain!!, Charsets.UTF_8))

        val evePlain = CryptoEngine.decryptForUser(
            context = ctx,
            userId = "eve_unauthorized",
            ciphertextBase64 = envelope.ciphertextBase64,
            ivBase64 = envelope.ivBase64,
            ephemeralPublicKeyBase64 = envelope.ephemeralPublicKeyBase64,
            wrappedKeyByUid = envelope.wrappedKeyByUid,
            ratchetCounter = envelope.ratchetCounter
        )
        assertNull(evePlain)
    }

    @Test
    fun `safety number is symmetric and backup encryption rejects wrong passphrase`() {
        val s1 = CryptoEngine.computeSafetyNumber("uidA", "pubA", "uidB", "pubB")
        val s2 = CryptoEngine.computeSafetyNumber("uidB", "pubB", "uidA", "pubA")
        assertEquals(s1, s2)
        assertTrue(s1.filter(Char::isDigit).length == 60)

        val payload = "{\"conversations\":[]}"
        val encrypted = CryptoEngine.encryptBackupWithPassphrase(payload, "strong-pass-123")
        val decrypted = CryptoEngine.decryptBackupWithPassphrase(encrypted, "strong-pass-123")
        assertEquals(payload, decrypted)

        val wrong = runCatching {
            CryptoEngine.decryptBackupWithPassphrase(encrypted, "wrong-pass")
        }
        assertTrue(wrong.isFailure)
    }

    @Test
    fun `global country codes include pakistan plus92 and full world coverage`() {
        val list = com.example.ui.screens.GLOBAL_COUNTRIES
        assertTrue("Expected >200 countries/territories", list.size >= 200)
        val pakistan = list.firstOrNull { it.iso == "PK" }
        assertNotNull(pakistan)
        assertEquals("Pakistan", pakistan!!.name)
        assertEquals("+92", pakistan.dialCode)
        assertTrue(list.all { it.dialCode.startsWith("+") && it.iso.length == 2 && it.name.isNotBlank() })
    }

    @Test
    fun `auth repository resolves web client id when google services configured and rejects blank token`() = kotlinx.coroutines.test.runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val resId = ctx.resources.getIdentifier("default_web_client_id", "string", ctx.packageName)
        if (resId != 0) {
            val clientId = ctx.getString(resId)
            assertTrue(clientId.endsWith(".apps.googleusercontent.com"))
        }
        val blankRes = com.example.data.remote.AuthRepository.signInWithGoogleIdToken("   ")
        assertTrue(blankRes.isFailure)
    }
}
