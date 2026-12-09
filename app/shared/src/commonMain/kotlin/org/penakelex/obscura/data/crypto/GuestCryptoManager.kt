package org.penakelex.obscura.data.crypto

import co.touchlab.kermit.Logger
import org.penakelex.obscura.data.storage.GuestKeyStorage
import java.security.SecureRandom

class GuestCryptoManager(
    private val cryptoProvider: CryptoProvider,
    private val guestKeyStorage: GuestKeyStorage,
) {
    private val logger = Logger.withTag("GuestCryptoManager")

    suspend fun initializeDeviceKey() {
        if (cryptoProvider.isDeviceKeyInitialized) {
            logger.d { "Device key already initialized, skipping" }
            return
        }

        ensureDeviceKey()
    }

    suspend fun initializeGuestMode() {
        val deviceKey = ensureDeviceKey()

        if (cryptoProvider.isInitialized) {
            logger.d { "CryptoProvider already initialized, skipping guest init" }
            return
        }

        cryptoProvider.initialize(
            masterKey = deviceKey.masterKey,
            encryptedKeysetJson = deviceKey.encryptedKeyset,
        )
        logger.i { "Guest mode initialized from device key" }
    }

    suspend fun clearGuestMode() {
        guestKeyStorage.clearGuestData()
        logger.i { "Guest mode data cleared (files removed, provider untouched)" }
    }

    private suspend fun ensureDeviceKey(): DeviceKey {
        val masterKey =
            guestKeyStorage.loadGuestMasterKey() ?: run {
                val newKey = generateGuestMasterKey()
                guestKeyStorage.saveGuestMasterKey(newKey)
                newKey
            }

        val existingKeyset = guestKeyStorage.loadGuestKeyset()

        val encryptedKeyset =
            cryptoProvider.initializeDeviceKey(
                masterKey = masterKey,
                encryptedKeysetJson = existingKeyset,
            )

        if (existingKeyset == null) {
            guestKeyStorage.saveGuestKeyset(encryptedKeyset)
            logger.i { "Device key generated and persisted" }
        } else {
            logger.i { "Device key restored from storage" }
        }

        return DeviceKey(masterKey = masterKey, encryptedKeyset = encryptedKeyset)
    }

    private fun generateGuestMasterKey(): ByteArray =
        ByteArray(GUEST_KEY_LENGTH).also {
            SecureRandom().nextBytes(it)
        }

    private data class DeviceKey(
        val masterKey: ByteArray,
        val encryptedKeyset: String,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is DeviceKey) return false
            return masterKey.contentEquals(other.masterKey) &&
                encryptedKeyset == other.encryptedKeyset
        }

        override fun hashCode(): Int {
            var result = masterKey.contentHashCode()
            result = 31 * result + encryptedKeyset.hashCode()
            return result
        }
    }

    private companion object {
        const val GUEST_KEY_LENGTH = 32
    }
}
