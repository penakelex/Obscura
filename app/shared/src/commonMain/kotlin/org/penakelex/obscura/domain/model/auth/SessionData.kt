package org.penakelex.obscura.domain.model.auth

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class SessionData(
    val token: String,
    val userId: String,
    val expiresAt: Instant,
    val encryptedKeyset: String? = null,
    val salt: String? = null,
) {
    fun isExpired(currentTime: Instant): Boolean = currentTime >= expiresAt
}
