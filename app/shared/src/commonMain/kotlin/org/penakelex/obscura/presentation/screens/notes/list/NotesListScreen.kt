package org.penakelex.obscura.presentation.screens.notes.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import obscura.app.shared.generated.resources.Res
import obscura.app.shared.generated.resources.cancel
import obscura.app.shared.generated.resources.create_note
import obscura.app.shared.generated.resources.delete
import obscura.app.shared.generated.resources.delete_corrupted_notes
import obscura.app.shared.generated.resources.delete_corrupted_notes_confirm
import obscura.app.shared.generated.resources.delete_note
import obscura.app.shared.generated.resources.delete_note_confirm
import obscura.app.shared.generated.resources.guest_notes_keep_local
import obscura.app.shared.generated.resources.guest_notes_migrate
import obscura.app.shared.generated.resources.guest_notes_prompt_message
import obscura.app.shared.generated.resources.guest_notes_prompt_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.penakelex.obscura.presentation.components.common.FullScreenLoading
import org.penakelex.obscura.presentation.components.common.ObscuraSnackbarHostState
import org.penakelex.obscura.presentation.components.dialogs.ConfirmDialog
import org.penakelex.obscura.presentation.screens.notes.list.components.NotesListContent
import org.penakelex.obscura.presentation.screens.notes.list.components.NotesListTopBar
import org.penakelex.obscura.presentation.util.event.SnackbarAction
import org.penakelex.obscura.presentation.util.event.UiEvent
import org.penakelex.obscura.presentation.util.event.toDisplayLabel

@Composable
fun NotesListScreen(
    snackbarHostState: ObscuraSnackbarHostState,
    viewModel: NotesListViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val deleteConfirmTitle = stringResource(Res.string.delete_note)
    val deleteConfirmMessage = stringResource(Res.string.delete_note_confirm)
    val confirmText = stringResource(Res.string.delete)
    val cancelText = stringResource(Res.string.cancel)

    val showDeleteConfirmDialog = remember { mutableStateOf(false) }
    val showDeleteCorruptedDialog = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    val actionLabel = event.action?.toDisplayLabel()
                    val result =
                        snackbarHostState.showSnackbar(
                            message = event.message,
                            actionLabel = actionLabel,
                            duration =
                                if (event.action == SnackbarAction.Undo) {
                                    SnackbarDuration.Long
                                } else {
                                    SnackbarDuration.Short
                                },
                        )

                    when (event.action) {
                        SnackbarAction.Undo -> {
                            when (result) {
                                SnackbarResult.ActionPerformed -> viewModel.undoLastDelete()
                                SnackbarResult.Dismissed -> viewModel.onUndoDismissed()
                            }
                        }

                        SnackbarAction.Retry -> {
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.onManualSync()
                            }
                        }

                        SnackbarAction.OpenDetails, null -> {}
                    }
                }

                is UiEvent.Navigate, is UiEvent.NavigateBack -> {}
            }
        }
    }

    if (showDeleteConfirmDialog.value) {
        ConfirmDialog(
            title = deleteConfirmTitle,
            message = deleteConfirmMessage,
            confirmText = confirmText,
            dismissText = cancelText,
            onConfirm = {
                viewModel.onDeleteSelectedConfirmed()
                showDeleteConfirmDialog.value = false
            },
            onDismiss = { showDeleteConfirmDialog.value = false },
            isDestructive = true,
        )
    }

    if (showDeleteCorruptedDialog.value) {
        ConfirmDialog(
            title = stringResource(Res.string.delete_corrupted_notes),
            message =
                stringResource(
                    Res.string.delete_corrupted_notes_confirm,
                    state.corruptedNoteIds.size,
                ),
            confirmText = confirmText,
            dismissText = cancelText,
            onConfirm = {
                viewModel.onDeleteCorruptedConfirmed()
                showDeleteCorruptedDialog.value = false
            },
            onDismiss = { showDeleteCorruptedDialog.value = false },
            isDestructive = true,
        )
    }

    if (state.guestNotesPromptCount > 0) {
        ConfirmDialog(
            title = stringResource(Res.string.guest_notes_prompt_title),
            message =
                stringResource(
                    Res.string.guest_notes_prompt_message,
                    state.guestNotesPromptCount,
                ),
            confirmText = stringResource(Res.string.guest_notes_migrate),
            dismissText = stringResource(Res.string.guest_notes_keep_local),
            onConfirm = viewModel::onMigrateGuestNotes,
            onDismiss = viewModel::onKeepGuestNotesLocal,
            isDestructive = false,
            autoDismissOnConfirm = false,
        )
    }

    NotesListScreenContent(
        state = state,
        onSearchToggle = viewModel::onToggleSearch,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSyncClick = viewModel::onManualSync,
        onSettingsClick = viewModel::onSettingsClick,
        onAccountClick = viewModel::onAccountClick,
        onSessionsClick = viewModel::onSessionsClick,
        onSelectAll = viewModel::onSelectAll,
        onDeselectAll = viewModel::onDeselectAll,
        onDeleteSelected = { showDeleteConfirmDialog.value = true },
        onCancelSelection = viewModel::onCancelSelectionMode,
        onNoteClick = viewModel::onNoteClick,
        onNoteLongClick = viewModel::onNoteLongClick,
        onRefresh = viewModel::onRefresh,
        onCreateNote = viewModel::onCreateNoteClick,
        onSwipeDelete = viewModel::onDeleteNoteSwipe,
        onToggleNoteSelection = viewModel::onToggleNoteSelection,
        onDismissCorruptedBanner = viewModel::onDismissCorruptedBanner,
        onMinimizeCorruptedBanner = viewModel::onMinimizeCorruptedBanner,
        onExpandCorruptedBanner = viewModel::onExpandCorruptedBanner,
        onDeleteCorruptedClick = { showDeleteCorruptedDialog.value = true },
    )
}

