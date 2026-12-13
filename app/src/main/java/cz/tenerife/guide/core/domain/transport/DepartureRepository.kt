package cz.tenerife.guide.core.domain.transport

import cz.tenerife.guide.core.model.transport.DataSourceMode
import cz.tenerife.guide.core.model.transport.Departure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.ZonedDateTime

/**
 * Clean abstraction for departure feeds.
 */
interface DepartureRepository {
    val dataSourceMode: DataSourceMode

    fun observeDataSourceMode(): Flow<DataSourceMode> = flowOf(dataSourceMode)
    fun observeLastUpdated(): Flow<ZonedDateTime?> = flowOf(null)
    fun observeLastLiveUpdated(): Flow<ZonedDateTime?> = flowOf(null)

    fun observeDepartures(stationId: String): Flow<List<Departure>>
    suspend fun refreshDepartures(stationId: String)
    suspend fun getDepartureById(stationId: String, departureId: String): Departure?
}
