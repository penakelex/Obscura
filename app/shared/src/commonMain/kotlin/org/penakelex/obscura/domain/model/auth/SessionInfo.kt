package org.penakelex.obscura.domain.model.auth

import kotlin.time.Instant

data class SessionInfo(
    val id: String,
    val deviceInfo: String?,
    val createdAt: Instant,
    val expiresAt: Instant,
    val isCurrent: Boolean,
)
