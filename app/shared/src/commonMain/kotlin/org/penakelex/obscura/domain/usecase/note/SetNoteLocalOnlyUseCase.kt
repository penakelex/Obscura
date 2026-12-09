package org.penakelex.obscura.domain.usecase.note

import org.penakelex.obscura.domain.exception.AuthException
import org.penakelex.obscura.domain.repository.AuthRepository
import org.penakelex.obscura.domain.repository.NoteRepository

class SetNoteLocalOnlyUseCase(
    private val noteRepository: NoteRepository,
    private val authRepository: AuthRepository,
) {
    suspend fun makeLocal(noteId: String): String {
        if (!authRepository.isLoggedIn()) {
            throw AuthException.SessionNotFound()
        }

        return noteRepository.convertToLocal(noteId)
    }

    suspend fun makeSynced(noteId: String) {
        if (!authRepository.isLoggedIn()) {
            throw AuthException.SessionNotFound()
        }

        noteRepository.convertToSynced(noteId)
    }
}
