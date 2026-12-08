package com.health.lifeplus.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PinManager @Inject constructor() {
    fun signPin(pin: String): String {
        val mac = Mac.getInstance(HMAC_ALG)
        mac.init(secretKey())
        val digest = mac.doFinal(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, storedSignature: String): Boolean {
        return runCatching {
            val expected = Base64.decode(storedSignature, Base64.NO_WRAP)
            val mac = Mac.getInstance(HMAC_ALG)
            mac.init(secretKey())
            mac.doFinal(pin.toByteArray(Charsets.UTF_8)).contentEquals(expected)
        }.getOrDefault(false)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val generator = javax.crypto.KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                ANDROID_KEYSTORE,
            )
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN,
                )
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .build(),
            )
            generator.generateKey()
        }
        @Suppress("UNCHECKED_CAST")
        return keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "lifeplus_pin_hmac"
        const val HMAC_ALG = "HmacSHA256"
    }
}