package org.penakelex.obscura.contract.rest.responses.common

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class ErrorResponse(
    val error: String,
    val code: String? = null,
    val traceId: String? = null,
    val timestamp: Instant? = null,
    val details: List<FieldError>? = null,
    val retryAfterSeconds: Long? = null,
)
