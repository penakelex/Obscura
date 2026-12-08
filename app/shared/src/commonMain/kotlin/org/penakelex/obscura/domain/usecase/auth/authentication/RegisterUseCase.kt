package org.penakelex.obscura.domain.usecase.auth.authentication

import co.touchlab.kermit.Logger
import org.penakelex.obscura.contract.rest.common.auth.KeysetData
import org.penakelex.obscura.data.crypto.CryptoException
import org.penakelex.obscura.data.crypto.CryptoProvider
import org.penakelex.obscura.data.crypto.GuestCryptoManager
import org.penakelex.obscura.data.crypto.KeyDeriver
import org.penakelex.obscura.data.crypto.toDerivedKeys
import org.penakelex.obscura.data.storage.AccountKeyStorage
import org.penakelex.obscura.domain.exception.AuthException
import org.penakelex.obscura.domain.exception.ValidationException
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.validation.InputValidator
import kotlin.io.encoding.Base64

class RegisterUseCase(
    private val authRepository: AuthRepository,
    private val cryptoProvider: CryptoProvider,
    private val keyDeriver: KeyDeriver,
    private val migrateGuestNotesUseCase: MigrateGuestNotesUseCase,
    private val accountKeyStorage: AccountKeyStorage,
    private val guestCryptoManager: GuestCryptoManager,
) {
    private val logger = Logger.withTag(LOG_TAG)

    suspend operator fun invoke(
        email: String,
        password: String,
        deviceInfo: String? = null,
    ) {
        validateInput(email, password, deviceInfo)

        val normalizedEmail = email.trim().lowercase()

        val guestDecryption = migrateGuestNotesUseCase.decryptGuestNotes()

        if (guestDecryption.notes.isNotEmpty()) {
            logger.d { "Found ${guestDecryption.notes.size} guest note(s) to migrate" }
        }

        val salt = keyDeriver.generateSalt()
        val derived = keyDeriver.deriveKey(password, salt).toDerivedKeys()

        val encryptedKeysetJson =
            try {
                cryptoProvider.initialize(derived.masterKey, null)
            } catch (_: CryptoException) {
                throw AuthException.KeysetDecryptionFailed()
            }

        registerOrRestoreGuestMode(
            email = normalizedEmail,
            deviceInfo = deviceInfo,
            authKey = derived.authKey,
            keysetData =
                KeysetData(
                    salt = Base64.encode(salt),
                    encryptedKeyset = encryptedKeysetJson,
                ),
        )

        accountKeyStorage.saveMasterKey(derived.masterKey)
        migrateGuestNotes(guestDecryption)

        logger.i { "User registered: $normalizedEmail" }
    }

    private fun validateInput(
        email: String,
        password: String,
        deviceInfo: String?,
    ) {
        val errors =
            listOfNotNull(
                InputValidator.validateEmail(email),
                InputValidator.validatePassword(password),
                deviceInfo?.let { InputValidator.validateDeviceInfo(it) },
            )

        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
    }

    private suspend fun registerOrRestoreGuestMode(
        email: String,
        deviceInfo: String?,
        authKey: ByteArray,
        keysetData: KeysetData,
    ) {
        try {
            authRepository.register(
                email = email,
                authHash = Base64.encode(authKey),
                deviceInfo = deviceInfo?.takeIf { it.isNotBlank() },
                keyset = keysetData,
            )
        } catch (e: Exception) {
            cryptoProvider.reset()
            guestCryptoManager.initializeGuestMode()
            throw e
        }
    }

    private suspend fun migrateGuestNotes(
        guestDecryption: MigrateGuestNotesUseCase.GuestDecryptionResult,
    ) {
        if (guestDecryption.notes.isNotEmpty() || guestDecryption.failedCount > 0) {
            migrateGuestNotesUseCase.reEncryptAndSave(
                notes = guestDecryption.notes,
                decryptionFailedCount = guestDecryption.failedCount,
            )
        }
    }

    private companion object {
        const val LOG_TAG = "RegisterUseCase"
    }
}
