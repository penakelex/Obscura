package org.penakelex.obscura.grpc

import com.google.protobuf.ByteString
import io.grpc.Status
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import org.penakelex.obscura.config.ServerConfig
import org.penakelex.obscura.db.model.Note
import org.penakelex.obscura.db.repository.NoteRepository
import org.penakelex.obscura.db.repository.SessionRepository
import org.penakelex.obscura.exception.auth.AuthException
import org.penakelex.obscura.proto.ClientSyncPayload
import org.penakelex.obscura.proto.NoteProto
import org.penakelex.obscura.proto.SecureNotesSyncGrpcKt
import org.penakelex.obscura.proto.ServerSyncPayload
import org.penakelex.obscura.proto.SyncStatus
import org.slf4j.LoggerFactory
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

class NotesSyncService(
    private val noteRepository: NoteRepository,
    private val sessionRepository: SessionRepository,
    private val validationConfig: ServerConfig.Validation,
) : SecureNotesSyncGrpcKt.SecureNotesSyncCoroutineImplBase() {
    private val logger = LoggerFactory.getLogger(NotesSyncService::class.java)

    override fun syncNotes(requests: Flow<ClientSyncPayload>): Flow<ServerSyncPayload> =
        flow {
            val rawToken =
                GrpcContext.RAW_TOKEN_KEY.get()
                    ?: throw Status.UNAUTHENTICATED
                        .withDescription("Missing authorization token")
                        .asRuntimeException()

            val userId =
                try {
                    sessionRepository.findActiveByRawToken(rawToken).userId
                } catch (e: AuthException) {
                    throw Status.UNAUTHENTICATED
                        .withDescription(e.message)
                        .asRuntimeException()
                }

            logger.info("Sync stream opened for user {}", userId)
            var payloadCount = 0

            try {
                requests.collect { clientPayload ->
                    payloadCount++
                    processPayload(userId, payloadCount, clientPayload)
                }
            } finally {
                logger.info(
                    "Sync stream closed for user {} after {} payloads",
                    userId,
                    payloadCount,
                )
            }
        }

    private suspend fun FlowCollector<ServerSyncPayload>.processPayload(
        userId: Uuid,
        payloadCount: Int,
        clientPayload: ClientSyncPayload,
    ) {
        try {
            val changes = clientPayload.clientChangesList

            if (isOversized(userId, payloadCount, changes.size)) {
                emit(partialPayload(clientPayload.lastSyncTimestamp))
                return
            }

            if (changes.isNotEmpty()) {
                noteRepository.upsertNotes(userId, changes)
                logger.debug(
                    "Applied {} changes for user {} in payload #{}",
                    changes.size,
                    userId,
                    payloadCount,
                )
            }

            emit(
                buildSuccessPayload(
                    userId,
                    Instant.fromEpochMilliseconds(clientPayload.lastSyncTimestamp),
                    payloadCount,
                ),
            )
        } catch (e: Exception) {
            logger.error(
                "Sync error for user {} in payload #{}: {}",
                userId,
                payloadCount,
                e.message,
                e,
            )
            emit(partialPayload(clientPayload.lastSyncTimestamp))
        }
    }

    private fun isOversized(
        userId: Uuid,
        payloadCount: Int,
        changesSize: Int,
    ): Boolean {
        val maxChanges = validationConfig.sync.maxChangesPerPayload
        if (changesSize <= maxChanges) return false

        logger.warn(
            "Payload #{} too large from user {}: {} changes (max {})",
            payloadCount,
            userId,
            changesSize,
            maxChanges,
        )
        return true
    }

    private suspend fun buildSuccessPayload(
        userId: Uuid,
        lastSyncTimestamp: Instant,
        payloadCount: Int,
    ): ServerSyncPayload {
        val newTimestamp = Clock.System.now()

        val serverDelta =
            noteRepository.getDelta(
                userId = userId,
                lastSyncTimestamp = lastSyncTimestamp,
                untilTimestamp = newTimestamp,
            )

        logger.debug(
            "Sync payload #{} completed for user {}: sent {} server changes",
            payloadCount,
            userId,
            serverDelta.size,
        )

        return ServerSyncPayload
            .newBuilder()
            .addAllServerChanges(serverDelta.map { it.toProto() })
            .setNewSyncTimestamp(newTimestamp.toEpochMilliseconds())
            .setStatus(SyncStatus.SUCCESS)
            .build()
    }

    private fun partialPayload(lastSyncTimestamp: Long): ServerSyncPayload =
        ServerSyncPayload
            .newBuilder()
            .setStatus(SyncStatus.PARTIAL)
            .setNewSyncTimestamp(lastSyncTimestamp)
            .build()

    private fun Note.toProto(): NoteProto =
        NoteProto
            .newBuilder()
            .setId(id.toString())
            .setEncryptedData(ByteString.copyFrom(encryptedData))
            .setCipherType(cipherType)
            .setUpdatedAt(updatedAt.toEpochMilliseconds())
            .setIsDeleted(isDeleted)
            .build()
}
