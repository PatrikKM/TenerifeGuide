package cz.tenerife.guide.feature.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import cz.tenerife.guide.core.model.transport.DelayStatus
import cz.tenerife.guide.core.model.transport.DepartureDetail
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.core.ui.components.DelayStatusBadge
import cz.tenerife.guide.core.ui.components.DepartureTagsRow
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.formatCountdownLocalized
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.localizedLabel
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import java.time.ZonedDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailHeaderCard(
    detail: DepartureDetail,
    currentCanaryTime: ZonedDateTime,
    modifier: Modifier = Modifier,
    onReverseDirectionClick: (() -> Unit)? = null,
    headerActions: @Composable RowScope.() -> Unit = {}
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val departure = detail.departure
    val scheduledText = detail.activeScheduledDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val estimatedText = detail.activeEstimatedDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val minutesUntil = detail.minutesUntilActiveDeparture(currentCanaryTime)
    val countdownText = SystemCanaryClock.formatCountdownLocalized(minutesUntil, language)
    val platformZone = detail.station.resolvePlatformZone(departure.platform)

    val countdownColor = when (detail.activeDelayStatus) {
        DelayStatus.ON_TIME -> if (minutesUntil <= 5L) colors.accentAmber else colors.statusOnTime
        DelayStatus.SLIGHT_DELAY -> colors.statusSlightDelay
        DelayStatus.MAJOR_DELAY -> colors.statusMajorDelay
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LineNumberBadge(
                    lineNumber = departure.lineNumber,
                    colorHex = departure.lineColorHex,
                    large = true
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = departure.lineType.localizedLabel(language) +
                            (departure.tariffZone?.let { " · ${localizeTransportText(it, language)}" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    val activeBadge = when {
                        detail.activeDayNote != null -> localizeTransportText(detail.activeDayNote, language) to (colors.modeSimulation to colors.modeSimulationContainer)
                        detail.isLastTripOfDay && detail.isShowingOriginalTrip ->
                            tr("Poslední dnešní spoj", "Last trip today") to (colors.statusSlightDelay to colors.statusSlightDelayContainer)
                        else -> null
                    }
                    activeBadge?.let { (label, badgeColors) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColors.first,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(badgeColors.second)
                                .border(1.dp, badgeColors.first.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    headerActions()
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = departure.originStationName,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textSecondary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                Text(
                    text = "→ ${detail.activeDestination}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
                if (onReverseDirectionClick != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onReverseDirectionClick,
                        border = BorderStroke(1.dp, colors.accentAmber),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            tint = colors.accentAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr(
                                "Obrácený směr (${detail.activeDestination} → ${departure.originStationName})",
                                "Reverse direction (${detail.activeDestination} → ${departure.originStationName})"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentAmber
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.boardDivider)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBlock(
                    label = tr("PLÁNOVANÝ ODJEZD", "SCHEDULED"),
                    value = scheduledText
                )
                MetricBlock(
                    label = if (detail.activeIsLiveTracked) {
                        tr("ŽIVĚ PŘEDPOKLÁDANÝ", "LIVE ESTIMATE")
                    } else {
                        tr("DÁLE DLE ŘÁDU", "TIMETABLE")
                    },
                    value = estimatedText,
                    valueColor = if (detail.activeIsLiveTracked && detail.activeDelayMinutes > 0) {
                        countdownColor
                    } else {
                        colors.textPrimary
                    }
                )
                MetricBlock(
                    label = tr("ODPOČET", "COUNTDOWN"),
                    value = countdownText,
                    valueColor = countdownColor
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoBox(
                    label = tr("NÁSTUPIŠTĚ", "PLATFORM"),
                    value = buildString {
                        append(localizeTransportText(detail.activePlatformLabel, language))
                        if (platformZone != null) {
                            append(" (${localizeTransportText(platformZone, language)})")
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                InfoBox(
                    label = tr("DOBA JÍZDY", "DURATION"),
                    value = "${detail.activeTravelDurationMinutes} min",
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                DelayStatusBadge(
                    delayMinutes = detail.activeDelayMinutes,
                    isLiveTracked = detail.activeIsLiveTracked,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }

            if (departure.tags.isNotEmpty() || departure.operatorNote != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DepartureTagsRow(tags = departure.tags)
                    departure.operatorNote?.let { note ->
                        Text(
                            text = localizeTransportText(note, language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TenerifeGuideTheme.colors.textPrimary,
    alignEnd: Boolean = false
) {
    val colors = TenerifeGuideTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.departureTimeLarge,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun InfoBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.boardSurfaceElevated)
            .border(1.dp, colors.boardBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = BoardMonoStyles.platformNumber,
            color = colors.textPrimary
        )
    }
}
