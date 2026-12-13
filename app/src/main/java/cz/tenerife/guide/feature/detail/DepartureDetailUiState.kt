package cz.tenerife.guide.feature.detail

import cz.tenerife.guide.core.model.transport.DepartureDetail
import java.time.ZonedDateTime

sealed interface DepartureDetailUiState {
    data object Loading : DepartureDetailUiState

    data class Success(
        val detail: DepartureDetail,
        val currentCanaryTime: ZonedDateTime
    ) : DepartureDetailUiState

    data class Empty(
        val message: String
    ) : DepartureDetailUiState

    data class Error(
        val message: String
    ) : DepartureDetailUiState
}
