# Third-Party Notices

Stock Tracker uses the following third-party software components. Each component retains its own license and copyright terms.

## AndroidX / Jetpack Compose / Material 3

Components: `androidx.core:core-ktx`, `androidx.activity:activity-compose`, `androidx.lifecycle:*`, `androidx.biometric:biometric`, `androidx.work:work-runtime-ktx`, `androidx.compose.*`
Project: https://developer.android.com/jetpack
License: Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0)

## Kotlin & Kotlinx Libraries

Components: Kotlin Standard Library, `org.jetbrains.kotlinx:kotlinx-coroutines-android`, `org.jetbrains.kotlinx:kotlinx-serialization-json`
Project: https://kotlinlang.org/
License: Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0)

## OkHttp

Component: `com.squareup.okhttp3:okhttp:4.12.0`
Project: https://square.github.io/okhttp/
Copyright (c) Square, Inc.
License: Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0)

## Bouncy Castle Java

Components: `org.bouncycastle:bcpkix-jdk18on:1.85`, `bcprov-jdk18on`, and transitive Bouncy Castle utility classes
Project: https://www.bouncycastle.org/
Copyright (c) 2000-2023 The Legion of the Bouncy Castle Inc.

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

## JUnit 4 (Test Dependency)

Component: `junit:junit:4.13.2`
Project: https://junit.org/junit4/
License: Eclipse Public License 1.0 (https://www.eclipse.org/legal/epl-v10.html)

---

## External Market Data, Fund & Logo Sources

Stock Tracker is an independent, unofficial personal portfolio app and is not affiliated with, endorsed by, or sponsored by any of the providers listed below. Market quotes, historical charts, FX rates, fund NAVs, fundamentals, and logos are fetched directly from the device at runtime and remain subject to each provider's respective terms of service, trademarks, and availability.

### Market Quotes, Charts, FX & Fundamentals

- **Yahoo Finance** (`query1.finance.yahoo.com`, `finance.yahoo.com`) — primary source for stock/ETF quotes, extended-hours quotes, historical & intraday charts, market indices, FX rates, dividends, earnings, fundamentals, and market search.
- **Stooq** (`stooq.com`) — fallback historical and daily quote data.
- **Nasdaq** (`api.nasdaq.com`, `www.nasdaq.com`) — fallback quote/summary data and external quote links.
- **Stock Analysis** (`stockanalysis.com`) — fallback valuation ratios and financial statement history.
- **AllInvestView** (`www.allinvestview.com`) — fallback financial and valuation metrics.
- **OpenFIGI** (`api.openfigi.com`) — ISIN-to-ticker / instrument resolution.
- **EODHD** (`eodhd.com`) — fallback symbol/ISIN search resolution.

### Nordic / ISIN Fund Data

- **Avanza** (`www.avanza.se`) — Swedish/Nordic fund lookup, NAV quotes, and historical chart data by ISIN.
- **Länsförsäkringar / Fondlista** (`www.lansforsakringar.se`, `lf.fondlista.se`, `lf-be.fondlista.se`) — fallback fund NAV and historical performance data.

### Logos & External Links

- **CompaniesLogo** (`companieslogo.com`) and **TickerLogos CDN** (`cdn.tickerlogos.com`) — company and ticker logos (with Google favicon fallback where applicable).
- **External quote pages** opened in the user's browser on tap: Yahoo Finance, Avanza, Nasdaq, NYSE (`www.nyse.com`), and TradingView (`www.tradingview.com`).
