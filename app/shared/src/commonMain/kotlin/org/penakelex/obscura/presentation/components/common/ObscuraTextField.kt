package org.penakelex.obscura.presentation.components.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import org.penakelex.obscura.presentation.theme.ObscuraDimens

@Composable
fun ObscuraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    errorMessage: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val textState = rememberTextFieldState(value)

    HoistedTextFieldState(textState = textState, value = value, onValueChange = onValueChange)

    Column(modifier = modifier) {
        if (isPassword) {
            OutlinedSecureTextField(
                state = textState,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                label = label?.let { text -> { Text(text) } },
                placeholder =
                    placeholder?.let { text ->
                        { Text(text, style = MaterialTheme.typography.bodyMedium) }
                    },
                isError = errorMessage != null,
                textObfuscationMode =
                    if (passwordVisible) {
                        TextObfuscationMode.Visible
                    } else {
                        TextObfuscationMode.Hidden
                    },
                shape = MaterialTheme.shapes.medium,
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector =
                                if (passwordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                            contentDescription =
                                if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                },
                        )
                    }
                },
            )
        } else {
            OutlinedTextField(
                state = textState,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                readOnly = readOnly,
                label = label?.let { text -> { Text(text) } },
                placeholder =
                    placeholder?.let { text ->
                        { Text(text, style = MaterialTheme.typography.bodyMedium) }
                    },
                isError = errorMessage != null,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                lineLimits =
                    if (singleLine) {
                        TextFieldLineLimits.SingleLine
                    } else {
                        TextFieldLineLimits.Default
                    },
                shape = MaterialTheme.shapes.medium,
            )
        }

        if (errorMessage != null) {
            Spacer(Modifier.height(ObscuraDimens.Padding.xs))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun HoistedTextFieldState(
    textState: TextFieldState,
    value: String,
    onValueChange: (String) -> Unit,
) {
    LaunchedEffect(value) {
        if (textState.text.toString() != value) {
            textState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect(onValueChange)
    }
}
