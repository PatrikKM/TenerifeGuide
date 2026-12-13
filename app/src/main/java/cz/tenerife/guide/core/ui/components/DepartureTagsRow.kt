package cz.tenerife.guide.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.model.transport.DepartureTag
import cz.tenerife.guide.core.model.transport.TagCategory
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.localizeTransportText
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme

/**
 * Modular tag container using [FlowRow] so additional trip attributes (Express, accessibility,
 * tariff zones, operator alerts) wrap cleanly without breaking row or header layouts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DepartureTagsRow(
    tags: List<DepartureTag>,
    modifier: Modifier = Modifier
) {
    if (tags.isEmpty()) return

    val colors = TenerifeGuideTheme.colors
    val language = LocalAppLanguage.current
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { tag ->
            val (fg, bg, border) = when (tag.category) {
                TagCategory.SERVICE_TYPE -> Triple(
                    colors.accentAmber,
                    colors.accentAmberContainer,
                    colors.accentAmber.copy(alpha = 0.4f)
                )
                TagCategory.ACCESSIBILITY -> Triple(
                    colors.modeSimulation,
                    colors.modeSimulationContainer,
                    colors.modeSimulation.copy(alpha = 0.4f)
                )
                TagCategory.OPERATOR_NOTE -> Triple(
                    colors.statusSlightDelay,
                    colors.statusSlightDelayContainer,
                    colors.statusSlightDelay.copy(alpha = 0.4f)
                )
                TagCategory.TARIFF_ZONE,
                TagCategory.CUSTOM -> Triple(
                    colors.textSecondary,
                    colors.boardSurfaceElevated,
                    colors.boardBorder
                )
            }

            Text(
                text = localizeTransportText(tag.label, language),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(5.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
    }
}
