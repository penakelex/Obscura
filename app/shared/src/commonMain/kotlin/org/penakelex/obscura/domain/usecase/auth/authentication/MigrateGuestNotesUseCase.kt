package org.penakelex.obscura.domain.usecase.auth.authentication

import co.touchlab.kermit.Logger
import org.penakelex.obscura.data.crypto.CryptoProvider
import org.penakelex.obscura.data.local.dao.NoteDao
import org.penakelex.obscura.data.local.entity.NoteEntity
import org.penakelex.obscura.domain.model.common.CipherType
import org.penakelex.obscura.domain.model.common.SyncStatus
import kotlin.time.Clock
import kotlin.time.Instant

class MigrateGuestNotesUseCase(
    private val noteDao: NoteDao,
    private val cryptoProvider: CryptoProvider,
) {
    private val logger = Logger.withTag("MigrateGuestNotes")

    data class MigrationResult(
        val migratedCount: Int,
        val failedCount: Int,
    )

    data class GuestDecryptionResult(
        val notes: List<DecryptedGuestNote>,
        val failedCount: Int,
    )

    suspend fun pendingCount(): Int = noteDao.getUnconfirmedLocalCount()

    suspend fun confirmAsLocal() {
        noteDao.confirmAllLocalNotes()
        logger.i { "Guest notes kept as local-only (confirmed)" }
    }

    suspend fun migrateAll(): MigrationResult {
        val decryption = decryptGuestNotes()
        return reEncryptAndSave(
            notes = decryption.notes,
            decryptionFailedCount = decryption.failedCount,
        )
    }

    private suspend fun decryptGuestNotes(): GuestDecryptionResult {
        val guestNotes = noteDao.getUnconfirmedLocalNotes()

        if (guestNotes.isEmpty()) {
            return GuestDecryptionResult(emptyList(), 0)
        }

        logger.i { "Found ${guestNotes.size} guest notes to migrate" }
        var failed = 0
        val decrypted =
            guestNotes.mapNotNull { entity ->
                try {
                    val plaintext =
                        cryptoProvider.decryptWithDeviceKey(entity.encryptedData, entity.cipherType)
                    DecryptedGuestNote(
                        id = entity.id,
                        plaintext = plaintext,
                        cipherType = entity.cipherType,
                    )
                } catch (e: Exception) {
                    logger.e(e) { "Failed to decrypt guest note ${entity.id}" }
                    failed++
                    null
                }
            }
        return GuestDecryptionResult(decrypted, failed)
    }

    private suspend fun reEncryptAndSave(
        notes: List<DecryptedGuestNote>,
        decryptionFailedCount: Int = 0,
    ): MigrationResult {
        var migrated = 0
        var failed = decryptionFailedCount
        val now = Clock.System.now()

        for (note in notes) {
            if (reEncryptAndSaveNote(note, now)) {
                migrated++
            } else {
                failed++
            }
        }

        if (failed > 0) {
            logger.w {
                "Migration finished with $failed failure(s) — affected notes " +
                    "stay local-only and encrypted with the device key"
            }
        }

        logger.i { "Migration complete: $migrated migrated, $failed failed" }
        return MigrationResult(migrated, failed)
    }

    private suspend fun reEncryptAndSaveNote(
        note: DecryptedGuestNote,
        timestamp: Instant,
    ): Boolean =
        try {
            val newEncrypted = cryptoProvider.encrypt(note.plaintext, note.cipherType)

            noteDao.upsert(
                NoteEntity(
                    id = note.id,
                    encryptedData = newEncrypted,
                    cipherType = note.cipherType,
                    updatedAt = timestamp,
                    syncStatus = SyncStatus.PENDING,
                    version = 1,
                    isDeleted = false,
                    isLocalOnly = false,
                    isLocalConfirmed = false,
                ),
            )
            true
        } catch (e: Exception) {
            logger.e(e) { "Failed to re-encrypt note ${note.id}" }
            false
        }

    data class DecryptedGuestNote(
        val id: String,
        val plaintext: ByteArray,
        val cipherType: CipherType,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is DecryptedGuestNote) return false
            return id == other.id &&
                plaintext.contentEquals(other.plaintext) &&
                cipherType == other.cipherType
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + plaintext.contentHashCode()
            result = 31 * result + cipherType.hashCode()
            return result
        }
    }
}
