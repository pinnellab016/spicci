# Spicci — Stato dei lavori

Aggiornato il 1 dicembre 2026. **Questo file resta corto (una pagina, al massimo circa 10 KB):** a fine sessione si
riscrive "Dove siamo" e si aggiornano le altre sezioni; i dettagli di ogni tappa vanno in `docs/storia/M<n>.md`.

## Dove siamo

- **M6 (Report) in corso: Sessione A (dominio e dati) fatta il 1/12/2026, Sessione B (interfaccia) fatta il 1/12/2026.**
  Prossima: **Sessione C (verifica e consegna)**, istruzioni in `docs/sessioni/M6.md`. Commit di inizio tappa: `a3735d0`.
- Sessione B: scheda Report con le tre schede (Categorie, Andamento, Mesi), Spese di categoria (`CategoryExpensesKey`,
  con la barra in basso e Report selezionato), grafici su Canvas senza librerie, `ReportViewModel` e
  `CategoryExpensesViewModel` (ogni totale da `observeDayCategoryTotals`). Test: `ReportFlowTest` (8 flussi),
  `ReportTotalsTest` esteso ai ViewModel veri, `ReportScreenshotTest` (PNG di tutte le schermate, chiaro e scuro,
  Categorie anche a `fontScale` 1,5, confrontati a occhio: restano da rifare nella Sessione C). Suite completa, lint,
  Maestro `08_report` e CI non ancora rifatti.
- **Da chiedere all'utente (non deciso dalla specifica):** in Mesi, a differenza zero dal budget (speso uguale al
  budget) ho scritto solo il mese, senza "X € sopra/sotto il budget".
- M5 completata e collaudata il 30/11/2026, versione **0.6.1** (`versionCode 8`).
- **L'app si usa con dati veri** (da M4). Gli aggiornamenti si installano sempre **sopra** la versione precedente
  (stessa firma), **mai disinstallare**, e prima di ogni aggiornamento si fa un export.
- Sul telefono virtuale `Medium_Phone_API_37.0` ci sono dati di prova reimportati (60 spese). Sul telefono vero
  dell'utente l'app è già in uso (criterio 1 dei 5 secondi superato il 29/11/2026).
- Flussi Maestro: `01`–`07`, `09` (`08_report` da scrivere in Sessione C). Decisioni prese nei collaudi: `docs/storia/decisioni.md`.

## Dove trovare il resto

| Cosa | File | Quando leggerlo |
| --- | --- | --- |
| Storia di ogni tappa (verifiche, revisioni, confronto con i mockup, collaudo) | `docs/storia/M0.md` … `M5.md` | Solo se serve un dettaglio di una tappa passata |
| Problemi già risolti e scostamenti dal piano | `docs/storia/problemi-e-scostamenti.md` | Quando un problema sembra già visto |
| Trucchi per test, Maestro, Roborazzi | `docs/NOTE-TECNICHE.md` | Solo quando si scrivono test, flussi o screenshot |
| Controlli automatici di fine tappa | `scripts/controlli.sh` | In revisione e prima della consegna |

## Cose da sapere per M6 e oltre

- **M5, liste**: categorie, sottocategorie e metodi passano da `CategoryRepository` e `PaymentMethodRepository`, con le
  regole comuni in `data/repo/ManagedList.kt` (nomi unici tra le attive, posizioni 0…n-1, voce ripristinata in fondo).
  Ogni scrittura nuova su queste tabelle deve passare da lì, dentro una transazione.
- **M5, eliminazione**: "si elimina solo senza spese" è `canDeleteItem` (dominio) con il conteggio di
  `ExpenseRepository.countUsing` e la spesa in attesa di Annulla di `RecentlyDeleted.waiting(now)`. Ogni nuova via per
  eliminare una spesa deve usare `deleteExpenseWithUndo`.
