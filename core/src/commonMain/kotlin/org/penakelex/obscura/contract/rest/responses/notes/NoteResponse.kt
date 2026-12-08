package org.penakelex.obscura.contract.rest.responses.notes

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class NoteResponse(
    val id: String,
    val encryptedData: String,
    val cipherType: Int,
    val updatedAt: Instant,
    val isDeleted: Boolean,
)
