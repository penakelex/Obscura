package org.penakelex.obscura.contract.rest.requests.sync

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class NoteChange(
    val id: String,
    val encryptedData: String,
    val cipherType: Int,
    val updatedAt: Instant,
    val isDeleted: Boolean,
)
