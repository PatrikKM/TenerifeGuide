# Tenerife Guide (Doprava & Anaga Treky)

Offline-first Android aplikace v Kotlinu + Jetpack Compose spojující městskou i meziměstskou autobusovou dopravu **TITSA (Tenerife)** a katalog **46 turistických tras (`23 Anaga`, `12 Teno`, `7 Los Gigantes`, `4 Teide`)** — **100 % bez placených API, bez Google Play Services a bez nutnosti Google Maps SDK**.

---

## Hlavní funkce / Key Features

- **Dvoujazyčné rozhraní (Čeština / English)**: Okamžité přepínání jazyka vlaječkami **🇨🇿 / 🇬🇧** na horní liště každé obrazovky i v Nastavení.
- **MHD & meziměstská doprava TITSA**:
  - Tabule odjezdů pro zastávky po celém ostrově, přidávání vlastních hlavních stanic, nezávislé vyhledávání všech linek (např. `110`, `076`, `077`, `945`…) i malých zastávek.
  - Plánovač tras **Od – Do** včetně **přestupů**, detail spoje i interaktivní schéma / síťová mapa Tenerife s fullscreen režimem.
  - **Geo-omezení TITSA mimo Tenerife & Demo režim**: Oficiální portál TITSA může blokovat dotazy z IP adres mimo Kanárské ostrovy / Španělsko. Aplikace to přehledně vysvětlí a nabízí **španělskou VPN** nebo vestavěný **Demo režim** s ukázkovými odjezdy a simulací polohy v Santa Cruz de Tenerife.
  - **Počasí na T-stanicích bez API**: Meteorologický odznak (teplota + ikona oblohy) vypočtený lokálně z klimatického a nadmořského modelu Tenerife bez síťového volání.
- **Turistické treky (Anaga, Teno, Teide, Los Gigantes)**:
  - **46 tras** (**23 Anaga**, **12 Teno**, **7 Los Gigantes**, **4 Teide**) včetně lokálních **offline GPX souborů** (`assets/gpx/*.gpx`).
  - Jasná a nepřehlédnutelná upozornění **NUTNÝ PERMIT** u chráněných tras (**PRA-72 El Pijaral**, **PRA-18 Monte de Aguirre** přes **Tenerife ON**, a **MASCA-GORGE** přes **caminobarrancodemasca.com** + lodní lístek do Los Gigantes).
  - **Trasa z místa mé polohy**: Používá vestavěný systémový `LocationManager` (GPS/síť) a předá souřadnice do aplikace **Mapy.com** (s jasným vysvětlením, pokud je nutné Mapy.com nejprve stáhnout).
- **Oblíbené položky & Kontexová menu**: Dlouhým podržením zastávky nebo linky ji lze přidat do trvale viditelného přehledu **Oblíbené** (★) nebo ji jedním klepnutím vložit do vyhledávání.
- **Nápověda / README přímo v aplikaci**: Klepnutím na **logo aplikace** nebo ikonu **`?`** v horní liště otevřete vestavěnou dokumentaci na libovolné obrazovce.

---

## Bezpečnost a soukromí / Security & Privacy

- Žádné API klíče, žádné placené služby, žádné sledování uživatelů ani analytika třetích stran.
- `android:allowBackup="false"`, žádný nešifrovaný `http://` provoz v aplikaci.
- Podpisový klíč (`*.jks`, `keystore.properties`) není nikdy součástí repozitáře ani verzování.

---

## Stažení APK / Download APK

Podepsaný instalační balíček `.apk` pro Android (minSdk 26 / Android 8.0+) je ke stažení v sekci [**GitHub Releases**](https://github.com/PatrikKM/TenerifeGuide/releases).

---

## Podpora vývoje / Support

Pokud se vám aplikace na cestách po Tenerife osvědčila:

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-patrikmohler-FFDD00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=black)](https://buymeacoffee.com/patrikmohler)

https://buymeacoffee.com/patrikmohler

---

## Licence / License

Zdrojový kód aplikace **Tenerife Guide** je uvolněn pod licencí **MIT License** — viz soubor [LICENSE](LICENSE) (`Copyright (c) 2026 Patrik Mohler`).

---

## Sestavení ze zdrojového kódu / Build from Source

```bash
# Spuštění unit testů
./gradlew testDebugUnitTest

# Sestavení debug APK
./gradlew assembleDebug

# Sestavení podepsaného release APK (vyžaduje lokální keystore.properties)
./gradlew assembleRelease
```
