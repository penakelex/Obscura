package org.penakelex.obscura.contract.rest.responses.auth

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class SessionInfo(
    val id: String,
    val deviceInfo: String?,
    val createdAt: Instant,
    val expiresAt: Instant,
    val isCurrent: Boolean,
)
