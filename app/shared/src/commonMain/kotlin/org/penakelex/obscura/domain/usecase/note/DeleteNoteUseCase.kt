package org.penakelex.obscura.domain.usecase.note

import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.repository.NoteRepository
import org.penakelex.obscura.domain.validation.ValidationFields

class DeleteNoteUseCase(
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(id: String) {
        if (id.isBlank()) {
            throw ObscuraDomainException.BlankIdentifierException(ValidationFields.NOTE_ID)
        }

        noteRepository.delete(id)
    }
}
