package org.penakelex.obscura.rest.service

import org.penakelex.obscura.config.ServerConfig
import org.penakelex.obscura.contract.ErrorCodes
import org.penakelex.obscura.contract.rest.responses.common.FieldError
import org.penakelex.obscura.exception.validation.ValidationException

class AuthInputValidator(
    private val validationConfig: ServerConfig.Validation,
) {
    fun validateAuthInput(
        email: String,
        authHash: String,
        deviceInfo: String?,
    ) {
        val errors =
            buildList {
                emailFieldError(email)?.let(::add)
                authHashFieldError(authHash)?.let(::add)
                deviceInfoFieldError(deviceInfo)?.let(::add)
            }

        if (errors.isNotEmpty()) {
            throw ValidationException.MultipleFields(errors)
        }
    }

    fun validateEmail(email: String) {
        val exception =
            when {
                email.isBlank() -> ValidationException.EmailBlank()
                email.length > validationConfig.emailMaxLength ->
                    ValidationException.EmailTooLong(validationConfig.emailMaxLength)
                !EMAIL_REGEX.matches(email) -> ValidationException.InvalidEmailFormat(email)
                else -> return
            }
        throw exception
    }

    fun validateAuthHash(authHash: String) {
        val exception =
            when {
                authHash.isBlank() ->
                    ValidationException.PasswordTooShort(validationConfig.passwordMinLength)

                authHash.length < validationConfig.passwordMinLength ->
                    ValidationException.PasswordTooShort(validationConfig.passwordMinLength)

                authHash.length > validationConfig.passwordMaxLength ->
                    ValidationException.PasswordTooLong(validationConfig.passwordMaxLength)

                else -> return
            }
        throw exception
    }

    private fun emailFieldError(email: String): FieldError? =
        when {
            email.isBlank() ->
                FieldError(
                    "email",
                    ErrorCodes.Validation.EMAIL_BLANK,
                    "Email is required",
                )

            email.length > validationConfig.emailMaxLength ->
                FieldError(
                    "email",
                    ErrorCodes.Validation.EMAIL_TOO_LONG,
                    "Max ${validationConfig.emailMaxLength} characters",
                )

            !EMAIL_REGEX.matches(email) ->
                FieldError(
                    "email",
                    ErrorCodes.Validation.INVALID_EMAIL_FORMAT,
                    "Invalid format",
                )

            else -> null
        }

    private fun authHashFieldError(authHash: String): FieldError? =
        when {
            authHash.isBlank() ->
                FieldError(
                    "authHash",
                    ErrorCodes.Validation.PASSWORD_TOO_SHORT,
                    "Auth hash is required",
                )

            authHash.length < validationConfig.passwordMinLength ->
                FieldError(
                    "authHash",
                    ErrorCodes.Validation.PASSWORD_TOO_SHORT,
                    "Min ${validationConfig.passwordMinLength} characters",
                )

            authHash.length > validationConfig.passwordMaxLength ->
                FieldError(
                    "authHash",
                    ErrorCodes.Validation.PASSWORD_TOO_LONG,
                    "Max ${validationConfig.passwordMaxLength} characters",
                )

            else -> null
        }

    private fun deviceInfoFieldError(deviceInfo: String?): FieldError? =
        if (deviceInfo != null && deviceInfo.length > validationConfig.deviceInfoMaxLength) {
            FieldError(
                "deviceInfo",
                ErrorCodes.Validation.DEVICE_INFO_TOO_LONG,
                "Max ${validationConfig.deviceInfoMaxLength} characters",
            )
        } else {
            null
        }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
