package org.penakelex.obscura.data.repository

import co.touchlab.kermit.Logger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.penakelex.obscura.data.crypto.CryptoException
import org.penakelex.obscura.data.crypto.CryptoProvider
import org.penakelex.obscura.data.local.dao.NoteDao
import org.penakelex.obscura.data.local.entity.NoteEntity
import org.penakelex.obscura.data.mapper.NoteMapper.toEntities
import org.penakelex.obscura.data.mapper.NoteMapper.toSyncableNotes
import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.model.common.CipherType
import org.penakelex.obscura.domain.model.common.SyncStatus
import org.penakelex.obscura.domain.model.note.Note
import org.penakelex.obscura.domain.model.note.NoteSyncState
import org.penakelex.obscura.domain.model.note.NotesResult
import org.penakelex.obscura.domain.model.note.SyncableNote
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.repository.NoteRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

class NoteRepositoryImpl(
    private val noteDao: NoteDao,
    private val cryptoProvider: CryptoProvider,
    private val authRepository: AuthRepository,
) : NoteRepository {
    private val logger = Logger.withTag(LOG_TAG)

    override fun observeNotes(): Flow<NotesResult> =
        combine(
            noteDao.observeActiveNotes(),
            cryptoProvider.initializationState,
        ) { entities, cryptoReady ->
            if (!cryptoReady) {
                return@combine NotesResult(notes = emptyList(), corruptedNoteIds = emptyList())
            }

            val notes = mutableListOf<Note>()
            val corruptedIds = mutableListOf<String>()

            for (entity in entities) {
                try {
                    notes.add(entity.toNote())
                } catch (e: ObscuraDomainException.DecryptionException) {
                    corruptedIds.add(entity.id)
                    logger.w(e) { "Skipping corrupted note: ${entity.id}" }
                }
            }

            if (corruptedIds.isNotEmpty()) {
                logger.w { "Found ${corruptedIds.size} corrupted note(s)" }
            }

            NotesResult(notes = notes, corruptedNoteIds = corruptedIds)
        }

    override suspend fun getById(id: String): Note =
        noteDao.getById(id)?.toNote() ?: throw ObscuraDomainException.NoteNotFoundException(id)

    override suspend fun create(
        content: String,
        cipherType: CipherType,
        localOnly: Boolean,
    ): String {
        ensureInitialized()

        val id = Uuid.random().toString()
        val isLoggedIn = authRepository.isLoggedIn()
        val isLocalOnly = localOnly || !isLoggedIn
        val encryptedData =
            if (isLocalOnly) {
                cryptoProvider.encryptWithDeviceKey(content.encodeToByteArray(), cipherType)
            } else {
                cryptoProvider.encrypt(content.encodeToByteArray(), cipherType)
            }

        noteDao.upsert(
            NoteEntity(
                id = id,
                encryptedData = encryptedData,
                cipherType = cipherType,
                updatedAt = Clock.System.now(),
                syncStatus =
                    if (isLocalOnly) {
                        SyncStatus.SYNCED
                    } else {
                        SyncStatus.PENDING
                    },
                version = 1,
                isDeleted = false,
                isLocalOnly = isLocalOnly,
                isLocalConfirmed = isLocalOnly && isLoggedIn,
            ),
        )
        logger.d { "Created note: $id (cipher=$cipherType, localOnly=$isLocalOnly)" }
        return id
    }

    override suspend fun update(
        id: String,
        content: String,
        cipherType: CipherType,
    ) {
        ensureInitialized()

        val existing = noteDao.getById(id) ?: throw ObscuraDomainException.NoteNotFoundException(id)
        val encryptedData =
            if (existing.isLocalOnly) {
                cryptoProvider.encryptWithDeviceKey(content.encodeToByteArray(), cipherType)
            } else {
                cryptoProvider.encrypt(content.encodeToByteArray(), cipherType)
            }

        val updated =
            existing.copy(
                encryptedData = encryptedData,
                cipherType = cipherType,
                updatedAt = Clock.System.now(),
                syncStatus = SyncStatus.PENDING,
                version = existing.version + 1,
            )

        noteDao.upsert(updated)
        logger.d { "Updated note: $id" }
    }

    override suspend fun delete(id: String) {
        noteDao.softDelete(id = id, timestamp = Clock.System.now())
        logger.d { "Soft-deleted note: $id" }
    }

    override suspend fun getPendingChanges(): List<SyncableNote> =
        noteDao
            .getPendingChanges()
            .filter { !it.isLocalOnly }
            .toSyncableNotes()

    override suspend fun getPendingCount(): Int = noteDao.getPendingCount()

    override suspend fun markSynced(id: String) = noteDao.markSynced(id)

    override suspend fun markAllSynced(ids: List<String>) {
        if (ids.isNotEmpty()) {
            noteDao.markAllSynced(ids)
        }
    }

    override suspend fun applyServerChanges(notes: List<SyncableNote>) {
        noteDao.upsertAll(notes.toEntities())
        logger.i { "Applied ${notes.size} server changes" }
    }

    override suspend fun getSyncStates(ids: List<String>): List<NoteSyncState> =
        noteDao.getSyncStates(ids)

    override suspend fun restore(id: String) {
        val existing =
            noteDao.getById(id) ?: throw ObscuraDomainException.NoteNotFoundException(id)

        if (!existing.isDeleted) {
            logger.d { "Note $id is not deleted, skipping restore" }
            return
        }

        noteDao.restore(id = id, timestamp = Clock.System.now())
        logger.d { "Restored note: $id" }
    }

    override suspend fun resolveConflict(
        id: String,
        serverEncryptedData: ByteArray,
        serverCipherType: CipherType,
        serverUpdatedAt: Instant,
        serverIsDeleted: Boolean,
    ) {
        noteDao.resolveConflict(
            id = id,
            encryptedData = serverEncryptedData,
            cipherType = serverCipherType,
            updatedAt = serverUpdatedAt,
            isDeleted = serverIsDeleted,
        )
        logger.i {
            "Conflict resolved for note: $id (accepted server version, deleted=$serverIsDeleted)"
        }
    }

    override suspend fun purgeSyncedTombstones(ids: List<String>): Int {
        if (ids.isEmpty()) {
            return 0
        }

        val count = noteDao.purgeSyncedTombstones(ids)

        if (count > 0) {
            logger.i { "Purged $count synced tombstone(s) from local database" }
        }

        return count
    }

    override suspend fun convertToLocal(id: String): String {
        ensureInitialized()

        val existing = noteDao.getById(id) ?: throw ObscuraDomainException.NoteNotFoundException(id)

        if (existing.isLocalOnly) {
            return id
        }

        val plaintext =
            try {
                decryptEntity(existing)
            } catch (e: CryptoException) {
                throw ObscuraDomainException.DecryptionException(noteId = id, cause = e)
            }
        val newId = Uuid.random().toString()
        val now = Clock.System.now()

        noteDao.upsert(
            NoteEntity(
                id = newId,
                encryptedData = cryptoProvider.encryptWithDeviceKey(plaintext, existing.cipherType),
                cipherType = existing.cipherType,
                updatedAt = now,
                syncStatus = SyncStatus.SYNCED,
                version = 1,
                isDeleted = false,
                isLocalOnly = true,
                isLocalConfirmed = true,
            ),
        )
        noteDao.softDelete(id = id, timestamp = now)
        logger.i { "Note $id converted to local copy $newId (server copy scheduled for deletion)" }
        return newId
    }

    override suspend fun convertToSynced(id: String) {
        ensureInitialized()

        val existing = noteDao.getById(id) ?: throw ObscuraDomainException.NoteNotFoundException(id)

        if (!existing.isLocalOnly) {
            return
        }

        val plaintext =
            try {
                cryptoProvider.decryptWithDeviceKey(existing.encryptedData, existing.cipherType)
            } catch (e: CryptoException) {
                throw ObscuraDomainException.DecryptionException(noteId = id, cause = e)
            }

        noteDao.upsert(
            existing.copy(
                encryptedData = cryptoProvider.encrypt(plaintext, existing.cipherType),
                updatedAt = Clock.System.now(),
                syncStatus = SyncStatus.PENDING,
                version = existing.version + 1,
                isLocalOnly = false,
                isLocalConfirmed = false,
            ),
        )
        logger.i { "Note $id converted to synced (will upload on next sync)" }
    }

    override suspend fun getUnconfirmedLocalCount(): Int = noteDao.getUnconfirmedLocalCount()

    override suspend fun confirmLocalNotes() {
        noteDao.confirmAllLocalNotes()
        logger.i { "Unconfirmed local notes marked as confirmed" }
    }

    override suspend fun clearAllNonLocal() {
        noteDao.deleteAllNonLocal()
        logger.i { "Non-local notes cleared, local notes kept" }
    }

    override suspend fun clearAll() {
        noteDao.deleteAll()
        logger.i { "All notes cleared from local database" }
    }

    private fun ensureInitialized() {
        if (!cryptoProvider.isInitialized) {
            throw CryptoException.NotInitialized()
        }
    }

    private fun NoteEntity.toNote(): Note {
        val decryptedContent =
            try {
                decryptEntity(this).decodeToString()
            } catch (e: CryptoException) {
                throw ObscuraDomainException.DecryptionException(noteId = id, cause = e)
            }

        return Note(
            id = id,
            content = decryptedContent,
            cipherType = cipherType,
            updatedAt = updatedAt,
            syncStatus = syncStatus,
            isDeleted = isDeleted,
            isLocalOnly = isLocalOnly,
        )
    }

    private fun decryptEntity(entity: NoteEntity): ByteArray =
        if (entity.isLocalOnly) {
            cryptoProvider.decryptWithDeviceKey(entity.encryptedData, entity.cipherType)
        } else {
            cryptoProvider.decrypt(entity.encryptedData, entity.cipherType)
        }

    private companion object {
        const val LOG_TAG = "NoteRepository"
    }
}
