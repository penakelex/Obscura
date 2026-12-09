package org.penakelex.obscura.presentation.components.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import org.penakelex.obscura.presentation.theme.CodeTypography
import org.penakelex.obscura.presentation.theme.ObscuraDimens

@Composable
fun MarkdownEditor(
    content: String,
    onContentChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var mode by remember { mutableStateOf(MarkdownEditorMode.EDITOR) }

    Column(modifier = modifier) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ObscuraDimens.Padding.m),
            horizontalArrangement = Arrangement.spacedBy(ObscuraDimens.Padding.s),
        ) {
            MarkdownEditorMode.entries.forEach { editorMode ->
                FilterChip(
                    selected = mode == editorMode,
                    onClick = { mode = editorMode },
                    elevation = null,
                    label = { Text(editorMode.toDisplayString()) },
                )
            }
        }
        Spacer(Modifier.height(ObscuraDimens.Padding.s))

        when (mode) {
            MarkdownEditorMode.EDITOR -> {
                EditorPane(
                    content = content,
                    onContentChange = onContentChange,
                    placeholder = placeholder,
                    enabled = enabled,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = ObscuraDimens.Padding.m)
                            .padding(bottom = ObscuraDimens.Padding.m),
                )
            }

            MarkdownEditorMode.PREVIEW -> {
                PreviewPane(
                    content = content,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(ObscuraDimens.Padding.m),
                )
            }

            MarkdownEditorMode.SPLIT -> {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(bottom = ObscuraDimens.Padding.m),
                ) {
                    EditorPane(
                        content = content,
                        onContentChange = onContentChange,
                        placeholder = placeholder,
                        enabled = enabled,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(
                                    start = ObscuraDimens.Padding.m,
                                    end = ObscuraDimens.Padding.xs,
                                ),
                    )
                    PreviewPane(
                        content = content,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(
                                    start = ObscuraDimens.Padding.xs,
                                    end = ObscuraDimens.Padding.m,
                                    top = ObscuraDimens.Padding.m,
                                ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorPane(
    content: String,
    onContentChange: (String) -> Unit,
    placeholder: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .border(
                    width = ObscuraDimens.Padding.xs / 4,
                    color = MaterialTheme.colorScheme.outline,
                    shape = MaterialTheme.shapes.medium,
                ).background(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                ).padding(ObscuraDimens.Padding.m),
    ) {
        if (content.isEmpty()) {
            Text(
                text = placeholder,
                style = CodeTypography.editor,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }

        MarkdownTextField(
            content = content,
            onContentChange = onContentChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun PreviewPane(
    content: String,
    modifier: Modifier = Modifier,
) {
    MarkdownRenderer(
        content = content,
        modifier = modifier.verticalScroll(rememberScrollState()),
    )
}

@Composable
private fun MarkdownTextField(
    content: String,
    onContentChange: (String) -> Unit,
    enabled: Boolean,
) {
    val textState = rememberTextFieldState(content)

    LaunchedEffect(content) {
        if (textState.text.toString() != content) {
            textState.setTextAndPlaceCursorAtEnd(content)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect(onContentChange)
    }

    BasicTextField(
        state = textState,
        modifier = Modifier.fillMaxSize(),
        enabled = enabled,
        textStyle = CodeTypography.editor.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
    )
}
