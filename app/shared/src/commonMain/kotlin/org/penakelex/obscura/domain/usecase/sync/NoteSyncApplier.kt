package org.penakelex.obscura.domain.usecase.sync

import co.touchlab.kermit.Logger
import org.penakelex.obscura.domain.model.note.SyncableNote
import org.penakelex.obscura.domain.repository.NoteRepository

class NoteSyncApplier(
    private val noteRepository: NoteRepository,
) {
    private val logger = Logger.withTag(LOG_TAG)

    suspend fun applyServerChanges(serverNotes: List<SyncableNote>) {
        val localStates =
            noteRepository
                .getSyncStates(serverNotes.map { it.id })
                .associateBy { it.id }

        for (serverNote in serverNotes) {
            val localState = localStates[serverNote.id]

            when {
                localState == null -> noteRepository.applyServerChanges(listOf(serverNote))

                serverNote.updatedAt > localState.updatedAt ->
                    noteRepository.resolveConflict(
                        id = serverNote.id,
                        serverEncryptedData = serverNote.encryptedData,
                        serverCipherType = serverNote.cipherType,
                        serverUpdatedAt = serverNote.updatedAt,
                        serverIsDeleted = serverNote.isDeleted,
                    )

                else -> logger.d { "Ignoring older server note ${serverNote.id}" }
            }
        }
    }

    suspend fun markLocalAsSynced(changes: List<SyncableNote>) {
        noteRepository.markAllSynced(changes.map { it.id })

        val deletedIds = changes.filter { it.isDeleted }.map { it.id }

        if (deletedIds.isNotEmpty()) {
            noteRepository.purgeSyncedTombstones(deletedIds)
        }
    }

    private companion object {
        const val LOG_TAG = "NoteSyncApplier"
    }
}
