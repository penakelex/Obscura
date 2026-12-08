package org.penakelex.obscura.rest.service

import org.penakelex.obscura.contract.rest.requests.account.ChangeEmailRequest
import org.penakelex.obscura.contract.rest.requests.account.ChangePasswordRequest
import org.penakelex.obscura.contract.rest.requests.account.DeleteAccountRequest
import org.penakelex.obscura.contract.rest.responses.auth.ProfileResponse
import org.penakelex.obscura.contract.rest.responses.common.SuccessResponse
import org.penakelex.obscura.db.model.User
import org.penakelex.obscura.db.repository.NoteRepository
import org.penakelex.obscura.db.repository.SessionRepository
import org.penakelex.obscura.db.repository.UserKeysetRepository
import org.penakelex.obscura.db.repository.UserRepository
import org.penakelex.obscura.exception.account.AccountException
import org.penakelex.obscura.exception.resource.NotFoundException
import org.penakelex.obscura.security.PasswordHasher
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.uuid.Uuid

class AccountService(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val noteRepository: NoteRepository,
    private val userKeysetRepository: UserKeysetRepository,
    private val passwordHasher: PasswordHasher,
    private val inputValidator: AuthInputValidator,
) {
    suspend fun getProfile(userId: Uuid): ProfileResponse {
        val user =
            userRepository.findById(userId)
                ?: throw NotFoundException.UserNotFound(userId.toString())
        return ProfileResponse(
            userId = userId.toString(),
            email = user.email,
        )
    }

    suspend fun changePassword(
        userId: Uuid,
        request: ChangePasswordRequest,
    ): SuccessResponse {
        inputValidator.validateAuthHash(request.currentAuthHash)
        inputValidator.validateAuthHash(request.newAuthHash)

        requireValidCurrentPassword(userId, request.currentAuthHash)

        if (request.newAuthHash == request.currentAuthHash) {
            throw AccountException.PasswordSameAsCurrent()
        }

        val newHash = passwordHasher.hash(request.newAuthHash)
        userRepository.updatePassword(userId, newHash)

        userKeysetRepository.upsertKeyset(
            userId = userId,
            salt = Base64.decode(request.newKeyset.salt),
            encryptedKeyset = Base64.decode(request.newKeyset.encryptedKeyset),
            updatedAt = Clock.System.now(),
        )

        sessionRepository.revokeAllByUserId(userId)

        return SuccessResponse("Password changed successfully")
    }

    suspend fun deleteAccount(
        userId: Uuid,
        request: DeleteAccountRequest,
    ): SuccessResponse {
        requireValidCurrentPassword(userId, request.currentAuthHash)

        sessionRepository.deleteAllByUserId(userId)
        noteRepository.deleteAllByUserId(userId)
        userKeysetRepository.deleteByUserId(userId)
        userRepository.delete(userId)

        return SuccessResponse("Account and all associated data deleted")
    }

    suspend fun changeEmail(
        userId: Uuid,
        request: ChangeEmailRequest,
    ): SuccessResponse {
        inputValidator.validateEmail(request.newEmail)
        inputValidator.validateAuthHash(request.currentAuthHash)

        val normalizedNewEmail = request.newEmail.trim().lowercase()

        val user = requireValidCurrentPassword(userId, request.currentAuthHash)

        if (normalizedNewEmail == user.email.lowercase()) {
            return SuccessResponse("Email unchanged")
        }

        val existingUser = userRepository.findByEmail(normalizedNewEmail)

        if (existingUser != null) {
            throw AccountException.NewEmailAlreadyTaken(normalizedNewEmail)
        }

        userRepository.updateEmail(userId, normalizedNewEmail)

        return SuccessResponse("Email changed successfully")
    }

    private suspend fun requireValidCurrentPassword(
        userId: Uuid,
        currentAuthHash: String,
    ): User {
        val user =
            userRepository.findById(userId)
                ?: throw NotFoundException.UserNotFound(userId.toString())

        if (!passwordHasher.verify(currentAuthHash, user.passwordHash)) {
            throw AccountException.InvalidCurrentPassword()
        }

        return user
    }
}
