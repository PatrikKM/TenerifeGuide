package cz.tenerife.guide.feature.help

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.tenerife.guide.core.location.TenerifeLocationHelper
import cz.tenerife.guide.core.ui.components.AppTopBarBackButton
import cz.tenerife.guide.core.ui.components.AppTopBarBrandIcon
import cz.tenerife.guide.core.ui.components.AppTopBarStandardActions
import cz.tenerife.guide.core.ui.components.BuyMeACoffeeButton
import cz.tenerife.guide.core.ui.components.DemoModeBanner
import cz.tenerife.guide.core.ui.i18n.AppLanguage
import cz.tenerife.guide.core.ui.i18n.LocalAppLanguage
import cz.tenerife.guide.core.ui.i18n.tr
import cz.tenerife.guide.core.ui.theme.TenerifeGuideTheme

/**
 * Visible in-app README & documentation screen opened via the `?` or App Emblem button on any TopBar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadmeScreen(
    favoriteCount: Int,
    language: AppLanguage = LocalAppLanguage.current,
    onToggleLanguage: () -> Unit,
    demoModeEnabled: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onOpenFavorites: () -> Unit,
    onBackClick: () -> Unit,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TenerifeGuideTheme.colors
    val context = LocalContext.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.boardBackground),
        containerColor = colors.boardBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppTopBarBrandIcon(onClick = {})
                            Column {
                                Text(
                                    text = tr("README · Průvodce", "README · User Guide"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = tr("Tenerife Průvodce v1.4.0", "Tenerife Guide v1.4.0"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentAmber
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        AppTopBarBackButton(
                            onClick = onBackClick,
                            tint = colors.textPrimary
                        )
                    },
                    actions = {
                        AppTopBarStandardActions(
                            language = language,
                            favoriteCount = favoriteCount,
                            onToggleLanguage = onToggleLanguage,
                            onOpenFavorites = onOpenFavorites,
                            onOpenHelp = {},
                            onRequestExit = onRequestExit
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.boardSurface,
                        titleContentColor = colors.textPrimary
                    )
                )
                HorizontalDivider(
                    color = colors.boardDivider,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "readme_overview") {
                ReadmeSectionCard(
                    icon = Icons.Outlined.Info,
                    title = tr("Co aplikace umí (100% bez API)", "What the app offers (100% Zero-API)"),
                    body = tr(
                        "Tenerife Průvodce spojuje jízdní řády TITSA a turistické trasy (Anaga, Teide, Teno, Los Gigantes) bez jakýchkoli placených API, reklam nebo účtů.\n" +
                            "• Odjezdy: Živé i offline GTFS odjezdy a nezávislé hledání linek/zastávek po celém ostrově.\n" +
                            "• Od–Do: Vyhledávač přímých i přestupních tras (včetně menších zastávek jako Punta del Hidalgo).\n" +
                            "• Linky: Schéma ostrova (hlavní uzly T + důležité cíle) a detailní trasa každé linky na celou obrazovku.\n" +
                            "• Treky: 46 tras (23 Anaga, 12 Teno, 7 Los Gigantes, 4 Teide) s offline GPX soubory, upozorněním na permit (PRA-72 / PRA-18 / MASCA-GORGE) a navigací.",
                        "Tenerife Guide unifies TITSA bus timetables and Tenerife hiking trails (Anaga, Teide, Teno, Los Gigantes) with zero paid APIs, zero ads, and no accounts.\n" +
                            "• Departures: Live + offline GTFS departure board with island-wide stop/line search.\n" +
                            "• From–To: Direct and multi-transfer bus planner across small stops and hubs.\n" +
                            "• Lines: Interactive island schematic and fullscreen route diagrams.\n" +
                            "• Treks: 46 trails (23 Anaga, 12 Teno, 7 Los Gigantes, 4 Teide) with bundled offline GPX tracks, permit warnings (PRA-72 / PRA-18 / MASCA-GORGE), and navigation."
                    )
                )
            }

            item(key = "readme_titsa_vpn_demo") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.accentAmber.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Public,
                                contentDescription = null,
                                tint = colors.accentAmber
                            )
                            Text(
                                text = tr(
                                    "TITSA mimo Tenerife: VPN & Demo režim",
                                    "TITSA Outside Tenerife: VPN & Demo Mode"
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = tr(
                                "Oficiální servery TITSA mohou mimo Tenerife / Španělsko blokovat přímé stahování dat nebo online odpočty. Pokud jste doma mimo ostrov:\n" +
                                    "1) Použijte VPN (lokace Španělsko) a stáhněte GTFS jízdní řády v Nastavení, nebo\n" +
                                    "2) Zapněte níže Ukázkový Demo režim — okamžitě uvidíte ukázkové spoje i simulovanou polohu v Santa Cruz de Tenerife.",
                                "Official TITSA servers may geo-block GTFS downloads or live countdowns outside Tenerife / Spain. While away from the island:\n" +
                                    "1) Connect via VPN (Spain) and download GTFS timetables in Settings, or\n" +
                                    "2) Enable Showcase Demo Mode below for sample bus schedules and a simulated Santa Cruz location."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        DemoModeBanner(
                            demoModeEnabled = demoModeEnabled,
                            onToggleDemoMode = onToggleDemoMode
                        )
                    }
                }
            }

            item(key = "readme_mapy_com") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Map,
                                contentDescription = null,
                                tint = colors.accentAmber
                            )
                            Text(
                                text = tr(
                                    "Turistika & Mapy.com (nutné stažení)",
                                    "Hiking Navigation & Mapy.com (download required)"
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = tr(
                                "Navigace v sekci Treky i volba ‚Trasa z místa mé polohy‘ otevírají oficiální turistickou mapu přes Mapy.com bez placených API. Pro plnou offline mapu Kanárských ostrovů a spolehlivé vedení v horách je nutné mít staženou bezplatnou aplikaci Mapy.com.",
                                "Trail guidance and 'Route from my location' open official outdoor routes in Mapy.com without paid APIs. For reliable offline Canary Islands mountain maps, please download the free Mapy.com app."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse(TenerifeLocationHelper.MAPY_COM_PLAY_STORE_URL)
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr("Stáhnout Mapy.com (Google Play)", "Download Mapy.com (Google Play)"))
                        }
                    }
                }
            }

            item(key = "readme_controls") {
                ReadmeSectionCard(
                    icon = Icons.Outlined.TouchApp,
                    title = tr("Ovládání: Prostý seznam, Oblíbené & Zpět", "Controls: Plain Lists, Favorites & Back"),
                    body = tr(
                        "• Dlouhý stisk prstu na jakékoli stanici nebo čísle linky otevře kontextové menu (Oblíbené, Přejít na odjezdy, Plánovat Od–Do).\n" +
                            "• Seznamy oblíbených a hlavních stanic jsou prosté seznamy (krátké klepnutí nepřepíná).\n" +
                            "• Ikona ★ nahoře otevře Oblíbené ze kterékoli obrazovky.\n" +
                            "• Tlačítko Zpět (←) se vrací historií obrazovek a nikdy neukončí aplikaci. Pro korektní ukončení slouží ikona ⏻.",
                        "• Long-press any station or line number to open its context menu (Favorites, Departures, Plan From–To).\n" +
                            "• Favorites & main station directories are plain lists (short tap will not navigate).\n" +
                            "• The top ★ icon opens Favorites from any screen.\n" +
                            "• The Back button (←) walks screen/tab history and never exits the app. Use the ⏻ button to exit cleanly."
                    )
                )
            }

            item(key = "readme_weather") {
                ReadmeSectionCard(
                    icon = Icons.Outlined.WbSunny,
                    title = tr("Počasí u přestupních stanic (T)", "Weather on (T) Transfer Hubs"),
                    body = tr(
                        "U každé přestupní stanice (T) se zobrazuje ikonka počasí a teplota. Základem je okamžitý offline model podle nadmořské výšky, denní doby a mikroklimatu Tenerife (sever/jih/Teide) doplněný volitelným bezklíčovým textovým dotazem.",
                        "Every (T) transfer hub displays weather condition icons and temperature (°C) from an instant offline Tenerife altitude & microclimate estimator, optionally enriched without API keys."
                    )
                )
            }

            item(key = "readme_license") {
                ReadmeSectionCard(
                    icon = Icons.Outlined.Info,
                    title = tr("Licence (MIT)", "License (MIT)"),
                    body = tr(
                        "© 2026 Patrik Mohler · Zdrojový kód aplikace Tenerife Průvodce je uvolněn pod svobodnou licencí MIT (viz soubor LICENSE v GitHub repozitáři).",
                        "© 2026 Patrik Mohler · Tenerife Guide source code is released under the MIT License (see LICENSE in the GitHub repository)."
                    )
                )
            }

            item(key = "readme_support") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.boardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.boardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = tr("Podpora projektu", "Support the project"),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = tr(
                                "Pokud vám průvodce pomohl při cestách po Tenerife, můžete autora podpořit kávou:",
                                "If this guide helped you explore Tenerife, you can buy the author a coffee:"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        BuyMeACoffeeButton()
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadmeSectionCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val colors = TenerifeGuideTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.boardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.boardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentAmber
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}
