package org.penakelex.obscura.domain.usecase.note

import org.penakelex.obscura.domain.exception.ObscuraDomainException
import org.penakelex.obscura.domain.model.note.Note
import org.penakelex.obscura.domain.repository.NoteRepository
import org.penakelex.obscura.domain.validation.ValidationFields

class GetNoteUseCase(
    private val noteRepository: NoteRepository,
) {
    suspend operator fun invoke(id: String): Note {
        if (id.isBlank()) {
            throw ObscuraDomainException.BlankIdentifierException(ValidationFields.NOTE_ID)
        }

        return noteRepository.getById(id)
    }
}
