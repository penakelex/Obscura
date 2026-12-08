package org.penakelex.obscura.domain.model.note

import org.penakelex.obscura.domain.model.common.SyncStatus
import kotlin.time.Instant

data class NoteSyncState(
    val id: String,
    val syncStatus: SyncStatus,
    val updatedAt: Instant,
    val isDeleted: Boolean,
)
