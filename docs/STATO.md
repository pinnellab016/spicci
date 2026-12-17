# Spicci — Stato dei lavori

Aggiornato il 17 dicembre 2026. **Questo file resta corto (una pagina, al massimo circa 10 KB):** a fine sessione si
riscrive "Dove siamo" e si aggiornano le altre sezioni; i dettagli di ogni tappa vanno in `docs/storia/M<n>.md`.

## Dove siamo

- **In corso M9 (versione 1.2.0), ramo `feat/m9-1.2.0`** (da `main`, non ancora su GitHub). Istruzioni: `docs/sessioni/M9.md`;
  requisiti F23–F26 in `docs/SPEC.md`; dettagli in `docs/storia/M9.md`.
  - **Sessione A finita il 16/12/2026:** specifica, mockup approvati, archivio versione 2 con migrazione, backup versione 2
    (legge anche la 1), totali filtrati per metodo. Test (594), lint e permessi verdi in locale.
  - **Sessione B finita il 16/12/2026:** Home con lo speso in grande e l'icona calendario, menu di Nuova spesa e pagina
    Metodi di pagamento a gruppi, filtro dei Report. Test delle parti toccate verdi; schermate confrontate con i mockup.
  - **Sessione C1 (controllo) finita il 17/12/2026:** revisione del ramo, sei correzioni, suite completa (626 test), lint,
    permessi e `controlli.sh e73ae10` verdi; Maestro `03`, `05`–`08`, `10`, `12` e il nuovo `13` verdi su un APK di prova.
    README, immagini e CLAUDE.md parlano dello speso. Il filtro dei Report riparte da Tutti riaprendo l'app (deciso dall'utente).
  - **Sessione C2 (consegna) il 17/12/2026:** 1.2.0, `versionCode 18`, APK firmato (impronta giusta) consegnato come
    `build/spicci-1.2.0.apk`. Aggiornamento 1.1.1 → 1.2.0 sul telefono virtuale riuscito (spese, totali, metodi e import del
    backup della 1.1.1); Maestro 13 flussi su 13 verdi sull'APK finale; `controlli.sh e73ae10` senza problemi bloccanti.
  - **Ora: collaudo dell'utente sul telefono vero** (prima un export, poi installare sopra la 1.1.1). Dopo il suo ok:
    con la sua conferma inviare il ramo a GitHub (CI), unirlo in `main`, tag `v1.2.0` e GitHub Release `spicci-1.2.0.apk`.
    La condivisione resta in standby. Sul telefono virtuale c'è la 1.2.0 con i dati di prova di Maestro.
- **Sul telefono dell'utente c'è la 1.1.1 (`versionCode 17`)**, collaudata il 6/12/2026 e pubblicata (tag e GitHub Release).
  Tappe passate: `docs/storia/M0.md` … `M8.md`.
- **L'app si usa con dati veri.** Gli aggiornamenti si installano **sopra** la precedente (stessa firma), mai disinstallare,
  e prima si fa un export. Sul telefono virtuale i dati sono di prova (le 5.000 spese dopo Maestro `10`).
- Flussi Maestro `01`–`13` (il `10` vuole il file di prova copiato nel telefono: vedi la sua intestazione).
  Decisioni prese nei collaudi: `docs/storia/decisioni.md`.
- **1.1.1:** correzioni delle revisioni del codice, verifiche e consegna in `docs/storia/M8.md` (ultima sezione).

## Punti aperti minori (dalle revisioni del 6/12/2026)

- **Da decidere con l'utente:** le spese con data futura contano tra le "più usate" (oggi per sempre)?
- `validateBackup` non controlla le posizioni 0…n-1;
  totale oltre Long dà `Failed`; `schemaVersion` enorme dà "non valido"; `expensesTotal` in `data/`; annotare che
  assi (`formatWholeEuros`) e tastierino (`displayText`) non passano da `formatEuro`.

## Dove trovare il resto

| Cosa | File | Quando leggerlo |
| --- | --- | --- |
| Storia di ogni tappa (verifiche, revisioni, confronto con i mockup, collaudo) | `docs/storia/M0.md` … `M9.md` | Solo se serve un dettaglio di una tappa passata |
| Problemi già risolti e scostamenti dal piano | `docs/storia/problemi-e-scostamenti.md` | Quando un problema sembra già visto |
| Trucchi per test, Maestro, Roborazzi | `docs/NOTE-TECNICHE.md` | Solo quando si scrivono test, flussi o screenshot |
| Controlli automatici di fine tappa | `scripts/controlli.sh` | In revisione e prima della consegna |

## Cose da sapere per M7 e oltre

- **M5, liste**: categorie, sottocategorie e metodi passano da `CategoryRepository` e `PaymentMethodRepository`, con le
  regole comuni in `data/repo/ManagedList.kt` (nomi unici tra le attive, posizioni 0…n-1, voce ripristinata in fondo).
  Ogni scrittura nuova su queste tabelle deve passare da lì, dentro una transazione.
