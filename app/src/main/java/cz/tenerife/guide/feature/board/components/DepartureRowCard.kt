package cz.tenerife.guide.feature.board.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.model.transport.DelayStatus
import cz.tenerife.guide.core.model.transport.Departure
import cz.tenerife.guide.core.time.SystemCanaryClock
import cz.tenerife.guide.core.ui.components.DelayStatusBadge
import cz.tenerife.guide.core.ui.components.DepartureTagsRow
import cz.tenerife.guide.core.ui.components.LineNumberBadge
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.formatCountdownLocalized
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme
import java.time.ZonedDateTime

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DepartureRowCard(
    departure: Departure,
    currentCanaryTime: ZonedDateTime,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLongClickLine: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    val scheduledFormatted = departure.scheduledDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val estimatedFormatted = departure.estimatedDeparture.format(SystemCanaryClock.TIME_FORMATTER)
    val minutesUntil = departure.minutesUntilDeparture(currentCanaryTime)
    val countdownText = SystemCanaryClock.formatCountdownLocalized(minutesUntil, language)
    val countdownColor = when (departure.delayStatus) {
        DelayStatus.ON_TIME -> if (minutesUntil <= 5L) colors.accentAmber else colors.statusOnTime
        DelayStatus.SLIGHT_DELAY -> colors.statusSlightDelay
        DelayStatus.MAJOR_DELAY -> colors.statusMajorDelay
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClickLine ?: onToggleFavorite
            ),
        color = colors.boardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = onClick,
                            onLongClick = onLongClickLine ?: onToggleFavorite
                        )
                ) {
                    LineNumberBadge(
                        lineNumber = departure.lineNumber,
                        colorHex = departure.lineColorHex
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = scheduledFormatted,
                        style = BoardMonoStyles.departureTime,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (departure.isLiveTracked && departure.delayMinutes > 0) {
                        Text(
                            text = tr("oček. $estimatedFormatted", "est. $estimatedFormatted"),
                            style = BoardMonoStyles.platformNumber,
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = countdownText,
                        style = BoardMonoStyles.countdown,
                        color = countdownColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = departure.destination,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                softWrap = true,
                maxLines = Int.MAX_VALUE,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlatformPill(label = localizeTransportText(departure.platformLabel, language))
                    DelayStatusBadge(
                        delayMinutes = departure.delayMinutes,
                        isLiveTracked = departure.isLiveTracked
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (departure.isFavorite) {
                            Icons.Filled.Star
                        } else {
                            Icons.Outlined.StarOutline
                        },
                        contentDescription = if (departure.isFavorite) {
                            tr("Odebrat linku z oblíbených", "Remove line from favorites")
                        } else {
                            tr("Přidat linku do oblíbených", "Add line to favorites")
                        },
                        tint = if (departure.isFavorite) colors.accentAmber else colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (departure.tags.isNotEmpty() || departure.operatorNote != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DepartureTagsRow(tags = departure.tags)
                    departure.operatorNote?.let { note ->
                        Text(
                            text = localizeTransportText(note, language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformPill(
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    Text(
        text = label,
        style = BoardMonoStyles.platformNumber,
        color = colors.textPrimary,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.boardSurfaceElevated)
            .border(1.dp, colors.boardBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
