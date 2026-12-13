package cz.tenerife.guide.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.model.transport.DelayStatus
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizedLabel
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.BoardMonoStyles
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme

@Composable
fun DelayStatusBadge(
    delayMinutes: Int,
    modifier: Modifier = Modifier,
    isLiveTracked: Boolean = true
) {
    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    if (!isLiveTracked) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(6.dp))
                .background(colors.boardSurfaceElevated)
                .border(1.dp, colors.boardBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Jízdní řád", "Scheduled"),
                style = BoardMonoStyles.platformNumber,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
        return
    }

    val status = DelayStatus.fromMinutes(delayMinutes)
    val (foreground, background) = when (status) {
        DelayStatus.ON_TIME -> colors.statusOnTime to colors.statusOnTimeContainer
        DelayStatus.SLIGHT_DELAY -> colors.statusSlightDelay to colors.statusSlightDelayContainer
        DelayStatus.MAJOR_DELAY -> colors.statusMajorDelay to colors.statusMajorDelayContainer
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .border(1.dp, foreground.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(foreground)
        )
        Text(
            text = status.localizedLabel(delayMinutes, language),
            style = BoardMonoStyles.platformNumber,
            color = foreground,
            maxLines = 1
        )
    }
}
