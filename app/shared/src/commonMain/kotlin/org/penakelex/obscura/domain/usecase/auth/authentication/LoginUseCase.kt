package org.penakelex.obscura.domain.usecase.auth.authentication

import co.touchlab.kermit.Logger
import org.penakelex.obscura.data.crypto.CryptoException
import org.penakelex.obscura.data.crypto.CryptoProvider
import org.penakelex.obscura.data.crypto.KeyDeriver
import org.penakelex.obscura.data.crypto.toDerivedKeys
import org.penakelex.obscura.data.storage.AccountKeyStorage
import org.penakelex.obscura.domain.exception.AuthException
import org.penakelex.obscura.domain.exception.ValidationException
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.validation.InputValidator
import kotlin.io.encoding.Base64

class LoginUseCase(
    private val authRepository: AuthRepository,
    private val cryptoProvider: CryptoProvider,
    private val keyDeriver: KeyDeriver,
    private val migrateGuestNotesUseCase: MigrateGuestNotesUseCase,
    private val accountKeyStorage: AccountKeyStorage,
) {
    private val logger = Logger.withTag(LOG_TAG)

    suspend operator fun invoke(
        email: String,
        password: String,
        deviceInfo: String? = null,
    ) {
        validateInput(email, password)

        val normalizedEmail = email.trim().lowercase()

        val guestDecryption = migrateGuestNotesUseCase.decryptGuestNotes()

        if (guestDecryption.notes.isNotEmpty()) {
            logger.d { "Found ${guestDecryption.notes.size} guest note(s) to migrate" }
        }

        val salt = Base64.decode(authRepository.getChallenge(normalizedEmail))
        val derived = keyDeriver.deriveKey(password, salt).toDerivedKeys()

        val keyset =
            authRepository.login(
                email = normalizedEmail,
                authHash = Base64.encode(derived.authKey),
                deviceInfo = deviceInfo,
            )

        initializeCryptoOrLogout(derived.masterKey, keyset.encryptedKeyset)
        accountKeyStorage.saveMasterKey(derived.masterKey)
        migrateGuestNotes(guestDecryption)

        logger.i { "User logged in: $normalizedEmail" }
    }

    private fun validateInput(
        email: String,
        password: String,
    ) {
        val errors =
            listOfNotNull(
                InputValidator.validateEmail(email),
                InputValidator.validatePassword(password),
            )

        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
    }

    private suspend fun initializeCryptoOrLogout(
        masterKey: ByteArray,
        encryptedKeyset: String,
    ) {
        try {
            cryptoProvider.initialize(masterKey, encryptedKeyset)
        } catch (_: CryptoException) {
            authRepository.logout()
            throw AuthException.KeysetDecryptionFailed()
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
        const val LOG_TAG = "LoginUseCase"
    }
}
