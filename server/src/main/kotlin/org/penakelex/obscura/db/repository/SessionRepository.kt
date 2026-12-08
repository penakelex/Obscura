package org.penakelex.obscura.db.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import org.penakelex.obscura.config.ServerConfig
import org.penakelex.obscura.db.model.Session
import org.penakelex.obscura.db.tables.Sessions
import org.penakelex.obscura.exception.auth.AuthException
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.Uuid

class SessionRepository(
    private val sessionConfig: ServerConfig.Security.Session,
) {
    data class SessionCreationResult(
        val rawToken: String,
        val expiresAt: Instant,
    )

    suspend fun create(
        userId: Uuid,
        deviceInfo: String?,
    ): SessionCreationResult =
        withContext(Dispatchers.IO) {
            val rawToken = generateSecureToken(sessionConfig.tokenLengthBytes)
            val tokenHash = hashToken(rawToken)
            val now = Clock.System.now()
            val expiresAt = now + sessionConfig.expirationDays.days

            suspendTransaction {
                if (!deviceInfo.isNullOrBlank()) {
                    revokeDeviceSessions(userId, deviceInfo)
                }

                Sessions.insert {
                    it[this.userId] = userId
                    it[this.tokenHash] = tokenHash
                    it[this.deviceInfo] = deviceInfo
                    it[createdAt] = now
                    it[this.expiresAt] = expiresAt
                    it[lastSeenAt] = now
                    it[isActive] = true
                }
            }

            SessionCreationResult(rawToken, expiresAt)
        }

    private fun revokeDeviceSessions(
        userId: Uuid,
        deviceInfo: String,
    ) {
        Sessions.update({
            (Sessions.userId eq userId) and
                (Sessions.deviceInfo eq deviceInfo) and
                (Sessions.isActive eq true)
        }) {
            it[isActive] = false
        }
    }

    suspend fun findActiveByRawToken(rawToken: String): Session =
        withContext(Dispatchers.IO) {
            val tokenHash = hashToken(rawToken)
            val now = Clock.System.now()

            val session =
                suspendTransaction {
                    Sessions
                        .selectAll()
                        .where {
                            (Sessions.tokenHash eq tokenHash) and (Sessions.isActive eq true)
                        }.singleOrNull()
                        ?.toSession()
                }

            if (session == null) {
                throw AuthException.SessionNotFound()
            }

            if (session.expiresAt < now) {
                throw AuthException.SessionExpired()
            }

            val lastActivity = session.lastSeenAt ?: session.createdAt

            if (lastActivity + sessionConfig.inactivityDays.days < now) {
                revoke(session.id)
                throw AuthException.SessionExpired()
            }

            if (lastActivity + sessionConfig.touchIntervalMinutes.minutes < now) {
                touch(session.id, now)
            }

            session
        }

    suspend fun findAllActiveByUserId(userId: Uuid): List<Session> =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Sessions
                    .selectAll()
                    .where { (Sessions.userId eq userId) and (Sessions.isActive eq true) }
                    .map { it.toSession() }
            }
        }

    suspend fun findActiveByIdAndUser(
        sessionId: Uuid,
        userId: Uuid,
    ): Session? =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Sessions
                    .selectAll()
                    .where {
                        (Sessions.id eq sessionId) and
                            (Sessions.userId eq userId) and
                            (Sessions.isActive eq true)
                    }.singleOrNull()
                    ?.toSession()
            }
        }

    suspend fun revoke(sessionId: Uuid) =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Sessions.update({ Sessions.id eq sessionId }) {
                    it[isActive] = false
                }
            }
        }

    suspend fun revokeAllByUserId(userId: Uuid): Int =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Sessions.update({
                    (Sessions.userId eq userId) and (Sessions.isActive eq true)
                }) {
                    it[isActive] = false
                }
            }
        }

    suspend fun deleteAllByUserId(userId: Uuid): Int =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Sessions.deleteWhere { Sessions.userId eq userId }
            }
        }

    suspend fun deleteExpiredAndInactive(): Int =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                val now = Clock.System.now()
                val inactivityCutoff = now - sessionConfig.inactivityDays.days
                Sessions.deleteWhere {
                    (Sessions.expiresAt less now) or
                        (Sessions.isActive eq false) or
                        (Sessions.lastSeenAt less inactivityCutoff)
                }
            }
        }

    private suspend fun touch(
        sessionId: Uuid,
        now: Instant,
    ) = withContext(Dispatchers.IO) {
        suspendTransaction {
            Sessions.update({ Sessions.id eq sessionId }) {
                it[lastSeenAt] = now
            }
        }
    }

    private fun ResultRow.toSession(): Session =
        Session(
            id = this[Sessions.id],
            userId = this[Sessions.userId],
            deviceInfo = this[Sessions.deviceInfo],
            createdAt = this[Sessions.createdAt],
            expiresAt = this[Sessions.expiresAt],
            lastSeenAt = this[Sessions.lastSeenAt],
            isActive = this[Sessions.isActive],
        )

    private fun generateSecureToken(lengthBytes: Int): String {
        val bytes = ByteArray(lengthBytes)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun hashToken(rawToken: String): String =
        MessageDigest
            .getInstance(sessionConfig.hashAlgorithm)
            .digest(rawToken.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
