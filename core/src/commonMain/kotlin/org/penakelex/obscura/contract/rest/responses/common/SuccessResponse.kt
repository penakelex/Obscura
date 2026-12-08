package org.penakelex.obscura.contract.rest.responses.common

import kotlinx.serialization.Serializable

@Serializable
data class SuccessResponse(
    val message: String,
)
