package org.penakelex.obscura.domain.model.sync

import org.penakelex.obscura.domain.model.note.SyncableNote
import kotlin.time.Instant

data class NotesSyncResult(
    val serverChanges: List<SyncableNote>,
    val newSyncTimestamp: Instant,
)
