@file:Suppress("ktlint:standard:no-wildcard-imports")

package org.penakelex.obscura.presentation.util.message

import androidx.compose.runtime.Composable
import obscura.app.shared.generated.resources.*
import org.penakelex.obscura.presentation.util.text.TextSpec
import org.penakelex.obscura.presentation.util.text.resolve
import org.penakelex.obscura.presentation.util.text.resolveText

@Composable
fun UiMessage.toDisplayString(): String =
    (this as? UiMessage.Error.Unknown)?.message ?: textSpec().resolve()

suspend fun UiMessage.toDisplayMessage(): String =
    (this as? UiMessage.Error.Unknown)?.message ?: textSpec().resolveText()

private fun UiMessage.textSpec(): TextSpec =
    when (this) {
        is UiMessage.Success -> this.textSpec()
        is UiMessage.Error -> this.textSpec()
        is UiMessage.Warning -> this.textSpec()
    }

private fun UiMessage.Success.textSpec(): TextSpec =
    when (this) {
        UiMessage.Success.LoginSuccessful -> TextSpec(Res.string.msg_login_successful)
        UiMessage.Success.RegisterSuccessful -> TextSpec(Res.string.msg_register_successful)
        UiMessage.Success.LogoutSuccessful -> TextSpec(Res.string.msg_logout_successful)
        UiMessage.Success.SyncSuccessful -> TextSpec(Res.string.msg_sync_successful)
        UiMessage.Success.AlreadySaved -> TextSpec(Res.string.msg_already_saved)
        UiMessage.Success.NoteMadeLocal -> TextSpec(Res.string.msg_note_made_local)
        UiMessage.Success.NoteMadeSynced -> TextSpec(Res.string.msg_note_made_synced)

        is UiMessage.Success.GuestNotesMigrated ->
            TextSpec(Res.string.msg_guest_notes_migrated, listOf(count))
        UiMessage.Success.NoteRestored -> TextSpec(Res.string.msg_note_restored)

        is UiMessage.Success.NotesDeleted -> {
            if (count == 1) {
                TextSpec(Res.string.msg_notes_deleted_one)
            } else {
                TextSpec(Res.string.msg_notes_deleted_many, listOf(count))
            }
        }

        UiMessage.Success.PasswordChanged -> TextSpec(Res.string.msg_password_changed)
        UiMessage.Success.EmailChanged -> TextSpec(Res.string.msg_email_changed)
        UiMessage.Success.AccountDeleted -> TextSpec(Res.string.msg_account_deleted)
        UiMessage.Success.SessionRevoked -> TextSpec(Res.string.msg_session_revoked)
    }

private fun UiMessage.Error.textSpec(): TextSpec =
    when (this) {
        UiMessage.Error.InvalidCredentials -> TextSpec(Res.string.error_invalid_credentials)
        is UiMessage.Error.EmailAlreadyRegistered ->
            TextSpec(Res.string.error_email_already_registered, listOf(email))

        UiMessage.Error.SessionExpired -> TextSpec(Res.string.error_session_expired)
        UiMessage.Error.SessionNotFound -> TextSpec(Res.string.error_session_not_found)
        UiMessage.Error.NetworkError -> TextSpec(Res.string.error_network)
        is UiMessage.Error.ServerError -> TextSpec(Res.string.error_server, listOf(statusCode))
        UiMessage.Error.ServerUnavailable -> TextSpec(Res.string.error_server_unavailable)
        UiMessage.Error.SyncUnauthenticated -> TextSpec(Res.string.error_sync_unauthenticated)
        UiMessage.Error.SyncTimeout -> TextSpec(Res.string.error_sync_timeout)
        UiMessage.Error.InvalidPayload -> TextSpec(Res.string.error_invalid_payload)
        UiMessage.Error.UnknownSyncError -> TextSpec(Res.string.error_sync_unknown)
        UiMessage.Error.DecryptionFailed -> TextSpec(Res.string.error_decryption_failed)
        is UiMessage.Error.NoteNotFound -> TextSpec(Res.string.error_note_not_found)
        is UiMessage.Error.Unknown -> TextSpec(Res.string.error_unknown)
        UiMessage.Error.KeysetDecryptionFailed ->
            TextSpec(Res.string.error_keyset_decryption_failed)
    }

private fun UiMessage.Warning.textSpec(): TextSpec =
    when (this) {
        is UiMessage.Warning.CorruptedNotesSkipped ->
            TextSpec(Res.string.msg_corrupted_notes_skipped, listOf(count))

        UiMessage.Warning.PasswordRecoveryUnavailable ->
            TextSpec(Res.string.msg_password_recovery_unavailable)

        UiMessage.Warning.SyncRequiresAuth -> TextSpec(Res.string.sync_requires_auth)
        UiMessage.Warning.AccountRequiresAuth -> TextSpec(Res.string.account_requires_auth)
        UiMessage.Warning.SessionsRequiresAuth -> TextSpec(Res.string.sessions_requires_auth)
    }
