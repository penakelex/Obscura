package org.penakelex.obscura.presentation.screens.notes.editor.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import obscura.app.shared.generated.resources.Res
import obscura.app.shared.generated.resources.back
import obscura.app.shared.generated.resources.create_note
import obscura.app.shared.generated.resources.edit_note
import obscura.app.shared.generated.resources.make_note_local
import obscura.app.shared.generated.resources.make_note_synced
import obscura.app.shared.generated.resources.save
import obscura.app.shared.generated.resources.saved
import org.jetbrains.compose.resources.stringResource
import org.penakelex.obscura.presentation.theme.ObscuraDimens

@Composable
fun NoteEditorTopBar(
    isEditMode: Boolean,
    isSaving: Boolean,
    isSaveEnabled: Boolean,
    hasUnsavedChanges: Boolean,
    isLocalOnly: Boolean,
    showLocalToggle: Boolean,
    isLocalToggleEnabled: Boolean,
    onToggleLocalClick: () -> Unit,
    onBackClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        title = {
            Text(
                text =
                    if (isEditMode) {
                        stringResource(Res.string.edit_note)
                    } else {
                        stringResource(Res.string.create_note)
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(Res.string.back),
                )
            }
        },
        actions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ObscuraDimens.Padding.s),
            ) {
                if (showLocalToggle) {
                    val localToggleLabel =
                        stringResource(
                            if (isLocalOnly) {
                                Res.string.make_note_synced
                            } else {
                                Res.string.make_note_local
                            },
                        )
                    ActionTooltip(text = localToggleLabel) {
                        IconButton(onClick = onToggleLocalClick, enabled = isLocalToggleEnabled) {
                            Icon(
                                imageVector =
                                    if (isLocalOnly) {
                                        Icons.Outlined.CloudOff
                                    } else {
                                        Icons.Outlined.Cloud
                                    },
                                contentDescription = localToggleLabel,
                                tint =
                                    if (isLocalToggleEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                            .copy(alpha = 0.38f)
                                    },
                            )
                        }
                    }
                }
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    val saveLabel =
                        stringResource(if (hasUnsavedChanges) Res.string.save else Res.string.saved)
                    ActionTooltip(text = saveLabel) {
                        IconButton(onClick = onSaveClick, enabled = isSaveEnabled) {
                            Crossfade(
                                targetState = hasUnsavedChanges,
                                animationSpec = tween(durationMillis = 300),
                                label = "saveIcon",
                            ) { unsaved ->
                                Icon(
                                    imageVector =
                                        if (unsaved) {
                                            Icons.Default.Save
                                        } else {
                                            Icons.Default.Check
                                        },
                                    contentDescription = saveLabel,
                                    tint =
                                        if (isSaveEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant
                                                .copy(alpha = 0.38f)
                                        },
                                )
                            }
                        }
                    }
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionTooltip(
    text: String,
    content: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above,
            ObscuraDimens.Padding.xs,
        ),
        tooltip = {
            PlainTooltip {
                Text(text = text)
            }
        },
        state = rememberTooltipState(),
        content = content,
    )
}
