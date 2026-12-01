# Stock Tracker

A native Android (Jetpack Compose / Material 3) portfolio, fund, cash, and market tracker with local-first storage, interactive charts, continuous automatic backups, home screen widgets, and bilingual Swedish/English support.

---

## Screenshots

| Overview | Holdings | Stock Detail | Activity | Settings |
| :---: | :---: | :---: | :---: | :---: |
| ![Overview](docs/screenshots/01-overview.png) | ![Holdings](docs/screenshots/02-holdings.png) | ![Detail](docs/screenshots/03-detail.png) | ![Activity](docs/screenshots/04-activity.png) | ![Settings](docs/screenshots/05-settings.png) |

---

## Key Features

- **Portfolio, Funds, Watchlist & Cash Accounts**
  - Track stocks, ISIN funds, watchlists, and interest-bearing cash accounts (monthly/yearly, compound or simple interest).
  - Organize holdings into customizable collections (`Show All`, `Portfolio`, `Funds`, `Watchlist`, `Cash`, or custom collections).
  - Multi-currency display and transaction currency with historical FX conversion on each trade date, plus optional original trading currency for share prices.
- **Interactive High-Resolution Charts**
  - Return-normalized portfolio charts (`Day`, `Week`, `Month`, `Year`, `All`) with touch-and-drag scrubbing and period stepping.
  - Overlay benchmarks (e.g. OMXS30, S&P 500, NASDAQ 100, FX rates) directly on the portfolio chart or compare multiple stocks side by side.
  - Tap-to-inspect event markers for **Buys**, **Sells**, **Dividends**, and **Earnings** (EPS actual vs estimate & surprise %).
  - Interactive valuation (`Trailing P/E`, `Forward P/E`, `PEG`, `P/S`) and quarterly/annual financial history charts.
- **Customizable Holdings Layout**
  - Switch between List and Grid layouts, filter by sector/industry/country, sort by return/value/name/rating, and search live market quotes directly from Holdings.
  - Long-press **Sort** to drag-and-drop reorder or hide the **Active positions**, **Closed positions**, and **Allocation** sections.
- **Continuous Automatic Backups & Portability**
  - Choose a folder once via Android Storage Access Framework (SAF); changes and app exits automatically update a verified lossless archive (`stocktracker_backup.stbackup.zip` with SHA-256 integrity, custom logos, and preferences) plus a Yahoo Finance CSV mirror inside `StockTracker Backup/`.
  - One-tap restore from automatic backup, manual export/restore, automatic pre-restore recovery snapshot, and Yahoo Finance CSV import/export.
- **Privacy, Widgets & Local Desktop Bridge**
  - Home screen widget with live holdings, currency toggle, and configurable filters.
  - Material You dynamic colors, Light / Dark / Extra Dark (AMOLED) themes, quick accent picker, incognito privacy mode, and PIN / biometric app lock.
  - Optional read-only local network Desktop Bridge and full English / Swedish (`Svenska`) localization.
  - Built-in **GitHub showcase mode**: search `github` in **Holdings** to toggle a synthetic in-memory demo portfolio for neutral screenshots (search `github` again to restore your real portfolio; demo data is never saved to disk or backups).

---

## Building from Source

### Requirements
- JDK 21 (or JDK 17+)
- Android SDK (`compileSdk = 34`, `minSdk = 26`, target ABI: `arm64-v8a`)

### Build Commands (Windows PowerShell)

```powershell
# Run unit tests and build debug APK
.\build-stock.ps1 -Checks

# Build and install isolated side-by-side QA debug build (com.roinur.stocktracker.qa)
.\build-stock.ps1 -InstallQa -Checks

# Run unit tests and build release APK (com.roinur.stocktracker)
.\build-stock.ps1 -Release -Checks
```

### Release Signing

Release signing credentials are never committed to the repository. To build a signed release APK, create a gitignored `signing.properties` file in the repository root (or provide the same keys via Gradle properties / environment variables):

```properties
STOCK_RELEASE_STORE_FILE=path/to/release.keystore
STOCK_RELEASE_STORE_PASSWORD=your-store-password
STOCK_RELEASE_KEY_ALIAS=your-key-alias
STOCK_RELEASE_KEY_PASSWORD=your-key-password
```

If `signing.properties` is omitted, `:app:assembleRelease` still compiles an unsigned release APK cleanly.

---

## License

MIT License — see [LICENSE](LICENSE).
