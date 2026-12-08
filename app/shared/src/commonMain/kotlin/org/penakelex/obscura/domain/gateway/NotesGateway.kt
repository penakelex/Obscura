package org.penakelex.obscura.domain.gateway

import org.penakelex.obscura.domain.model.note.SyncableNote
import org.penakelex.obscura.domain.model.sync.NotesSyncResult
import kotlin.time.Instant

interface NotesGateway {
    suspend fun sync(
        localChanges: List<SyncableNote>,
        lastSyncTimestamp: Instant,
    ): NotesSyncResult

    suspend fun listNotes(
        limit: Int? = null,
        offset: Int? = null,
        includeDeleted: Boolean = false,
    ): List<SyncableNote>

    suspend fun getNoteById(noteId: String): SyncableNote

    suspend fun getDelta(since: Instant): List<SyncableNote>
}
