# Stock Tracker

<img src="app/src/main/res/drawable/app_icon.png" width="96" alt="Stock Tracker icon">

A native Android (Jetpack Compose / Material 3) portfolio, fund, cash, and market tracker. Your portfolio, transactions, and settings are stored locally; no account is required.

## Screenshots

Stock Tracker 1.0 on a real device using the built-in synthetic GitHub showcase dataset.

<table>
<tr>
<th width="20%">Overview</th>
<th width="20%">Holdings</th>
<th width="20%">Detail</th>
<th width="20%">Activity</th>
<th width="20%">Settings</th>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/01-overview.png" width="180" alt="Portfolio overview with return chart, P/L summary and market indices"></td>
<td align="center"><img src="docs/screenshots/02-holdings.png" width="180" alt="Holdings list with search, collections, sorting and live prices"></td>
<td align="center"><img src="docs/screenshots/03-detail.png" width="180" alt="Stock detail screen with interactive chart, buy/sell/dividend/earnings markers and position metrics"></td>
<td align="center"><img src="docs/screenshots/04-activity.png" width="180" alt="Portfolio activity log with buys, sells, dividends and realized P/L"></td>
<td align="center"><img src="docs/screenshots/05-settings.png" width="180" alt="Stock Tracker settings categories"></td>
</tr>
</table>

## Features

- **Portfolio, Funds, Watchlist & Cash Accounts**: Track stocks, ISIN funds, watchlists, and interest-bearing cash accounts (monthly/yearly, compound or simple interest) across customizable collections (`Show All`, `Portfolio`, `Funds`, `Watchlist`, `Cash`, or custom collections).
- **Multi-Currency & Historical FX**: Display portfolio values in your preferred currency while calculating cost basis and P/L using historical FX rates on each trade date, with an option to show share prices in each stock's original trading currency.
- **Interactive Charts & Benchmarks**: High-resolution return-normalized (`%`) and total-value charts (`Day`, `Week`, `Month`, `Year`, `All`) with a one-tap `%` toggle in Overview, touch-and-drag scrubbing, period stepping, benchmark overlays (OMXS30, S&P 500, NASDAQ 100, FX rates), and side-by-side stock comparison.
- **Event Markers & Fundamentals**: Tap-to-inspect markers for **Buys**, **Sells**, **Dividends**, and **Earnings** (EPS actual vs estimate & surprise %), plus valuation (`Trailing P/E`, `Forward P/E`, `PEG`, `P/S`) and financial history charts.
- **Customizable Holdings**: Switch between List and Grid layouts, filter by sector/industry/country, search live market quotes, and long-press **Sort** to drag-and-drop reorder or hide the **Active positions**, **Closed positions**, and **Allocation** sections.
- **Continuous Automatic Backups**: Pick a folder once via Android Storage Access Framework (SAF); changes and app exits automatically update a verified lossless portfolio archive (`stocktracker_backup.stbackup.zip` with SHA-256 integrity, custom logos, and preferences) plus a Yahoo Finance CSV mirror inside `StockTracker Backup/`. Includes one-tap restore, manual export/restore, automatic pre-restore recovery snapshot, and Yahoo CSV import/export.
- **Home Screen Widget, Adaptive Icon, Privacy & Localization**: Live home screen widget with synced background fund NAV updates, Android Adaptive Icon, Material You dynamic colors, Light / Dark / Extra Dark (AMOLED) themes, quick accent picker, incognito privacy mode, PIN / biometric app lock, read-only local network Desktop Bridge, and full English / Swedish (`Svenska`) support.

## Architecture

Source code is organized into clean layers under `app/src/main/java/com/roinur/stocktracker/`:

- `app/` — `StockTrackerApp`, `MainActivity` (`FragmentActivity`), `StockTrackerRoot`, `StockTrackerViewModel`
- `core/` — `ui/` (design system, formatters, interactive charts, shared controls), `i18n/`, `media/`, `preferences/`, `security/`
- `data/` — `local/`, `market/`, `valuation/`, `backup/`, `hub/` (`TrackerHubStatsProvider`), `demo/`
- `feature/` — `overview/`, `detail/`, `settings/`, `desktopbridge/`
- `com/example/saucetracker/widget/` — Home screen widget, notification, and WorkManager refresh/FX workers (kept under their original class names for seamless in-place upgrades)

## Install

Android 8.0 (API 26) or newer on `arm64-v8a` is required.

For normal installation, download the latest signed APK from [GitHub Releases](https://github.com/Roinur/Stock-tracker/releases) and install it on your device, or install via ADB:

```powershell
adb install -r app-release.apk
```

Back up your portfolio before replacing an older or differently signed build.

## Build from source

Requirements:

- JDK 21 to run Gradle (compiles Kotlin/Java bytecode for Java 17).
- Android SDK Platform 34 (`compileSdk = 34`, `minSdk = 26`).
- An `arm64-v8a` Android device or emulator for the release target.

```powershell
git clone https://github.com/Roinur/Stock-tracker.git
cd Stock-tracker
.\build-stock.ps1 -Checks
```

Other build targets:

```powershell
# Build and install isolated side-by-side QA debug build (com.roinur.stocktracker.qa)
.\build-stock.ps1 -InstallQa -Checks

# Run unit tests and build release APK (com.roinur.stocktracker)
.\build-stock.ps1 -Release -Checks
```

Release signing reads values from a gitignored `signing.properties` file, Gradle properties, or environment variables. Copy `signing.properties.example` locally and never commit credentials or keystores. Without signing credentials, `:app:assembleRelease` still compiles an unsigned release APK cleanly.

### Neutral screenshot workflow (GitHub showcase mode)

Type `github` into the **Holdings** search bar to toggle a synthetic in-memory demo portfolio for neutral screenshots. Type `github` again (or restart the app) to restore your real portfolio. Demo data is never saved to disk or written to automatic backups.

## Data and network behavior

- Portfolio holdings, transactions, custom images, and preferences are stored locally on the device.
- Network access is used to fetch quotes, charts, FX rates, fund NAVs, fundamentals, and logos directly from public third-party endpoints (primarily Yahoo Finance, with Avanza/Fondlista for Nordic ISIN funds and Stooq/Nasdaq/Stock Analysis/OpenFIGI/AllInvestView/EODHD as fallbacks), as well as for the optional local-network Desktop Bridge. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the full list of external sources.
- Endpoint availability and response formats are outside the project's control; Stock Tracker is an independent app not affiliated with any data provider.

## License

Copyright (c) 2026 Roinur. All rights reserved.

No public source-code license is granted for Stock Tracker source code or artwork; see [LICENSE](LICENSE).

Third-party components retain their own licenses. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), including the Bouncy Castle components used to generate Desktop Bridge's per-installation TLS certificate.
