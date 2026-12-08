package org.penakelex.obscura.rest.service

import org.penakelex.obscura.contract.rest.responses.auth.SessionInfo
import org.penakelex.obscura.contract.rest.responses.auth.SessionsListResponse
import org.penakelex.obscura.contract.rest.responses.common.SuccessResponse
import org.penakelex.obscura.db.repository.SessionRepository
import org.penakelex.obscura.exception.resource.NotFoundException
import org.penakelex.obscura.exception.validation.ValidationException
import kotlin.time.Clock
import kotlin.uuid.Uuid

class SessionService(
    private val sessionRepository: SessionRepository,
) {
    suspend fun listSessions(
        userId: Uuid,
        currentSessionId: Uuid,
    ): SessionsListResponse {
        val now = Clock.System.now()
        val sessions =
            sessionRepository
                .findAllActiveByUserId(userId)
                .filter { it.expiresAt > now }
                .map { session ->
                    SessionInfo(
                        id = session.id.toString(),
                        deviceInfo = session.deviceInfo,
                        createdAt = session.createdAt,
                        expiresAt = session.expiresAt,
                        isCurrent = session.id == currentSessionId,
                    )
                }.sortedByDescending { it.createdAt }
        return SessionsListResponse(
            sessions = sessions,
            totalCount = sessions.size,
        )
    }

    suspend fun revokeSessionById(
        userId: Uuid,
        sessionId: Uuid,
        currentSessionId: Uuid,
    ): SuccessResponse {
        if (sessionId == currentSessionId) {
            throw ValidationException.CannotRevokeCurrentSession()
        }

        val session =
            sessionRepository
                .findActiveByIdAndUser(sessionId, userId)
                ?: throw NotFoundException.SessionNotFound(sessionId.toString())
        sessionRepository.revoke(session.id)
        return SuccessResponse("Session revoked")
    }

    suspend fun logout(sessionId: Uuid): SuccessResponse {
        sessionRepository.revoke(sessionId)
        return SuccessResponse("Session revoked")
    }

    suspend fun logoutAllSessions(userId: Uuid): Int = sessionRepository.revokeAllByUserId(userId)
}
