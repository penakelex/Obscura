package org.penakelex.obscura.domain.usecase.auth.session

import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.validation.ValidationFields

class RevokeSessionUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(sessionId: String) {
        if (sessionId.isBlank()) {
            throw ObscuraDomainException.BlankIdentifierException(ValidationFields.SESSION_ID)
        }

        authRepository.revokeSession(sessionId)
    }
}