- **M6, cosa c'è per l'interfaccia** (Sessione A): `ExpenseRepository.observeDayCategoryTotals(from, to)` (mesi
  interi) e `observeCategoryMonth(categoryId, month)`. In `domain/calc/Reports.kt`: `spentCents`, `totalsIn`,
  `totalsByCategory/Day/Month`, `percentRounded`, `categoryBreakdown` (con `belowOnePercent` per "<1%"),
  `cumulativeByDay`, `uniformPaceCents`, `monthlyComparison` (`MonthBar` con `partial`, `overBudget`,
  `differenceFromBudgetCents`), `categoryDeltas`, `subcategoryTotals` ("Senza sottocategoria" = id null, in fondo).
  In `ChartGeometry.kt`: frazioni 0..1 (`monthsChartGeometry`, `trendChartGeometry`, `shareBarFraction`, `dayEndX`):
  il Canvas moltiplica soltanto. **Ogni totale dei report deve venire da `observeDayCategoryTotals`** (criterio 8);
  Mesi legge 13 mesi (le 12 barre e il mese prima della prima, per la variazione). Le posizioni per gli spareggi
  vengono da `observeAll()` (archiviate incluse). Colori e icone: letti dal database a ogni apertura, mai memorizzati.
- **M6, interfaccia** (Sessione B): `ui/report/`. Il mese di Categorie e Andamento sta in `SavedStateHandle` con la chiave
  `report_month` (stessa regola della Home, `shownMonth`), il mese scelto in Mesi con `report_bar`, la scheda con
  `report_tab`. Solo la scheda a vista legge il database. "Oggi": `TodayRefreshEffect` (ripresa e mezzanotte), usato
  anche dalla Home. Le barre di Mesi sono un bersaglio di tocco ciascuna (larghe circa 26 dp: 12 barre non ne
  permettono di più). Scelte non scritte nella specifica: mese in corso scelto in Mesi = barra con riempimento
  chiaro e bordo tratteggiato; Andamento di un mese passato col budget tiene la diagonale del ritmo (legenda senza
  importo) e mostra lo sforamento se c'è; Spese di categoria nasconde "Sottocategorie" se la categoria non ne usa.
- Mesi, "X € sopra/sotto il budget": a differenza zero la specifica non dice nulla; ora mostra solo il mese. Da chiedere.
- **Il database esiste sul telefono** (versione 1, invariata in M2, M3 e M4). Ogni modifica dello schema: versione 2,
  migrazione, test di migrazione, schema esportato. Mai migrazioni distruttive.
- **Budget**: una riga per mese di inizio validità (`validFromMonth` = `yyyymm`); `budgetFor` prende l'ultima con mese
  ≤ al mese richiesto. Si scrive solo dal mese corrente (`BudgetRepository.setFromCurrentMonth`), che cancella anche i
  valori dei mesi successivi. Un budget con mese futuro può arrivare da un import: vale da quel mese.
- **Backup (M4)**: ogni regola nuova sui dati (M5: rinomina, archiviazione, metodi di pagamento) deve restare
  compatibile con `validateBackup`, altrimenti l'export rifiuta i dati ("dati non esportabili"). In particolare: nomi
  sempre con `trim()` e unici tra gli attivi con `normalizeName`, `colorIndex` 0–9, id da 1. **Cambiare il formato del
  file vuol dire `schemaVersion` 2** e una funzione pura di aggiornamento v1 → v2 (piano, sezione 5).
- Home e Budget mensile aggiornano "oggi" alla ripresa e con un timer fino alla mezzanotte successiva
  (`millisUntilNextDay`). Il mese scelto nella Home sta in `SavedStateHandle` con la chiave `month` (assente = mese corrente).
- Per provare un aggiornamento senza perdere i dati e far girare anche Maestro (che li azzera): prima l'aggiornamento e
  il controllo, poi Maestro. Non affidarsi alle istantanee del telefono virtuale.

## Versioni fissate

Riconfermate il 17/11/2026 su Google Maven, Maven Central e note di rilascio di AGP; gli aggiornamenti di patch del
28/11/2026 sono stati riconfermati lo stesso giorno sulle stesse fonti. Sono tutte in `gradle/libs.versions.toml`,
tranne Gradle, che sta nel wrapper.