- **M5, eliminazione**: "si elimina solo senza spese" è `canDeleteItem` (dominio) con il conteggio di
  `ExpenseRepository.countUsing` e la spesa in attesa di Annulla di `RecentlyDeleted.waiting(now)`. Ogni nuova via per
  eliminare una spesa deve usare `deleteExpenseWithUndo`.
- **M6, report**: **ogni totale (Home e report) viene da `ExpenseRepository.observeDayCategoryTotals`** (criterio 8);
  le regole stanno in `domain/calc/Reports.kt` e `ChartGeometry.kt` (frazioni 0..1: il Canvas moltiplica soltanto;
  l'unico `Float` ammesso in `domain`, escluso da `controlli.sh`). Interfaccia in `ui/report/`: mese di Categorie e
  Andamento in `SavedStateHandle` (`report_month`, regola `shownMonth`), mese di Mesi `report_bar`, scheda `report_tab`;
  "oggi" con `TodayRefreshEffect` (anche Home). Colori e icone si leggono dal database a ogni apertura, mai memorizzati.
  Mesi, speso uguale al budget: solo il mese (deciso dall'utente). Barre di Mesi larghe circa 25 dp e barre non scelte
  con contrasto basso: da riguardare in M7 (`docs/storia/M6.md`).
- **Database versione 2 (M9)**; sul telefono dell'utente c'è ancora la 1. `Migration1To2` e l'import dei backup versione 1
  usano la stessa regola, `upgradePaymentMethods`: **non cambiarla più dopo la consegna della 1.2.0**. Ogni altra modifica dello
  schema: versione 3, migrazione, test di migrazione, schema esportato. Mai migrazioni distruttive.
- **Metodi di pagamento (M9)**: il gruppo viene dal tipo salvato, mai dal nome (il nome sceglie solo l'icona). Il generico
  "Pagamento elettronico" è uno solo, attivo e fisso (`ItemChange.Fixed`): si può solo riordinare con gli altri. Filtro dei
  report: `methodIdsFor`, dove `null` vuol dire nessun filtro e un insieme vuoto nessuna spesa.
  Il filtro scelto vive solo nel `ReportViewModel` (riaprendo l'app si riparte da Tutti, deciso dall'utente) e vale per le tre schede e per
  Spese di categoria. Con un filtro attivo il budget non si mostra mai.
- **Budget**: una riga per mese di inizio validità (`validFromMonth` = `yyyymm`); `budgetFor` prende l'ultima con mese
  ≤ al mese richiesto. Si scrive solo dal mese corrente (`BudgetRepository.setFromCurrentMonth`), che cancella anche i
  valori dei mesi successivi. Un budget con mese futuro può arrivare da un import: vale da quel mese.
- **Backup (M4)**: ogni regola nuova sui dati (M5: rinomina, archiviazione, metodi di pagamento) deve restare
  compatibile con `validateBackup`, altrimenti l'export rifiuta i dati ("dati non esportabili"). In particolare: nomi
  sempre con `trim()` e unici tra gli attivi con `normalizeName`, `colorIndex` 0–9, id da 1. Il formato è la
  `schemaVersion` 2 (M9); la 1 si legge ancora. Cambiarlo di nuovo vuol dire versione 3 e un aggiornamento dalla 2.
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
- Variabili utente: `ANDROID_HOME`, `JAVA_HOME` (JBR di Android Studio), `GRADLE_USER_HOME`.
  Nel PATH: platform-tools, emulator, `C:\maestro\bin` e GitHub CLI.
- Android CLI 1.1 (winget), inizializzato con `android init`. Usare sempre `--no-metrics`.
- Maestro 2.12.1 in `C:\maestro`, usato da M1. Statistiche disattivate con la variabile utente
  `MAESTRO_CLI_NO_ANALYTICS=1` (impostata in M1, come deciso dall'utente).
- GitHub CLI 2.104 portatile in `%LOCALAPPDATA%\Programs\gh`, con accesso fatto dall'utente (account `pinnellab016`).
- Git: `core.longpaths true`. Repository **pubblico** `github.com/pinnellab016/spicci` (dal 3/12/2026, licenza MIT), ramo `main`. Email dei commit: quella anonima di GitHub (impostata nel repository); mai la Gmail. APK per gli altri: GitHub Releases (`gh release create v<x.y.z> spicci-<x.y.z>.apk`), prima 1.1.0.

## Firma

- Keystore fuori dal repository (percorsi in `CLAUDE.local.md`, solo sul PC): PKCS12, alias `spicci`, RSA 4096, `CN=Spicci`.
  Valido fino al 4 aprile 2054.
- Impronta SHA-256 del certificato:
  `c8e1f8109dbdd5b5ff7c2859f5a0904e2cf3c8b42b0264d9e58e5b3e3f88ad59`.
  Ogni APK consegnato deve mostrare questa impronta.
- Credenziali (righe `SPICCI_*`) nel `gradle.properties` personale, scritte dall'utente. L'agente non legge quel file.
- Le due copie di riserva del keystore spettano all'utente: confermate nel collaudo M0.
