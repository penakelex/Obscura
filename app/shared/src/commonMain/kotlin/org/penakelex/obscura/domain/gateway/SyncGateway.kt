package org.penakelex.obscura.domain.gateway

import org.penakelex.obscura.domain.model.note.SyncableNote
import org.penakelex.obscura.domain.model.sync.SyncResult
import kotlin.time.Instant

interface SyncGateway {
    suspend fun sync(
        localChanges: List<SyncableNote>,
        lastSyncTimestamp: Instant,
    ): SyncResult

    suspend fun resetConnection()
}