| Voce | Versione |
| --- | --- |
| Android Gradle Plugin (Kotlin integrato) | 9.5.3 (da M2; prima 9.5.1) |
| Gradle (wrapper) | 9.6.0: è ancora minima e predefinita per AGP 9.5.3; lint segnala la 9.9.3, lasciata apposta |
| Kotlin | 2.4.21 (verificato con `buildEnvironment`: AGP porta 2.2.10, la versione effettiva sale a 2.4.21) |
| KSP | 2.3.14 (da KSP 2.3 la versione non dipende più da Kotlin) |
| Compose BOM | 2026.11.01 (da M2; richiede `compileSdk` 37.1, porta Espresso 3.7.0) |
| Room 3 | 3.0.3 (plugin Gradle `androidx.room3`, blocco `room3 { }`) |
| SQLite bundled (e `-jvm` per i test) | 2.7.1 |
| Navigation 3 | 1.2.2 (da M2) |
| Lifecycle | 2.11.1 (da M2) (`runtime-compose`, `viewmodel-compose`, `viewmodel-navigation3`) |
| Compose UI test (dal BOM) | `ui-test-junit4` nei test, `ui-test-manifest` in debug |
| Activity Compose | 1.13.0 |
| Core KTX | 1.19.1 |
| kotlinx.serialization | 1.13.0 (`core` per le chiavi di Navigation 3; da M4 anche `json`, per il backup) |
| DataStore Preferences | 1.3.0 (da M4, data dell'ultimo export; riconfermata su Google Maven il 29/11/2026) |
| JUnit / Robolectric / androidx.test core / coroutines-test | 4.13.2 / 4.18.1 (da M2) / 1.7.0 / 1.11.0 |
| Roborazzi (plugin Gradle e librerie `roborazzi`, `roborazzi-compose`, solo test) | 1.79.0 (da M3, riconfermata su Maven Central il 29/11/2026) |
| SDK | minSdk 34, compileSdk 37.1 (da M2: `compileSdk { version = release(37) { minorApiLevel = 1 } }`), targetSdk 37, Build Tools 36.0.0 |
| JDK | Java di Android Studio (JBR 25.0.4) in locale; Temurin 21 in CI (da M1: Robolectric con SDK 37 richiede Java 21); bytecode 17 |
| Azioni GitHub | checkout v7, setup-java v6, gradle/actions/setup-gradle v6, upload-artifact v7 |
| Reorderable (`sh.calvin.reorderable:reorderable`) | 3.1.0 (da M5, riconfermata su Maven Central il 30/11/2026; nessun permesso) |

Rilevate ma non ancora usate (versione del 17/11/2026): Turbine 1.2.1.

## Ambiente del PC

- Windows 11, RAM 15,2 GB (sotto i 16 GB consigliati per l'emulatore), disco C: con circa 20 GB liberi.
- Android Studio 2026.2.2; SDK in `%LOCALAPPDATA%\Android\Sdk` con platform 37 e 37.1 (37.1 da M2, con il permesso
  dell'utente), Build Tools 36.0.0 e Platform-Tools.
- Variabili utente: `ANDROID_HOME`, `JAVA_HOME` (JBR di Android Studio), `GRADLE_USER_HOME=D:\gradle-home`.
  Nel PATH: platform-tools, emulator, `C:\maestro\bin` e GitHub CLI.
- Android CLI 1.1 (winget), inizializzato con `android init`. Usare sempre `--no-metrics`.
- Maestro 2.12.1 in `C:\maestro`, usato da M1. Statistiche disattivate con la variabile utente
  `MAESTRO_CLI_NO_ANALYTICS=1` (impostata in M1, come deciso dall'utente).
- GitHub CLI 2.104 portatile in `%LOCALAPPDATA%\Programs\gh`, con accesso fatto dall'utente (account `pinnellab016`).
- Git: `core.longpaths true`. Repository privato `github.com/pinnellab016/spicci`, ramo `main`.

## Firma

- Keystore: `C:\Users\anton\spicci-firma\spicci-release.jks`, PKCS12, alias `spicci`, RSA 4096, `CN=Spicci`.
  Valido fino al 4 aprile 2054.
- Impronta SHA-256 del certificato:
  `c8e1f8109dbdd5b5ff7c2859f5a0904e2cf3c8b42b0264d9e58e5b3e3f88ad59`.
  Ogni APK consegnato deve mostrare questa impronta.
- Credenziali in `D:\gradle-home\gradle.properties` (righe `SPICCI_*`), scritte dall'utente. L'agente non legge quel file.
- Le due copie di riserva del keystore spettano all'utente: confermate nel collaudo M0.
