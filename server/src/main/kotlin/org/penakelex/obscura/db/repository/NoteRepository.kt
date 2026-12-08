package org.penakelex.obscura.db.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.penakelex.obscura.config.ServerConfig
import org.penakelex.obscura.db.model.Note
import org.penakelex.obscura.db.tables.Notes
import org.penakelex.obscura.exception.validation.ValidationException
import org.penakelex.obscura.proto.NoteProto
import org.slf4j.LoggerFactory
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.uuid.Uuid

class NoteRepository(
    private val validationConfig: ServerConfig.Validation,
) {
    private val logger = LoggerFactory.getLogger(NoteRepository::class.java)

    data class NotesPage(
        val notes: List<Note>,
        val totalCount: Int,
    )

    private fun ResultRow.toNote(): Note =
        Note(
            id = this[Notes.id],
            userId = this[Notes.userId],
            encryptedData = this[Notes.encryptedData],
            cipherType = this[Notes.cipherType].toInt(),
            updatedAt = this[Notes.updatedAt],
            serverUpdatedAt = this[Notes.serverUpdatedAt],
            isDeleted = this[Notes.isDeleted],
        )

    suspend fun upsertNotes(
        userId: Uuid,
        changes: List<NoteProto>,
    ) = withContext(Dispatchers.IO) {
        validatePayloadSize(userId, changes)

        suspendTransaction {
            val toUpsert = filterOutdated(changes)

            if (toUpsert.isEmpty()) {
                logger.debug(
                    "No changes accepted for user {} ({} received, all outdated)",
                    userId,
                    changes.size,
                )
                return@suspendTransaction
            }

            val serverTimestamp = Clock.System.now()

            logger.debug(
                "Upserting {} of {} changes for user {}",
                toUpsert.size,
                changes.size,
                userId,
            )

            batchUpsertChanges(userId, toUpsert, serverTimestamp)
        }
    }

    private fun validatePayloadSize(
        userId: Uuid,
        changes: List<NoteProto>,
    ) {
        val maxSize = validationConfig.note.maxEncryptedSizeBytes
        val oversizedCount = changes.count { it.encryptedData.size() > maxSize }

        if (oversizedCount != 0) {
            logger.warn(
                "User {} sent {} oversized notes (max {} bytes)",
                userId,
                oversizedCount,
                maxSize,
            )
            throw ValidationException.PayloadTooLarge(maxSize)
        }
    }

    private fun filterOutdated(changes: List<NoteProto>): List<NoteProto> {
        val existingIds = changes.map { Uuid.parse(it.id) }
        val existingNotes =
            Notes
                .selectAll()
                .where { Notes.id inList existingIds }
                .associate { it[Notes.id] to it[Notes.updatedAt] }

        return changes.filter { proto ->
            val existingUpdatedAt = existingNotes[Uuid.parse(proto.id)]
            existingUpdatedAt == null ||
                Instant.fromEpochMilliseconds(proto.updatedAt) > existingUpdatedAt
        }
    }

    private fun batchUpsertChanges(
        userId: Uuid,
        toUpsert: List<NoteProto>,
        serverTimestamp: Instant,
    ) {
        Notes.batchUpsert(
            data = toUpsert,
            keys = arrayOf(Notes.id),
            onUpdate = {
                it[Notes.encryptedData] = insertValue(Notes.encryptedData)
                it[Notes.cipherType] = insertValue(Notes.cipherType)
                it[Notes.updatedAt] = insertValue(Notes.updatedAt)
                it[Notes.serverUpdatedAt] = serverTimestamp
                it[Notes.isDeleted] = insertValue(Notes.isDeleted)
            },
        ) { proto ->
            this[Notes.id] = Uuid.parse(proto.id)
            this[Notes.userId] = userId
            this[Notes.encryptedData] = proto.encryptedData.toByteArray()
            this[Notes.cipherType] = proto.cipherType.toShort()
            this[Notes.updatedAt] = Instant.fromEpochMilliseconds(proto.updatedAt)
            this[Notes.serverUpdatedAt] = serverTimestamp
            this[Notes.isDeleted] = proto.isDeleted
        }
    }

    suspend fun getDelta(
        userId: Uuid,
        lastSyncTimestamp: Instant,
        untilTimestamp: Instant? = null,
    ): List<Note> =
        withContext(Dispatchers.IO) {
            val afterLastSyncInstant = lastSyncTimestamp
            val untilInstant = untilTimestamp

            suspendTransaction {
                Notes
                    .selectAll()
                    .where {
                        val afterLastSync =
                            (Notes.userId eq userId) and
                                (Notes.serverUpdatedAt greater afterLastSyncInstant)
                        if (untilInstant != null) {
                            afterLastSync and (Notes.serverUpdatedAt lessEq untilInstant)
                        } else {
                            afterLastSync
                        }
                    }.orderBy(
                        Notes.serverUpdatedAt to SortOrder.ASC,
                    ).map { it.toNote() }
            }
        }

    suspend fun findAllByUserId(
        userId: Uuid,
        limit: Int,
        offset: Int,
        includeDeleted: Boolean,
    ): NotesPage =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                val baseQuery =
                    Notes.selectAll().where {
                        if (includeDeleted) {
                            Notes.userId eq userId
                        } else {
                            (Notes.userId eq userId) and (Notes.isDeleted eq false)
                        }
                    }

                val totalCount = baseQuery.count().toInt()

                val notes =
                    baseQuery
                        .orderBy(Notes.updatedAt to SortOrder.DESC)
                        .limit(limit)
                        .offset(offset.toLong())
                        .map { it.toNote() }

                NotesPage(notes, totalCount)
            }
        }

    suspend fun findByIdAndUser(
        noteId: Uuid,
        userId: Uuid,
    ): Note? =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Notes
                    .selectAll()
                    .where { (Notes.id eq noteId) and (Notes.userId eq userId) }
                    .singleOrNull()
                    ?.toNote()
            }
        }

    suspend fun countByUserId(
        userId: Uuid,
        includeDeleted: Boolean,
    ): Int =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Notes
                    .selectAll()
                    .where {
                        if (includeDeleted) {
                            Notes.userId eq userId
                        } else {
                            (Notes.userId eq userId) and (Notes.isDeleted eq false)
                        }
                    }.count()
                    .toInt()
            }
        }

    suspend fun deleteAllByUserId(userId: Uuid): Int =
        withContext(Dispatchers.IO) {
            suspendTransaction {
                Notes.deleteWhere { Notes.userId eq userId }
            }
        }

    suspend fun purgeOldDeletedNotes(retentionDays: Int): Int =
        withContext(Dispatchers.IO) {
            val cutoff = Clock.System.now() - retentionDays.days
            suspendTransaction {
                Notes.deleteWhere {
                    (Notes.isDeleted eq true) and (Notes.serverUpdatedAt less cutoff)
                }
            }
        }
}
