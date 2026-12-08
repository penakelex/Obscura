package org.penakelex.obscura.domain.usecase.sync

import co.touchlab.kermit.Logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.penakelex.obscura.domain.exception.SyncException
import org.penakelex.obscura.domain.gateway.SettingsGateway
import org.penakelex.obscura.domain.gateway.SyncGateway
import org.penakelex.obscura.domain.model.note.SyncableNote
import org.penakelex.obscura.domain.model.sync.SyncResult
import org.penakelex.obscura.domain.model.sync.SyncResultStatus
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.repository.NoteRepository
import kotlin.time.Instant

class SyncNotesUseCase(
    private val noteRepository: NoteRepository,
    private val syncApplier: NoteSyncApplier,
    private val syncGateway: SyncGateway,
    private val authRepository: AuthRepository,
    private val settingsGateway: SettingsGateway,
) {
    private val logger = Logger.withTag(LOG_TAG)
    private val syncMutex = Mutex()

    suspend operator fun invoke(): Boolean {
        if (!authRepository.isLoggedIn()) {
            logger.d { "Skipping sync: user not logged in" }
            return false
        }

        return syncMutex.withLock {
            try {
                performSync()
            } catch (e: SyncException.Unauthenticated) {
                logger.w(e) { "Auth error during sync — forcing logout" }
                authRepository.logout()
                false
            } catch (e: SyncException.ServerUnavailable) {
                logger.w(e) { "Server unavailable, resetting connection and retrying" }
                syncGateway.resetConnection()
                retrySync()
            } catch (e: SyncException) {
                logger.e(e) { "Sync failed: ${e.message}" }
                false
            }
        }
    }

    private suspend fun retrySync(): Boolean =
        try {
            performSync()
        } catch (e: SyncException.Unauthenticated) {
            logger.w(e) { "Auth error on retry — forcing logout" }
            authRepository.logout()
            false
        } catch (e: SyncException) {
            logger.e(e) { "Retry after connection reset also failed: ${e.message}" }
            false
        }

    private suspend fun performSync(): Boolean {
        val result = executeSyncRound()
        logger.i {
            "Sync completed: applied ${result.appliedCount} local, " +
                "received ${result.receivedCount} server changes"
        }
        return true
    }

    private suspend fun executeSyncRound(): SyncRoundResult {
        val pendingChanges = noteRepository.getPendingChanges()
        val lastSyncTimestamp = settingsGateway.get().lastSyncTimestamp
        logger.d {
            "Sync round: ${pendingChanges.size} pending changes, lastSyncTs=$lastSyncTimestamp"
        }

        val result =
            syncGateway.sync(pendingChanges, Instant.fromEpochMilliseconds(lastSyncTimestamp))

        when (result.status) {
            SyncResultStatus.SUCCESS, SyncResultStatus.CONFLICT_RESOLVED -> {
                syncApplier.applyServerChanges(result.serverChanges)
                syncApplier.markLocalAsSynced(pendingChanges)
                settingsGateway
                    .setLastSyncTimestamp(result.newSyncTimestamp.toEpochMilliseconds())
            }

            SyncResultStatus.PARTIAL -> {
                logger.w { "Partial sync — applying what we got" }
                syncApplier.applyServerChanges(result.serverChanges)
                settingsGateway
                    .setLastSyncTimestamp(result.newSyncTimestamp.toEpochMilliseconds())
            }

            SyncResultStatus.AUTH_ERROR -> {
                throw SyncException.Unauthenticated(
                    IllegalStateException("Server returned AUTH_ERROR"),
                )
            }
        }

        logger.d { "Server changes: ${result.serverChanges.joinToString()}" }

        return SyncRoundResult(
            appliedCount = pendingChanges.size,
            receivedCount = result.serverChanges.size,
        )
    }

    private data class SyncRoundResult(
        val appliedCount: Int,
        val receivedCount: Int,
    )

    private companion object {
        const val LOG_TAG = "SyncNotesUseCase"
    }
}
