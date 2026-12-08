package org.penakelex.obscura.db.model

import kotlin.time.Instant
import kotlin.uuid.Uuid

data class Session(
    val id: Uuid,
    val userId: Uuid,
    val deviceInfo: String?,
    val createdAt: Instant,
    val expiresAt: Instant,
    val lastSeenAt: Instant?,
    val isActive: Boolean,
)
