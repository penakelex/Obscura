package org.penakelex.obscura.domain.usecase.auth.account

import co.touchlab.kermit.Logger
import org.penakelex.obscura.contract.rest.common.auth.KeysetData
import org.penakelex.obscura.data.crypto.CryptoException
import org.penakelex.obscura.data.crypto.CryptoProvider
import org.penakelex.obscura.data.crypto.KeyDeriver
import org.penakelex.obscura.data.crypto.toDerivedKeys
import org.penakelex.obscura.data.storage.AccountKeyStorage
import org.penakelex.obscura.domain.exception.ValidationException
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.validation.InputValidator
import org.penakelex.obscura.domain.validation.ValidationError
import org.penakelex.obscura.domain.validation.ValidationFields
import kotlin.io.encoding.Base64

class ChangePasswordUseCase(
    private val authRepository: AuthRepository,
    private val cryptoProvider: CryptoProvider,
    private val keyDeriver: KeyDeriver,
    private val accountKeyStorage: AccountKeyStorage,
) {
    private val logger = Logger.withTag(LOG_TAG)

    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String,
    ) {
        validateInput(currentPassword, newPassword)

        val currentKeyset =
            authRepository.getCurrentKeyset() ?: throw IllegalStateException("No keyset available")

        val salt = Base64.decode(currentKeyset.salt)
        val currentKeys = keyDeriver.deriveKey(currentPassword, salt).toDerivedKeys()
        val newKeys = keyDeriver.deriveKey(newPassword, salt).toDerivedKeys()

        val newEncryptedKeyset =
            try {
                cryptoProvider.reEncryptKeyset(
                    currentEncryptedKeyset = currentKeyset.encryptedKeyset,
                    currentMasterKey = currentKeys.masterKey,
                    newMasterKey = newKeys.masterKey,
                )
            } catch (_: CryptoException) {
                throw ValidationException(ValidationError.CurrentPasswordInvalid())
            }

        authRepository.changePassword(
            currentAuthHash = Base64.encode(currentKeys.authKey),
            newAuthHash = Base64.encode(newKeys.authKey),
            newKeyset =
                KeysetData(
                    salt = currentKeyset.salt,
                    encryptedKeyset = newEncryptedKeyset,
                ),
        )

        accountKeyStorage.saveMasterKey(newKeys.masterKey)
        logger.i { "Password changed successfully" }
    }

    private fun validateInput(
        currentPassword: String,
        newPassword: String,
    ) {
        val errors =
            buildList {
                if (currentPassword.isBlank()) {
                    add(ValidationError.CurrentPasswordBlank())
                }

                InputValidator
                    .validatePassword(newPassword, field = ValidationFields.NEW_PASSWORD)
                    ?.let(::add)

                if (currentPassword.isNotBlank() &&
                    newPassword.isNotBlank() &&
                    currentPassword == newPassword
                ) {
                    add(ValidationError.PasswordsMatch())
                }
            }

        if (errors.isNotEmpty()) {
            throw ValidationException(errors)
        }
    }

    private companion object {
        const val LOG_TAG = "ChangePasswordUseCase"
    }
}
