package org.penakelex.obscura.data.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import co.touchlab.kermit.Logger
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object KeystoreWrapper {
    private val logger = Logger.withTag("KeystoreWrapper")
    private val magic = StorageConfig.KEY_FILE_MAGIC
    private const val KEY_ALIAS = "obscura_key_wrap_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_SIZE_BITS = 256
    private const val GCM_TAG_LENGTH = 128

    fun isWrapped(data: ByteArray): Boolean =
        data.size > magic.size && data.copyOfRange(0, magic.size).contentEquals(magic)

    fun wrap(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(StorageConfig.Android.KEY_WRAP_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plaintext)
        return magic + cipher.iv + ciphertext
    }

    fun unwrap(data: ByteArray): ByteArray {
        if (!isWrapped(data)) {
            throw IllegalStateException("Keystore-wrapped data expected")
        }
        val iv = data.copyOfRange(magic.size, magic.size + 12)
        val ciphertext = data.copyOfRange(magic.size + 12, data.size)
        val cipher = Cipher.getInstance(StorageConfig.Android.KEY_WRAP_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(GCM_TAG_LENGTH, iv),
        )
        return cipher.doFinal(ciphertext)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore =
            KeyStore.getInstance(ANDROID_KEYSTORE).apply {
                load(null)
            }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.let { return it.secretKey }

        logger.i { "Generating new Keystore wrap key" }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec
                .Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .build(),
        )
        return generator.generateKey()
    }
}
