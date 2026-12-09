@file:Suppress("ktlint:standard:no-wildcard-imports")

package org.penakelex.obscura.presentation.util.error

import androidx.compose.runtime.Composable
import obscura.app.shared.generated.resources.*
import org.penakelex.obscura.presentation.util.text.TextSpec
import org.penakelex.obscura.presentation.util.text.resolve

@Composable
fun UiError.toDisplayString(): String = textSpec().resolve()

private fun UiError.textSpec(): TextSpec =
    when (this) {
        UiError.EmailBlank -> TextSpec(Res.string.validation_email_blank)
        is UiError.EmailTooLong -> TextSpec(Res.string.validation_email_too_long, listOf(maxLength))
        UiError.EmailInvalidFormat -> TextSpec(Res.string.validation_email_invalid_format)
        is UiError.PasswordTooShort ->
            TextSpec(Res.string.validation_password_too_short, listOf(minLength))

        is UiError.PasswordTooLong ->
            TextSpec(Res.string.validation_password_too_long, listOf(maxLength))

        UiError.CurrentPasswordBlank -> TextSpec(Res.string.validation_current_password_blank)
        UiError.CurrentPasswordInvalid -> TextSpec(Res.string.validation_current_password_invalid)
        UiError.PasswordsMatch -> TextSpec(Res.string.validation_passwords_match)
        UiError.ConfirmPasswordMismatch -> TextSpec(Res.string.validation_confirm_password_mismatch)

        UiError.ContentBlank -> TextSpec(Res.string.validation_content_blank)
        is UiError.ContentTooLong ->
            TextSpec(Res.string.validation_content_too_long, listOf(maxLength))

        is UiError.DeviceInfoTooLong ->
            TextSpec(Res.string.validation_device_info_too_long, listOf(maxLength))

        UiError.InvalidTimestamp -> TextSpec(Res.string.validation_invalid_timestamp)
    }
