package org.penakelex.obscura.domain.usecase.note

import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.repository.NoteRepository
import org.penakelex.obscura.domain.validation.ValidationFields

class RestoreNoteUseCase(
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(id: String) {
        if (id.isBlank()) {
            throw ObscuraDomainException.BlankIdentifierException(ValidationFields.NOTE_ID)
        }

        noteRepository.restore(id)
    }
}
