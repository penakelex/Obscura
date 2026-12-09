package org.penakelex.obscura.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.penakelex.obscura.data.local.entity.NoteEntity
import org.penakelex.obscura.domain.model.common.CipherType
import org.penakelex.obscura.domain.model.common.SyncStatus
import org.penakelex.obscura.domain.model.note.NoteSyncState
import kotlin.time.Instant

@Dao
interface NoteDao {
    @Query(
        """
        SELECT * FROM notes
        WHERE isDeleted = 0
        ORDER BY updatedAt DESC
        """,
    )
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: String): NoteEntity?

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE syncStatus != :syncedStatus
        ORDER BY updatedAt ASC
        """,
    )
    suspend fun getPendingChanges(syncedStatus: SyncStatus = SyncStatus.SYNCED): List<NoteEntity>

    @Query(
        """
    SELECT COUNT(*) FROM notes
    WHERE syncStatus != :syncedStatus AND isLocalOnly = 0
    """,
    )
    suspend fun getPendingCount(syncedStatus: SyncStatus = SyncStatus.SYNCED): Int

    @Query(
        """
        SELECT id, syncStatus, updatedAt, isDeleted FROM notes
        WHERE id IN (:ids)
        """,
    )
    suspend fun getSyncStates(ids: List<String>): List<NoteSyncState>

    @Query(
        "SELECT * FROM notes WHERE isLocalOnly = 1 AND isDeleted = 0",
    )
    suspend fun getLocalOnlyNotes(): List<NoteEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE isLocalOnly = 1 AND isLocalConfirmed = 0 AND isDeleted = 0
        """,
    )
    suspend fun getUnconfirmedLocalNotes(): List<NoteEntity>

    @Query(
        """
        SELECT COUNT(*) FROM notes
        WHERE isLocalOnly = 1 AND isLocalConfirmed = 0 AND isDeleted = 0
        """,
    )
    suspend fun getUnconfirmedLocalCount(): Int

    @Query(
        """
        UPDATE notes SET isLocalConfirmed = 1
        WHERE isLocalOnly = 1 AND isLocalConfirmed = 0
        """,
    )
    suspend fun confirmAllLocalNotes()

    @Query("DELETE FROM notes WHERE isLocalOnly = 0")
    suspend fun deleteAllNonLocal()

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Transaction
    @Upsert
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query(
        """
        UPDATE notes
        SET isDeleted = 1, syncStatus = :pendingStatus,
        updatedAt = :timestamp, version = version + 1
        WHERE id = :id
    """,
    )
    suspend fun softDelete(
        id: String,
        timestamp: Instant,
        pendingStatus: SyncStatus = SyncStatus.PENDING,
    )

    @Query(
        """
        UPDATE notes
        SET syncStatus = :syncedStatus
        WHERE id = :id
    """,
    )
    suspend fun markSynced(
        id: String,
        syncedStatus: SyncStatus = SyncStatus.SYNCED,
    )

    @Query(
        """
        UPDATE notes
        SET syncStatus = :syncedStatus
        WHERE id IN (:ids)
    """,
    )
    suspend fun markAllSynced(
        ids: List<String>,
        syncedStatus: SyncStatus = SyncStatus.SYNCED,
    )

    @Query(
        """
        UPDATE notes
        SET isDeleted = 0, syncStatus = :syncedStatus,
            updatedAt = :timestamp, version = version + 1
        WHERE id = :id
    """,
    )
    suspend fun restore(
        id: String,
        timestamp: Instant,
        syncedStatus: SyncStatus = SyncStatus.SYNCED,
    )

    @Transaction
    @Query(
        """
        UPDATE notes
        SET encryptedData = :encryptedData,
            cipherType = :cipherType,
            updatedAt = :updatedAt,
            isDeleted = :isDeleted,
            syncStatus = :syncedStatus,
            version = version + 1
        WHERE id = :id
        """,
    )
    suspend fun resolveConflict(
        id: String,
        encryptedData: ByteArray,
        cipherType: CipherType,
        updatedAt: Instant,
        isDeleted: Boolean,
        syncedStatus: SyncStatus = SyncStatus.SYNCED,
    )

    @Query(
        """
        DELETE FROM notes
        WHERE id IN (:ids) AND isDeleted = 1
            AND syncStatus = :syncedStatus
        """,
    )
    suspend fun purgeSyncedTombstones(
        ids: List<String>,
        syncedStatus: SyncStatus = SyncStatus.SYNCED,
    ): Int

    @Transaction
    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}
