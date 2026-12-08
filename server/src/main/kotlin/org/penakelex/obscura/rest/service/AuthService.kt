package org.penakelex.obscura.rest.service

import org.penakelex.obscura.contract.ErrorCodes
import org.penakelex.obscura.contract.rest.common.auth.KeysetData
import org.penakelex.obscura.contract.rest.requests.auth.AuthRequest
import org.penakelex.obscura.contract.rest.responses.auth.ChallengeResponse
import org.penakelex.obscura.contract.rest.responses.auth.SessionResponse
import org.penakelex.obscura.contract.rest.responses.common.FieldError
import org.penakelex.obscura.db.repository.SessionRepository
import org.penakelex.obscura.db.repository.UserKeysetRepository
import org.penakelex.obscura.db.repository.UserRepository
import org.penakelex.obscura.exception.auth.AuthException
import org.penakelex.obscura.exception.resource.NotFoundException
import org.penakelex.obscura.exception.validation.ValidationException
import org.penakelex.obscura.security.PasswordHasher
import kotlin.io.encoding.Base64
import kotlin.time.Clock

class AuthService(
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
    private val userKeysetRepository: UserKeysetRepository,
    private val passwordHasher: PasswordHasher,
    private val inputValidator: AuthInputValidator,
) {
    suspend fun getChallenge(email: String): ChallengeResponse {
        inputValidator.validateEmail(email)
        val normalizedEmail = email.trim().lowercase()

        val user =
            userRepository.findByEmail(normalizedEmail)
                ?: throw NotFoundException.UserNotFound(normalizedEmail)

        val keyset =
            userKeysetRepository.findByUserId(user.id)
                ?: throw NotFoundException.KeysetNotFound(normalizedEmail)

        return ChallengeResponse(Base64.encode(keyset.salt))
    }

    suspend fun register(request: AuthRequest): SessionResponse {
        inputValidator.validateAuthInput(request.email, request.authHash, request.deviceInfo)

        val normalizedEmail = request.email.trim().lowercase()
        val keyset = requireKeyset(request)

        val hash = passwordHasher.hash(request.authHash)
        val userId =
            userRepository.create(normalizedEmail, hash)
                ?: throw AuthException.EmailAlreadyRegistered(normalizedEmail)

        userKeysetRepository.upsertKeyset(
            userId = userId,
            salt = Base64.decode(keyset.salt),
            encryptedKeyset = Base64.decode(keyset.encryptedKeyset),
            updatedAt = Clock.System.now(),
        )

        val sessionResult = sessionRepository.create(userId, request.deviceInfo)

        return sessionResponse(sessionResult, userId.toString(), keyset)
    }

    suspend fun login(request: AuthRequest): SessionResponse {
        inputValidator.validateAuthInput(request.email, request.authHash, request.deviceInfo)

        val normalizedEmail = request.email.trim().lowercase()

        val user =
            userRepository.findByEmail(normalizedEmail) ?: throw AuthException.InvalidCredentials()

        if (!passwordHasher.verify(request.authHash, user.passwordHash)) {
            throw AuthException.InvalidCredentials()
        }

        val storedKeyset =
            userKeysetRepository.findByUserId(user.id)
                ?: throw NotFoundException.KeysetNotFound(normalizedEmail)

        val sessionResult = sessionRepository.create(user.id, request.deviceInfo)

        return sessionResponse(
            sessionResult = sessionResult,
            userId = user.id.toString(),
            keyset =
                KeysetData(
                    salt = Base64.encode(storedKeyset.salt),
                    encryptedKeyset = Base64.encode(storedKeyset.encryptedKeyset),
                ),
        )
    }

    private fun requireKeyset(request: AuthRequest): KeysetData =
        request.keyset
            ?: throw ValidationException.MultipleFields(
                listOf(
                    FieldError(
                        "keyset",
                        ErrorCodes.Validation.MULTIPLE_FIELDS_INVALID,
                        "Keyset data is required for registration",
                    ),
                ),
            )

    private fun sessionResponse(
        sessionResult: SessionRepository.SessionCreationResult,
        userId: String,
        keyset: KeysetData,
    ): SessionResponse =
        SessionResponse(
            token = sessionResult.rawToken,
            expiresAt = sessionResult.expiresAt,
            userId = userId,
            keyset = keyset,
        )
}
