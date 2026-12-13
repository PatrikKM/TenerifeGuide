package cz.tenerife.guide.core.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalSelectLanguage
import cz.tenerife.guide.core.ui.i18n.tr

const val BUY_ME_A_COFFEE_URL = "https://buymeacoffee.com/patrikmohler"

/**
 * Clickable miniature Tenerife Guide app emblem opening the visible in-app README screen.
 */
@Composable
fun AppTopBarBrandIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAmber = Color(0xFFF59E0B)
    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(0xFF1B5E3A))
            .border(1.5.dp, activeAmber, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Landscape,
            contentDescription = tr("Nápověda aplikace", "App help"),
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Dual-flag bilingual language selector displaying BOTH `🇨🇿` and `🇬🇧` side-by-side at all times.
 */
@Composable
fun AppTopBarLanguageButton(
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectLanguage = LocalSelectLanguage.current
    val activeBorder = Color(0xFFF59E0B)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLanguage.entries.forEach { option ->
            val selected = language == option
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (selected) activeBorder.copy(alpha = 0.22f) else Color.Transparent
                    )
                    .then(
                        if (selected) {
                            Modifier.border(1.5.dp, activeBorder, RoundedCornerShape(6.dp))
                        } else {
                            Modifier
                        }
                    )
                    .clickable {
                        if (selectLanguage != null) {
                            selectLanguage(option)
                        } else if (language != option) {
                            onClick()
                        }
                    }
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.flag,
                    fontSize = 15.sp,
                    modifier = Modifier.alpha(if (selected) 1f else 0.55f)
                )
            }
        }
    }
}

/**
 * TopAppBar Help (`?`) button opening the visible in-app README & documentation screen.
 */
@Composable
fun AppTopBarHelpButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(34.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
            contentDescription = tr("README / Nápověda", "README / Help"),
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Shared TopAppBar Back button displayed across app screens.
 */
@Composable
fun AppTopBarBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = tr("Zpět", "Back"),
            tint = tint
        )
    }
}

/**
 * Permanently visible TopAppBar Favorites (`★`) button with live favorites counter badge.
 */
@Composable
fun AppTopBarFavoritesButton(
    favoriteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    val activeTint = Color(0xFFF59E0B)
    IconButton(
        onClick = onClick,
        modifier = modifier.size(34.dp)
    ) {
        BadgedBox(
            badge = {
                if (favoriteCount > 0) {
                    Badge(
                        containerColor = activeTint,
                        contentColor = Color(0xFF1A1404)
                    ) {
                        Text(
                            text = if (favoriteCount > 99) "99+" else favoriteCount.toString(),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = tr("Oblíbené", "Favorites"),
                tint = if (isActive || favoriteCount > 0) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Shared TopAppBar Exit button triggering clean application termination confirmation.
 */
@Composable
fun AppTopBarExitButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(34.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.PowerSettingsNew,
            contentDescription = tr("Ukončit aplikaci", "Exit app"),
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

/**
 * Compact banner explaining TITSA geo-restriction outside Tenerife with a quick Demo Mode toggle.
 */
@Composable
fun DemoModeBanner(
    demoModeEnabled: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = Color(0xFFF59E0B)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (demoModeEnabled) {
            activeColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (demoModeEnabled) activeColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Science,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (demoModeEnabled) {
                        tr("Ukázkový Demo režim aktivní", "Showcase Demo Mode active")
                    } else {
                        tr("Jste mimo Tenerife?", "Are you outside Tenerife?")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (demoModeEnabled) {
                        tr(
                            "Používají se ukázkové odjezdy a simulovaná poloha v Santa Cruz.",
                            "Showing sample departures and simulated location in Santa Cruz."
                        )
                    } else {
                        tr(
                            "Web TITSA může mimo ostrov blokovat dotazy — použijte VPN (Španělsko) nebo zapněte Demo režim.",
                            "TITSA may geo-block requests outside Tenerife — use a Spain VPN or turn on Demo Mode."
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = demoModeEnabled,
                onCheckedChange = onToggleDemoMode
            )
        }
    }
}

/**
 * Prominent Buy Me a Coffee support button opening `https://buymeacoffee.com/patrikmohler`.
 */
@Composable
fun BuyMeACoffeeButton(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coffeeBg = Color(0xFFFFDD00)
    val coffeeContent = Color(0xFF1A1404)

    Button(
        onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BUY_ME_A_COFFEE_URL)))
            }
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = coffeeBg,
            contentColor = coffeeContent
        )
    ) {
        Icon(
            imageVector = Icons.Outlined.LocalCafe,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = tr(
                "Podpořit autora · Buy Me a Coffee ☕",
                "Support the author · Buy Me a Coffee ☕"
            ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Compact header button opening README (`?` + App Icon helper) for any standard TopAppBar.
 */
@Composable
fun AppTopBarStandardActions(
    language: AppLanguage,
    favoriteCount: Int,
    onToggleLanguage: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenHelp: () -> Unit,
    onRequestExit: () -> Unit,
    favoritesActive: Boolean = false
) {
    AppTopBarLanguageButton(
        language = language,
        onClick = onToggleLanguage
    )
    AppTopBarFavoritesButton(
        favoriteCount = favoriteCount,
        isActive = favoritesActive,
        onClick = onOpenFavorites
    )
    AppTopBarHelpButton(onClick = onOpenHelp)
    AppTopBarExitButton(onClick = onRequestExit)
}

/**
 * Confirmation dialog for cleanly shutting down the application (`finishAffinity()`).
 */
@Composable
fun ExitAppConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmExit: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("Ukončit aplikaci", "Exit application"),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = tr(
                    "Chcete korektně ukončit aplikaci Tenerife Průvodce?",
                    "Do you want to cleanly exit Tenerife Guide?"
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmExit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(tr("Ukončit", "Exit"))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(tr("Zrušit", "Cancel"))
            }
        }
    )
}