@Composable
private fun NotesListScreenContent(
    state: NotesListUiState,
    onSearchToggle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSyncClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onAccountClick: () -> Unit,
    onSessionsClick: () -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCancelSelection: () -> Unit,
    onNoteClick: (String) -> Unit,
    onNoteLongClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onCreateNote: () -> Unit,
    onSwipeDelete: (String) -> Unit,
    onToggleNoteSelection: (String) -> Unit,
    onDismissCorruptedBanner: () -> Unit,
    onMinimizeCorruptedBanner: () -> Unit,
    onExpandCorruptedBanner: () -> Unit,
    onDeleteCorruptedClick: () -> Unit,
) {
    Scaffold(
        topBar = {
            NotesListTopBar(
                state = state,
                onSearchToggle = onSearchToggle,
                onSearchQueryChange = onSearchQueryChange,
                onSyncClick = onSyncClick,
                onSettingsClick = onSettingsClick,
                onAccountClick = onAccountClick,
                onSessionsClick = onSessionsClick,
                onSelectAll = onSelectAll,
                onDeselectAll = onDeselectAll,
                onDeleteSelected = onDeleteSelected,
                onCancelSelection = onCancelSelection,
                onExpandCorruptedBanner = onExpandCorruptedBanner,
            )
        },
        floatingActionButton = {
            if (!state.isSelectionMode && !state.isLoading) {
                FloatingActionButton(
                    onClick = onCreateNote,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(Res.string.create_note),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            if (state.isLoading) {
                FullScreenLoading()
            } else {
                NotesListContent(
                    state = state,
                    onNoteClick = onNoteClick,
                    onNoteLongClick = onNoteLongClick,
                    onRefresh = onRefresh,
                    onSwipeDelete = onSwipeDelete,
                    onToggleNoteSelection = onToggleNoteSelection,
                    onDismissCorruptedBanner = onDismissCorruptedBanner,
                    onMinimizeCorruptedBanner = onMinimizeCorruptedBanner,
                    onDeleteCorruptedClick = onDeleteCorruptedClick,
                )
            }
        }
    }
}
