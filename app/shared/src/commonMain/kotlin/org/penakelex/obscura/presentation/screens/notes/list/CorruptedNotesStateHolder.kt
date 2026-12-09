package org.penakelex.obscura.presentation.screens.notes.list

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CorruptedBannerVisibility {
    VISIBLE,
    MINIMIZED,
    DISMISSED,
}

class CorruptedNotesStateHolder {
    private val _visibility = MutableStateFlow(CorruptedBannerVisibility.VISIBLE)
    val visibility: StateFlow<CorruptedBannerVisibility> = _visibility.asStateFlow()

    var lastNotifiedIds: Set<String> = emptySet()

    fun setVisibility(visibility: CorruptedBannerVisibility) {
        _visibility.value = visibility
    }
}
