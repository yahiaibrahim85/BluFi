package com.example.blufi.transport

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec

class BlufiIdentityCrypto(context: Context) {
    private val appContext = context.applicationContext
    private val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    val publicKeyBase64: String
        get() {
            ensureIdentityKey()
            val certificate = keyStore.getCertificate(KEY_ALIAS)
            return Base64.encodeToString(certificate.publicKey.encoded, Base64.NO_WRAP)
        }

    fun sign(payload: String): String? {
        return runCatching {
            ensureIdentityKey()
            val privateKey = keyStore.getKey(KEY_ALIAS, null)
            val signature = Signature.getInstance(SIGNATURE_ALGORITHM).apply {
                initSign(privateKey as java.security.PrivateKey)
                update(payload.toByteArray(Charsets.UTF_8))
            }
            Base64.encodeToString(signature.sign(), Base64.NO_WRAP)
        }.getOrElse { error ->
            Log.w(TAG, "Signing failed", error)
            null
        }
    }

    fun verify(payload: String, signatureBase64: String?, publicKeyBase64: String?): Boolean {
        if (signatureBase64.isNullOrBlank() || publicKeyBase64.isNullOrBlank()) return false
        return runCatching {
            val publicKey = decodePublicKey(publicKeyBase64)
            val signatureBytes = Base64.decode(signatureBase64, Base64.NO_WRAP)
            Signature.getInstance(SIGNATURE_ALGORITHM).apply {
                initVerify(publicKey)
                update(payload.toByteArray(Charsets.UTF_8))
            }.verify(signatureBytes)
        }.getOrElse { false }
    }

    fun sha256Base64(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun sha256Base64(bytes: ByteArray): String {
        return Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes), Base64.NO_WRAP)
    }

    private fun ensureIdentityKey() {
        if (keyStore.containsAlias(KEY_ALIAS)) return
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(false)
        }
        generator.initialize(builder.build())
        generator.generateKeyPair()
    }

    private fun decodePublicKey(publicKeyBase64: String): PublicKey {
        val bytes = Base64.decode(publicKeyBase64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    private companion object {
        private const val TAG = "BlufiIdentityCrypto"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "blufi_identity_v1"
        private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
    }
}
