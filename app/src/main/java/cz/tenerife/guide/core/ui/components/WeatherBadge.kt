package cz.tenerife.guide.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.data.transport.weather.StationWeatherInfo
import cz.tenerife.guide.core.data.transport.weather.WeatherCondition
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage

/**
 * Semantic Material vector icon representing the weather condition for `(T)` transfer hubs.
 */
@Composable
fun WeatherConditionIcon(
    condition: WeatherCondition,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    val (icon: ImageVector, tint: Color) = when (condition) {
        WeatherCondition.CLEAR -> Icons.Rounded.WbSunny to Color(0xFFF59E0B)
        WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama to Color(0xFFFBBF24)
        WeatherCondition.CLOUDY -> Icons.Rounded.Cloud to Color(0xFF94A3B8)
        WeatherCondition.RAIN -> Icons.Rounded.WaterDrop to Color(0xFF38BDF8)
        WeatherCondition.SNOW -> Icons.Rounded.AcUnit to Color(0xFF7DD3FC)
        WeatherCondition.STORM -> Icons.Rounded.Thunderstorm to Color(0xFFA78BFA)
        WeatherCondition.FOG -> Icons.Rounded.CloudQueue to Color(0xFFCBD5E1)
    }

    Icon(
        imageVector = icon,
        contentDescription = condition.localizedLabel(LocalAppLanguage.current),
        tint = tint,
        modifier = modifier.size(size)
    )
}

/**
 * Compact or detailed pill showing weather condition icon + temperature (`°C`) for a `(T)` station.
 */
@Composable
fun StationWeatherBadge(
    weather: StationWeatherInfo,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    showConditionText: Boolean = false
) {
    val accent = when (weather.condition) {
        WeatherCondition.CLEAR -> Color(0xFFF59E0B)
        WeatherCondition.PARTLY_CLOUDY -> Color(0xFFFBBF24)
        WeatherCondition.CLOUDY -> Color(0xFF94A3B8)
        WeatherCondition.RAIN -> Color(0xFF38BDF8)
        WeatherCondition.SNOW -> Color(0xFF7DD3FC)
        WeatherCondition.STORM -> Color(0xFFA78BFA)
        WeatherCondition.FOG -> Color(0xFFCBD5E1)
    }

    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            WeatherConditionIcon(
                condition = weather.condition,
                size = if (compact) 13.dp else 15.dp
            )
            Spacer(modifier = Modifier.width(4.dp))
            val text = if (showConditionText) {
                "${weather.temperatureCelsius}°C · ${weather.condition.localizedLabel(LocalAppLanguage.current)}"
            } else {
                "${weather.temperatureCelsius}°C"
            }
            Text(
                text = text,
                style = if (compact) {
                    MaterialTheme.typography.labelSmall
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
