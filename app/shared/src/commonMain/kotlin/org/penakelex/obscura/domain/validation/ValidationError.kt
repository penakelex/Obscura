package org.penakelex.obscura.domain.validation

sealed class ValidationError(
    val field: String,
    val message: String,
) {
    class EmailBlank : ValidationError(ValidationFields.EMAIL, "Email must not be blank")

    class EmailTooLong(
        val maxLength: Int,
    ) : ValidationError(ValidationFields.EMAIL, "Email exceeds $maxLength characters")

    class EmailInvalidFormat : ValidationError(ValidationFields.EMAIL, "Invalid email format")

    class PasswordTooShort(
        val minLength: Int,
        field: String = ValidationFields.PASSWORD,
    ) : ValidationError(field, "Password must be at least $minLength characters")

    class PasswordTooLong(
        val maxLength: Int,
        field: String = ValidationFields.PASSWORD,
    ) : ValidationError(field, "Password must not exceed $maxLength characters")

    class CurrentPasswordBlank :
        ValidationError(ValidationFields.CURRENT_PASSWORD, "Current password is required")

    class CurrentPasswordInvalid :
        ValidationError(ValidationFields.CURRENT_PASSWORD, "Current password is incorrect")

    class PasswordsMatch :
        ValidationError(
            ValidationFields.NEW_PASSWORD,
            "New password must differ from current password",
        )

    class ConfirmPasswordMismatch :
        ValidationError(ValidationFields.CONFIRM_PASSWORD, "Passwords do not match")

    class ContentBlank : ValidationError(ValidationFields.CONTENT, "Note content must not be blank")

    class ContentTooLong(
        val maxLength: Int,
    ) : ValidationError(ValidationFields.CONTENT, "Content exceeds $maxLength characters")

    class InvalidTimestamp :
        ValidationError(ValidationFields.TIMESTAMP, "Timestamp must be non-negative")

    class DeviceInfoTooLong(
        val maxLength: Int,
    ) : ValidationError(
            ValidationFields.DEVICE_INFO,
            "Device info must not exceed $maxLength characters",
        )
}
