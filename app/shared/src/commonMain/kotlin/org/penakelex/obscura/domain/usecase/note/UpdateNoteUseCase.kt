package org.penakelex.obscura.domain.usecase.note

import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.exception.ValidationException
import org.penakelex.obscura.domain.model.common.CipherType
import org.penakelex.obscura.domain.repository.NoteRepository
import org.penakelex.obscura.domain.validation.InputValidator
import org.penakelex.obscura.domain.validation.ValidationFields

class UpdateNoteUseCase(
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(
        id: String,
        content: String,
        cipherType: CipherType,
    ) {
        if (id.isBlank()) {
            throw ObscuraDomainException.BlankIdentifierException(ValidationFields.NOTE_ID)
        }

        val error = InputValidator.validateNoteContent(content)

        if (error != null) {
            throw ValidationException(listOf(error))
        }

        noteRepository.update(id, content, cipherType)
    }
}
