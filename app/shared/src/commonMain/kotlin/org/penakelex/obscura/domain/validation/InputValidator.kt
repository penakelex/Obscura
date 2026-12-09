package org.penakelex.obscura.domain.validation

object InputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    object Limits {
        const val EMAIL_MAX_LENGTH = 255
        const val PASSWORD_MIN_LENGTH = 8
        const val PASSWORD_MAX_LENGTH = 128
        const val NOTE_CONTENT_MAX_LENGTH = 100_000
        const val DEVICE_INFO_MAX_LENGTH = 128
    }

    fun validateEmail(email: String): ValidationError? =
        when {
            email.isBlank() -> ValidationError.EmailBlank()
            email.length > Limits.EMAIL_MAX_LENGTH ->
                ValidationError.EmailTooLong(Limits.EMAIL_MAX_LENGTH)
            !EMAIL_REGEX.matches(email) -> ValidationError.EmailInvalidFormat()
            else -> null
        }

    fun validatePassword(
        password: String,
        field: String = ValidationFields.PASSWORD,
    ): ValidationError? =
        when {
            password.length < Limits.PASSWORD_MIN_LENGTH ->
                ValidationError.PasswordTooShort(Limits.PASSWORD_MIN_LENGTH, field)
            password.length > Limits.PASSWORD_MAX_LENGTH ->
                ValidationError.PasswordTooLong(Limits.PASSWORD_MAX_LENGTH, field)
            else -> null
        }

    fun validateNoteContent(content: String): ValidationError? =
        when {
            content.isBlank() -> ValidationError.ContentBlank()
            content.length > Limits.NOTE_CONTENT_MAX_LENGTH ->
                ValidationError.ContentTooLong(Limits.NOTE_CONTENT_MAX_LENGTH)
            else -> null
        }

    fun validateDeviceInfo(deviceInfo: String): ValidationError? =
        if (deviceInfo.length > Limits.DEVICE_INFO_MAX_LENGTH) {
            ValidationError.DeviceInfoTooLong(Limits.DEVICE_INFO_MAX_LENGTH)
        } else {
            null
        }
}
