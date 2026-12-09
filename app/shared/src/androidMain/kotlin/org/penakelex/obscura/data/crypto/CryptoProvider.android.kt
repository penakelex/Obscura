package org.penakelex.obscura.data.crypto

import android.content.Context
import co.touchlab.kermit.Logger
import com.google.crypto.tink.Aead
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkJsonProtoKeysetFormat
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.penakelex.obscura.domain.model.common.CipherType
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64

actual class CryptoProvider(
    private val context: Context,
) {
    private val logger = Logger.withTag(CRYPTO_LOG_TAG)
    private var aeads: Map<CipherType, Aead> = emptyMap()
    private var deviceAeads: Map<CipherType, Aead> = emptyMap()

    actual val isInitialized: Boolean
        get() = aeads.isNotEmpty()

    actual val isDeviceKeyInitialized: Boolean
        get() = deviceAeads.isNotEmpty()

    private val _initializationState = MutableStateFlow(false)
    actual val initializationState: StateFlow<Boolean> = _initializationState.asStateFlow()

    init {
        AeadConfig.register()
    }

    actual fun initialize(
        masterKey: ByteArray,
        encryptedKeysetJson: String?,
    ): String {
        if (encryptedKeysetJson == null) {
            val keysets = CipherType.entries.associateWith { generateKeysetJson(it) }
            aeads = keysets.mapValues { (_, json) -> parseAead(json) }
            _initializationState.value = true
            logger.i { "Generated new keysets for ${aeads.keys}" }
            return encryptKeysetJson(serializeKeysets(keysets), masterKey)
        }

        val payload = decryptKeysetJson(encryptedKeysetJson, masterKey)
        val keysets = parseKeysets(payload)
        aeads = keysets.mapValues { (_, json) -> parseAead(json) }
        _initializationState.value = true
        logger.i { "CryptoProvider initialized with ciphers ${aeads.keys}" }
        return encryptedKeysetJson
    }

    actual fun initializeDeviceKey(
        masterKey: ByteArray,
        encryptedKeysetJson: String?,
    ): String {
        if (encryptedKeysetJson == null) {
            val keysets = CipherType.entries.associateWith { generateKeysetJson(it) }
            deviceAeads = keysets.mapValues { (_, json) -> parseAead(json) }
            logger.i { "Generated new device keysets for ${deviceAeads.keys}" }
            return encryptKeysetJson(serializeKeysets(keysets), masterKey)
        }

        val payload = decryptKeysetJson(encryptedKeysetJson, masterKey)
        val keysets = parseKeysets(payload)
        deviceAeads = keysets.mapValues { (_, json) -> parseAead(json) }
        logger.i { "Device key initialized with ciphers ${deviceAeads.keys}" }
        return encryptedKeysetJson
    }

    actual fun encrypt(
        plaintext: ByteArray,
        cipherType: CipherType,
    ): ByteArray =
        try {
            aeadFor(cipherType).encrypt(plaintext, null)
        } catch (e: Exception) {
            logger.e(e) { "Encryption failed for cipher=$cipherType" }
            throw CryptoException.EncryptionFailed(e)
        }

    actual fun decrypt(
        ciphertext: ByteArray,
        cipherType: CipherType,
    ): ByteArray =
        try {
            aeadFor(cipherType).decrypt(ciphertext, null)
        } catch (e: CryptoException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Decryption failed for cipher=$cipherType" }
            throw CryptoException.DecryptionFailed(e)
        }

    actual fun encryptWithDeviceKey(
        plaintext: ByteArray,
        cipherType: CipherType,
    ): ByteArray =
        try {
            deviceAeadFor(cipherType).encrypt(plaintext, null)
        } catch (e: CryptoException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Device-key encryption failed for cipher=$cipherType" }
            throw CryptoException.EncryptionFailed(e)
        }

    actual fun decryptWithDeviceKey(
        ciphertext: ByteArray,
        cipherType: CipherType,
    ): ByteArray =
        try {
            deviceAeadFor(cipherType).decrypt(ciphertext, null)
        } catch (e: CryptoException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Device-key decryption failed for cipher=$cipherType" }
            throw CryptoException.DecryptionFailed(e)
        }

    actual fun reEncryptKeyset(
        currentEncryptedKeyset: String,
        currentMasterKey: ByteArray,
        newMasterKey: ByteArray,
    ): String {
        val payload =
            decryptKeysetJson(
                currentEncryptedKeyset,
                currentMasterKey,
            )
        val keysets = parseKeysets(payload).toMutableMap()

        for (type in CipherType.entries) {
            if (type !in keysets) {
                keysets[type] = generateKeysetJson(type)
            }
        }

        aeads = keysets.mapValues { (_, json) -> parseAead(json) }
        _initializationState.value = true
        return encryptKeysetJson(serializeKeysets(keysets), newMasterKey)
    }

    actual fun reset() {
        aeads = emptyMap()
        _initializationState.value = false
        logger.i { "CryptoProvider reset" }
    }

    private fun aeadFor(cipherType: CipherType): Aead =
        aeads[cipherType]
            ?: aeads[CipherType.DEFAULT]
            ?: throw CryptoException.NotInitialized()

    private fun deviceAeadFor(cipherType: CipherType): Aead =
        deviceAeads[cipherType]
            ?: deviceAeads[CipherType.DEFAULT]
            ?: throw CryptoException.NotInitialized()

    private fun generateKeysetJson(cipherType: CipherType): String {
        val template =
            when (cipherType) {
                CipherType.AES_GCM -> PredefinedAeadParameters.AES256_GCM
                CipherType.XCHACHA20_POLY1305 -> PredefinedAeadParameters.XCHACHA20_POLY1305
            }
        val handle = KeysetHandle.generateNew(template, RegistryConfiguration.get())
        return TinkJsonProtoKeysetFormat.serializeKeyset(
            handle,
            RegistryConfiguration.get(),
            InsecureSecretKeyAccess.get(),
        )
    }

    private fun parseAead(keysetJson: String): Aead {
        val handle =
            TinkJsonProtoKeysetFormat.parseKeyset(
                keysetJson,
                RegistryConfiguration.get(),
                InsecureSecretKeyAccess.get(),
            )
        return handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun parseKeysets(payload: String): Map<CipherType, String> {
        val parsed =
            try {
                Json.parseToJsonElement(payload).jsonObject
            } catch (e: Exception) {
                throw CryptoException.KeysetDecryptionFailed(e)
            }

        val keysets =
            parsed.entries
                .mapNotNull { (key, value) ->
                    val type = CipherType.entries.find { it.name == key }
                    type?.let { it to value.jsonPrimitive.content }
                }.toMap()

        return keysets.ifEmpty { mapOf(CipherType.AES_GCM to payload) }
    }

    private fun serializeKeysets(keysets: Map<CipherType, String>): String =
        Json.encodeToString(
            keysets.entries.associate { (type, json) -> type.name to json },
        )

    private fun encryptKeysetJson(
        json: String,
        masterKey: ByteArray,
    ): String {
        val iv =
            ByteArray(GCM_IV_LENGTH).also {
                SecureRandom().nextBytes(it)
            }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(masterKey, "AES"),
            GCMParameterSpec(GCM_TAG_LENGTH, iv),
        )
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        return Base64.encode(iv + encrypted)
    }

    private fun decryptKeysetJson(
        encrypted: String,
        masterKey: ByteArray,
    ): String {
        val data =
            try {
                Base64.decode(encrypted)
            } catch (e: Exception) {
                logger.e(e) { "Base64 decode failed" }
                throw CryptoException.KeysetEncodingFailed(e)
            }

        if (data.size < GCM_IV_LENGTH) {
            throw CryptoException.KeysetDecryptionFailed(
                IllegalStateException("Encrypted keyset too short: ${data.size} bytes"),
            )
        }

        val iv = data.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = data.copyOfRange(GCM_IV_LENGTH, data.size)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(masterKey, "AES"),
                GCMParameterSpec(GCM_TAG_LENGTH, iv),
            )
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            logger.e(e) { "Keyset AES-GCM decryption failed" }
            throw CryptoException.KeysetDecryptionFailed(e)
        }
    }

    private companion object {
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH = 128
    }
}
