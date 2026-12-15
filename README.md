# Tenerife Guide · Tenerife Průvodce

**[🇬🇧 English](#english-version)** · **[🇨🇿 Čeština](#česká-verze)**

> **Offline-first Android app combining TITSA buses & 63 Tenerife hiking trails (Anaga, Teno, Teide, Los Gigantes, Santa Cruz & North, South & El Médano) — 100% zero paid APIs, no ads, no accounts, and no Google Play Services required.**

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-patrikmohler-FFDD00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=black)](https://buymeacoffee.com/patrikmohler)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg?style=for-the-badge)](LICENSE)

---

## English Version

### Key Features

- **100% Bilingual UI (🇨🇿 Czech / 🇬🇧 English)**: Both flags (`🇨🇿` and `🇬🇧`) are visible side-by-side on the top bar of every screen (and in Settings) for instant one-tap language switching across UI, GTFS statuses, corridor labels, and all **63 hiking trails**.
- **TITSA Island & City Bus Network**:
  - **Departures Board**: Live & offline GTFS departures, add custom GTFS stations, independent Tenerife-wide search across all lines (e.g. `110`, `076`, `077`, `355`, `945`) and smaller stops.
  - **From–To Transfer Planner**: Offline direct & multi-transfer route finder between any two island stops, plus a standalone **3 nearest stops from my location** option opening zero-API walking routes in **Mapy.com** or **Google Maps**.
  - **Interactive Island Diagram & Lines List**: Pinch-to-zoom schematic of `(T)` transfer hubs and key destinations, fullscreen island diagram, and per-line fullscreen route maps with every intermediate stop.
  - **Outside Tenerife? (VPN & Demo Mode)**: TITSA servers often geo-block queries from IP addresses outside Tenerife/Spain. The app explains this clearly and provides one-tap **Demo Mode** (sample departures + simulated Santa Cruz de Tenerife origin) or recommends a **Spain VPN** to sync live/GTFS data.
  - **Offline Weather on `(T)` Hubs**: Temperature and weather condition badges computed locally from a Tenerife altitude and microclimate model with zero paid APIs.
- **63 Hiking Trails (23 Anaga · 15 Teno · 8 Los Gigantes · 8 Teide · 5 Santa Cruz & North · 4 South & El Médano)**:
  - Bundled local **offline GPX tracks** (`app/src/main/assets/gpx/*.gpx`) covering the entire island from Santa Cruz, Las Raíces, Güímar, and La Caldera to Vilaflor, Teide, El Médano, Punta de Teno, and Garachico.
  - **Import Custom `.gpx` Trails**: Load any `.gpx` file directly from device storage, auto-compute distance/elevation/duration/region offline, name and describe the trail, and delete custom trails anytime.
  - Clear **`PERMIT REQUIRED`** badges and warning cards on restricted routes:
    - **PRA-72 El Pijaral** & **PRA-18 Monte de Aguirre** (Anaga — free permit via [tenerifeon.es](https://www.tenerifeon.es)).
    - **MASCA-GORGE** (Teno — paid permit + boat ticket via [caminobarrancodemasca.com](https://www.caminobarrancodemasca.com), arrive via TITSA bus `355`).
  - **Route from my location**: Uses Android's built-in `LocationManager` (no Play Services) and opens hiking directions in **Mapy.com** (with a clear download prompt if Mapy.com is not yet installed).
- **Favorites & Long-Press Context Menus**: Long-press any station or bus line to save it to the always-accessible **Favorites (`★`)** overview or insert it into search.
- **In-App README (`?` & App Emblem)**: Tap the **App icon** or **`?`** in any screen header to open the built-in bilingual user guide.

### Download APK

Download the digitally signed release APK for Android 8.0+ (`minSdk 26`) from [**GitHub Releases**](https://github.com/PatrikKM/TenerifeGuide/releases).

### Security & Privacy

- Zero API keys, zero paid SDKs, zero analytics or third-party tracking.
- `android:allowBackup="false"`, no unencrypted `http://` traffic.
- Signing keys (`*.jks`, `keystore.properties`) are strictly excluded from version control.

### Support the Project

https://buymeacoffee.com/patrikmohler

### License

Released under the **MIT License** — see [LICENSE](LICENSE) (`Copyright (c) 2026 Patrik Mohler`).

### Build from Source

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease # requires local keystore.properties
```

---

## Česká verze

Offline-first Android aplikace v Kotlinu + Jetpack Compose spojující městskou i meziměstskou autobusovou dopravu **TITSA (Tenerife)** a katalog **63 turistických tras (`23 Anaga`, `15 Teno`, `8 Los Gigantes`, `8 Teide`, `5 Santa Cruz & Sever`, `4 Jih & El Médano`)** — **100 % bez placených API, bez Google Play Services a bez nutnosti Google Maps SDK**.

### Hlavní funkce

- **100% dvoujazyčné rozhraní (🇨🇿 Čeština / 🇬🇧 English)**: Na horní liště každé obrazovky (i v Nastavení) jsou vždy zobrazené **obě vlaječky (`🇨🇿` a `🇬🇧`)** vedle sebe pro okamžité přepnutí celého rozhraní i všech **63 treků**.
- **MHD & meziměstská doprava TITSA**:
  - **Tabule odjezdů**: Živé i offline GTFS odjezdy, přidávání vlastních stanic, nezávislé vyhledávání všech linek (např. `110`, `076`, `077`, `355`, `945`…) i malých zastávek po celém ostrově.
  - **Plánovač Od–Do**: Offline vyhledávač přímých i přestupních tras mezi libovolnými zastávkami, včetně samostatné volby **3 nejbližší zastávky od mé polohy** s otevřením pěší trasy v **Mapy.com** nebo **Google Maps** bez API.
  - **Interaktivní diagram & Seznam linek**: Zvětšovací schéma hlavních přestupních uzlů `(T)` a důležitých cílů v režimu celé obrazovky i detailní trasa každé linky včetně všech mezizastávek.
  - **Geo-omezení TITSA mimo Tenerife & Demo režim**: Oficiální servery TITSA mohou mimo Tenerife/Španělsko dotazy blokovat. Aplikace to přehledně vysvětlí a nabízí **španělskou VPN** nebo vestavěný **Demo režim** s ukázkovými odjezdy i simulací polohy v Santa Cruz de Tenerife.
  - **Počasí na `(T)` stanicích bez API**: Teplota a ikonka oblohy vypočtená lokálně z nadmořské výšky a mikroklimatu Tenerife.
- **63 turistických tras (23 Anaga · 15 Teno · 8 Los Gigantes · 8 Teide · 5 Santa Cruz & Sever · 4 Jih & El Médano)**:
  - Lokální **offline GPX soubory** (`app/src/main/assets/gpx/*.gpx`) pokrývající celý ostrov od Santa Cruz, Las Raíces, Güímaru a La Caldery přes Vilaflor, Teide a El Médano až po Punta de Teno a Garachico.
  - **Import vlastních `.gpx` tras**: Nahrajte vlastní `.gpx` soubor ze zařízení, aplikace offline spočítá délku, převýšení, čas i oblast, trasu si pojmenujete, popíšete a kdykoli můžete vlastní trasu smazat.
  - Jasná a nepřehlédnutelná upozornění **`NUTNÝ PERMIT`** u chráněných tras:
    - **PRA-72 El Pijaral** a **PRA-18 Monte de Aguirre** (Anaga — bezplatný permit přes [tenerifeon.es](https://www.tenerifeon.es)).
    - **MASCA-GORGE** (Teno — placený permit + lístek na loď přes [caminobarrancodemasca.com](https://www.caminobarrancodemasca.com), příjezd busem TITSA `355`).
  - **Trasa z místa mé polohy**: Používá vestavěný systémový `LocationManager` (GPS/síť) a předá souřadnice do **Mapy.com** (s jasným vysvětlením, pokud je nutné Mapy.com nejprve stáhnout).
- **Oblíbené položky & Kontextová menu**: Dlouhým podržením zastávky nebo linky ji přidáte do trvale viditelného přehledu **Oblíbené (`★`)** nebo ji vložíte do vyhledávání.
- **Nápověda / README přímo v aplikaci**: Klepnutím na **logo aplikace** nebo **`?`** v horní liště otevřete vestavěnou dokumentaci na libovolné obrazovce.

### Stažení APK

Podepsaný instalační balíček `.apk` pro Android (`minSdk 26` / Android 8.0+) je ke stažení v sekci [**GitHub Releases**](https://github.com/PatrikKM/TenerifeGuide/releases).

### Bezpečnost a soukromí

- Žádné API klíče, žádné placené služby, žádné sledování uživatelů ani analytika třetích stran.
- `android:allowBackup="false"`, žádný nešifrovaný `http://` provoz v aplikaci.
- Podpisový klíč (`*.jks`, `keystore.properties`) není nikdy součástí repozitáře ani verzování.

### Podpora vývoje

Pokud se vám aplikace na cestách po Tenerife osvědčila: https://buymeacoffee.com/patrikmohler

### Licence

Zdrojový kód aplikace **Tenerife Guide** je uvolněn pod licencí **MIT License** — viz soubor [LICENSE](LICENSE) (`Copyright (c) 2026 Patrik Mohler`).

### Sestavení ze zdrojového kódu

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease # vyžaduje lokální keystore.properties
```
