package org.penakelex.obscura.contract.rest.responses.auth

import kotlinx.serialization.Serializable
import org.penakelex.obscura.contract.rest.common.auth.KeysetData
import kotlin.time.Instant

@Serializable
data class SessionResponse(
    val token: String,
    val expiresAt: Instant,
    val userId: String,
    val keyset: KeysetData? = null,
)
