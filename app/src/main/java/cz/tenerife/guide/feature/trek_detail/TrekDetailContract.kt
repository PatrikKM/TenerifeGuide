package cz.tenerife.guide.feature.trek_detail

import cz.tenerife.guide.core.model.treks.Trek

sealed interface TrekDetailUiState {
    data object Loading : TrekDetailUiState

    data class Success(
        val trek: Trek,
        val isFavorite: Boolean,
        val autoNavigate: Boolean,
        val mapyUrl: String,
        val demoModeEnabled: Boolean = false
    ) : TrekDetailUiState

    data class Error(val message: String) : TrekDetailUiState
}

sealed interface TrekDetailUiEvent {
    data object NavigateBack : TrekDetailUiEvent
    data object ToggleFavorite : TrekDetailUiEvent
    data class SetAutoNavigate(val enabled: Boolean) : TrekDetailUiEvent
    data object OpenInMapyCom : TrekDetailUiEvent
    data object CopyMapyUrl : TrekDetailUiEvent
    data class OpenTitsaLine(val lineNumber: String) : TrekDetailUiEvent
    data object DeleteCustomTrek : TrekDetailUiEvent
}

sealed interface TrekDetailUiEffect {
    data object NavigateBack : TrekDetailUiEffect
    data class OpenExternalUrl(val url: String) : TrekDetailUiEffect
    data class CopyUrlToClipboard(val url: String) : TrekDetailUiEffect
    data class NavigateToTitsaLine(val lineNumber: String) : TrekDetailUiEffect
    data class CustomTrekDeleted(val trekName: String) : TrekDetailUiEffect
    data class CustomTrekDeleteError(val message: String) : TrekDetailUiEffect
}
