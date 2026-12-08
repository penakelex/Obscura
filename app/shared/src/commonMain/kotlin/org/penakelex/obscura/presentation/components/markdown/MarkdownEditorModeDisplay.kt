package org.penakelex.obscura.presentation.components.markdown

import androidx.compose.runtime.Composable
import obscura.app.shared.generated.resources.Res
import obscura.app.shared.generated.resources.editor_mode_editor
import obscura.app.shared.generated.resources.editor_mode_preview
import obscura.app.shared.generated.resources.editor_mode_split
import org.penakelex.obscura.presentation.util.text.TextSpec
import org.penakelex.obscura.presentation.util.text.resolve

@Composable
fun MarkdownEditorMode.toDisplayString(): String = textSpec().resolve()

private fun MarkdownEditorMode.textSpec(): TextSpec =
    when (this) {
        MarkdownEditorMode.EDITOR -> TextSpec(Res.string.editor_mode_editor)
        MarkdownEditorMode.PREVIEW -> TextSpec(Res.string.editor_mode_preview)
        MarkdownEditorMode.SPLIT -> TextSpec(Res.string.editor_mode_split)
    }
