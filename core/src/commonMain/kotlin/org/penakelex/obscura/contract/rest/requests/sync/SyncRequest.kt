package org.penakelex.obscura.contract.rest.requests.sync

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class SyncRequest(
    val changes: List<NoteChange> = emptyList(),
    val lastSyncTimestamp: Instant,
)
