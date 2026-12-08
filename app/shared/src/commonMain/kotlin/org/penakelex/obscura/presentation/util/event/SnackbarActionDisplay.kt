package org.penakelex.obscura.presentation.util.event

import androidx.compose.runtime.Composable
import obscura.app.shared.generated.resources.Res
import obscura.app.shared.generated.resources.action_details
import obscura.app.shared.generated.resources.action_retry
import obscura.app.shared.generated.resources.action_undo
import org.penakelex.obscura.presentation.util.text.TextSpec
import org.penakelex.obscura.presentation.util.text.resolve
import org.penakelex.obscura.presentation.util.text.resolveText

@Composable
fun SnackbarAction.toDisplayString(): String = textSpec().resolve()

suspend fun SnackbarAction.toDisplayLabel(): String = textSpec().resolveText()

private fun SnackbarAction.textSpec(): TextSpec =
    when (this) {
        SnackbarAction.Undo -> TextSpec(Res.string.action_undo)
        SnackbarAction.Retry -> TextSpec(Res.string.action_retry)
        SnackbarAction.OpenDetails -> TextSpec(Res.string.action_details)
    }
