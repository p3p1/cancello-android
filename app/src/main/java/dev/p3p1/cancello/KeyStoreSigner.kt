package dev.p3p1.cancello

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Chiave ECDSA P-256 generata nell'Android Keystore.
 * La chiave privata non esce mai dal dispositivo: il firmware dell'ESP32
 * conosce solo la chiave pubblica di ciascun telefono.
 */
object KeyStoreSigner {
    private const val ALIAS = "cancello_phone_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    fun ensureKey() {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(ALIAS)) return

        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
        generator.initialize(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
        )
        generator.generateKeyPair()
    }

    /** Chiave pubblica in formato X.509 DER, da registrare nel firmware. */
    fun publicKeyDer(): ByteArray {
        ensureKey()
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return ks.getCertificate(ALIAS).publicKey.encoded
    }

    /** Firma il messaggio con SHA256withECDSA (firma in formato DER). */
    fun sign(message: ByteArray): ByteArray {
        ensureKey()
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val privateKey = ks.getKey(ALIAS, null) as PrivateKey
        return Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(message)
            sign()
        }
    }
}
