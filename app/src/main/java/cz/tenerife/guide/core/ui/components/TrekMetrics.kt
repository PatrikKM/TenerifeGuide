package cz.tenerife.guide.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.domain.treks.DurationFormatter
import cz.tenerife.guide.core.model.treks.RouteType
import cz.tenerife.guide.core.model.treks.Trek

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrekMetricsRow(
    trek: Trek,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MetricItem(
            icon = Icons.Rounded.Route,
            label = formatDistanceKm(trek.distanceKm)
        )
        MetricItem(
            icon = Icons.Rounded.Landscape,
            label = "+${trek.elevationGainM} m"
        )
        MetricItem(
            icon = Icons.Rounded.Schedule,
            label = DurationFormatter.format(trek.estimatedDurationMinutes)
        )
        MetricItem(
            icon = if (trek.routeType == RouteType.LOOP) Icons.Rounded.Loop else Icons.AutoMirrored.Rounded.TrendingFlat,
            label = trek.routeType.czechLabel()
        )
    }
}

@Composable
private fun MetricItem(
    icon: ImageVector,
    label: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
