# Spicci — Stato dei lavori

Aggiornato il 3 dicembre 2026. **Questo file resta corto (una pagina, al massimo circa 10 KB):** a fine sessione si
riscrive "Dove siamo" e si aggiornano le altre sezioni; i dettagli di ogni tappa vanno in `docs/storia/M<n>.md`.

## Dove siamo

- **v1 finita: M7 consegnata il 3/12/2026, in attesa del collaudo dell'utente.** Versione **1.0.0** (`versionCode 15`),
  APK release firmato con R8 in `app\build\outputs\apk\release\app-release.apk`; `mapping.txt` in
  `docs/release/mapping-1.0.0-vc15.txt.gz`. Verifiche, tabella dei tredici criteri, revisione indipendente e copia del
  keystore (verificata) in `docs/storia/M7.md`. Suite (518 test), lint, permessi e Maestro `01`–`10` verdi; CI da guardare
  dopo il push. **Il tag `v1.0.0` e il suo push solo dopo il collaudo e l'ok dell'utente.**
- **Da provare dall'utente (collaudo)**, dopo un export, con l'APK installato **sopra** (mai disinstallare):
  (1) cronometro del criterio 1; (2) la Home e le schermate scorrono fluide con tante spese (il telefono virtuale non lo
  dimostra); (3) l'icona "Pila di monete" nel launcher, anche con le icone a tema; (4) l'avviso "N spese con data nei mesi
  futuri" nella Home (si prova con un backup che contiene date future); (5) Report Mesi: barre più scure e scelta
  anche trascinando il dito sul grafico (con 12 barre non c'è tocco da 48 dp in larghezza); (6) carattere grande;
  (7) aprire Modifica spesa e far chiudere l'app al sistema (o cambiare tema): la schermata deve tornare.
- **Fuori perimetro v1** (candidate v2 solo se l'utente le chiede; dettagli in `docs/SPEC.md`): spese ricorrenti (la
  prima candidata), export CSV, ricerca e filtri, giorno di inizio mese, widget. Esclusi: entrate e conti multipli,
  budget per categoria, notifiche bancarie, sincronizzazione, blocco app, foto scontrino, multi-valuta.
- **Dopo la 1.0, tappa M8 (1.1.0), richieste dell'utente del 3/12/2026**: F20 note visibili nell'elenco e nei report; F21
  cancellare le spese di un mese, di un anno o di tutto l'archivio da Impostazioni (specifica in `docs/SPEC.md`).
  Suggerimenti per una futura v2 (spese ricorrenti, CSV, ricerca, inizio mese, widget): `docs/SPEC.md`, "Suggerimenti per
  una futura v2".
- **L'app si usa con dati veri.** Gli aggiornamenti si installano **sopra** la precedente (stessa firma), mai disinstallare,
  e prima si fa un export. Sul telefono virtuale i dati sono di prova (le 5.000 spese dopo Maestro `10`).
- Flussi Maestro `01`–`10` (il `10` vuole il file di prova copiato nel telefono: vedi la sua intestazione).
  Decisioni prese nei collaudi: `docs/storia/decisioni.md`.

## Dove trovare il resto

| Cosa | File | Quando leggerlo |
| --- | --- | --- |
| Storia di ogni tappa (verifiche, revisioni, confronto con i mockup, collaudo) | `docs/storia/M0.md` … `M7.md` | Solo se serve un dettaglio di una tappa passata |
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
