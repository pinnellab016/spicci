# Spicci — Piano tecnico

Preparato il 16 novembre 2026 da un agente architetto e rivisto. Vale per la v1. I requisiti sono in `docs/SPEC.md`; qui c'è il come.

## 1. Stack

Le versioni qui sotto sono state rilevate sul web il 16 novembre 2026. **Vanno riconfermate in M0** con `android studio version-lookup`, Maven o le pagine ufficiali, e fissate solo in `gradle/libs.versions.toml`. Non scrivere a memoria la configurazione Gradle di AGP 9 né le API di Room 3 e Navigation 3.

| Area | Scelta | Versione rilevata | Stato |
| --- | --- | --- | --- |
| Build | Android Gradle Plugin con Kotlin integrato (non applicare `org.jetbrains.kotlin.android`) | 9.5.1, Gradle 9.6.0, JDK 17, Build Tools 36.0.0 | Verificata sulla pagina ufficiale |
| Linguaggio | Kotlin | 2.4.21 | Da riconfermare |
| Annotation processing | KSP | 2.3.14 | Compatibilità con Kotlin da verificare. Ripiego: Kotlin 2.3.21 con serialization 1.11.0 |
| UI | Compose BOM, Material 3 | 2026.09.00 | Da riconfermare |
| Database | Room 3 (`androidx.room3`) con KSP e plugin Gradle `androidx.room3` | 3.0.3 | Verificata sulla pagina ufficiale |
| Driver SQLite | `BundledSQLiteDriver` (`androidx.sqlite:sqlite-bundled`) | 2.7.1 | Da riconfermare |
| Navigazione | Navigation 3 | 1.2.1 | Verificata sulla pagina ufficiale |
| Stato | ViewModel + StateFlow, `lifecycle-viewmodel-navigation3` | Lifecycle 2.11.0 | Da riconfermare |
| Activity | `activity-compose` | 1.13.0 | Da riconfermare |
| Serializzazione | kotlinx.serialization JSON | 1.13.0 | Da riconfermare |
| Date | `java.time` (LocalDate, YearMonth, Clock) | Piattaforma | — |
| Preferenze | DataStore Preferences | 1.3.0 | Da riconfermare |
| Grafici | Canvas di Compose, a mano | Nessuna dipendenza | Ripiego futuro: Vico |
| Riordino | `sh.calvin.reorderable` | 3.1.0 | Da riconfermare |
| Test JVM | JUnit 4, coroutines-test, Turbine, Robolectric | Turbine 1.2.1, Robolectric 4.18 | Da riconfermare; se Robolectric non supporta SDK 36/37 fissare `sdk=35` |
| Screenshot | Roborazzi | 1.79.0 | Da riconfermare |
| End-to-end | Maestro CLI | Ultima stabile | Installare lo zip "latest" |
| Strumenti agente | Android CLI e skill ufficiali | 1.0 | — |

SDK: `minSdk 34`, `compileSdk` e `targetSdk` all'ultima API stabile supportata da AGP (rilevata: 37). Se i cambi di comportamento creano problemi, `targetSdk 36` è accettabile perché non si pubblica sul Play Store.

Fonti: [AGP](https://developer.android.com/build/releases/gradle-plugin), [Kotlin integrato](https://developer.android.com/build/migrate-to-built-in-kotlin), [Room 3](https://developer.android.com/jetpack/androidx/releases/room3), [migrazione Room 2→3](https://developer.android.com/training/data-storage/room/migration-2-to-3), [driver SQLite](https://developer.android.com/kotlin/multiplatform/sqlite), [Navigation 3](https://developer.android.com/jetpack/androidx/releases/navigation3), [Compose BOM](https://developer.android.com/develop/ui/compose/bom), [Android CLI](https://developer.android.com/tools/agents).

### Decisioni motivate

- **DI manuale.** Una classe `AppContainer` creata in `Application` tiene database, repository, DataStore e `Clock`. I ViewModel si creano con `viewModelFactory { initializer { ... } }`. Niente Hilt.
- **Navigation 3 con un solo back stack.** Le tre schede sostituiscono la radice, con Home sempre in fondo. Le schermate a tutto schermo si impilano sopra e nascondono la barra.
- **Grafici su Canvas.** La geometria la calcolano funzioni pure testabili; il Canvas disegna soltanto.
- **Stato.** Ogni schermata ha un `UiState` immutabile esposto come `StateFlow` e raccolto con `collectAsStateWithLifecycle`. Anche gli eventi una tantum (snackbar) sono stato.
- **Metodo predefinito: Contanti, derivato dall'elenco dei metodi** (`defaultPaymentMethodId`), non salvato in preferenze (dopo M6; prima era l'ultimo usato).
- **Data dell'ultimo export in DataStore.** Dopo un import riuscito prende la data `exportedAt` del file importato.
- **Icone.** Non usare `material-icons-extended`. Copiare le 30–40 icone necessarie come vector drawable e salvare nel database una chiave stabile (`"cart"`, `"home"`). Una chiave sconosciuta ripiega su un'icona generica.
- **Tema.** Schemi chiaro e scuro scritti a mano da `docs/design/tokens.json`, senza colore dinamico né calcolo dal seed a runtime. Accento e i dieci colori categoria come colori estesi via `CompositionLocal`.
- **Font.** `FontFamily.Default`. Includere Roboto nell'APK solo se l'utente nota differenze sul suo telefono.

## 2. Struttura del progetto

Un solo modulo `app`. `applicationId` e namespace: `it.pinnella.spicci`. La build debug ha `applicationIdSuffix = ".debug"` e nome "Spicci (debug)".

```
app/src/main/kotlin/it/pinnella/spicci/
  SpicciApp.kt, MainActivity.kt, AppContainer.kt
  domain/
    model/        data class pure: Expense, Category, Subcategory, PaymentMethod, Budget
    calc/         regole di calcolo come funzioni pure
    money/        formato euro, AmountInput (stato del tastierino)
    validation/   regole sulle bozze (importo > 0, data non futura, nomi unici)
  data/
    db/           entità Room, DAO, AppDatabase, converter, seed dei metodi predefiniti
    repo/         repository: mapping entità↔dominio, transazioni, unicità dei nomi
    backup/       DTO JSON, codec, validatore, BackupService
    prefs/        DataStore
  ui/
    theme/        colori, tipografia, forme, spazi, palette categorie
    components/   AmountKeypad, MonthSelector, chip, charts/ (Canvas)
    navigation/   chiavi NavKey, Navigator, AppScaffold con barra in basso
    home/ expense/ category/ budget/ payment/ report/ settings/ backup/
                  per ciascuna: Screen, ViewModel, UiState
app/src/debug/    generatore di dati di prova (solo build debug)
app/src/test/     test unitari, Room, Compose UI e screenshot (tutti su JVM)
app/schemas/      schemi Room esportati, in git
.maestro/         flussi end-to-end
docs/             specifica, piano, design
```

Regole di dipendenza:

- `domain` non importa nulla di Android né di Room: solo Kotlin e `java.time`. Un test cerca `import android` nei sorgenti di `domain` e fallisce se lo trova.
- `data` dipende da `domain`. `ui` dipende da `domain` e da `data.repo`. I composable non toccano mai i DAO.
- Niente use case né interfacce per i repository: i ViewModel combinano i Flow dei repository con le funzioni di `domain/calc`. I test usano Room in memoria vero.
- "Oggi" arriva sempre da un `Clock` iniettato, mai da `LocalDate.now()` diretto.

## 3. Database

Lo schema completo nasce in M1, così le tappe successive non richiedono migrazioni.

| Tabella | Colonne | Vincoli e indici |
| --- | --- | --- |
| `category` | `id` INTEGER PK autogenerata; `name` TEXT; `colorIndex` INTEGER 0–9; `iconKey` TEXT; `position` INTEGER; `archived` INTEGER | Indice su `position` |
| `subcategory` | `id` PK; `categoryId` INTEGER; `name` TEXT; `position`; `archived` | FK `categoryId` → `category` ON DELETE CASCADE; indice unico `(id, categoryId)`; indice `(categoryId, position)` |
| `payment_method` | `id` PK; `name` TEXT; `position`; `archived`; `type` TEXT (dalla versione 2: `cash`, `electronic`, `electronic_generic`) | Seed Contanti, Pagamento elettronico (generico), Carta, Bonifico, PayPal solo alla creazione del database |
| `budget` | `validFromMonth` INTEGER PK in forma `yyyymm` (202611); `amountCents` INTEGER | Una riga per mese di inizio validità |
| `expense` | `id` PK; `amountCents` INTEGER; `dateEpochDay` INTEGER; `categoryId` INTEGER; `subcategoryId` INTEGER NULL; `paymentMethodId` INTEGER NULL; `note` TEXT NULL; `createdAt` INTEGER (millisecondi UTC) | FK `categoryId` → `category` RESTRICT; FK composta `(subcategoryId, categoryId)` → `subcategory(id, categoryId)` RESTRICT; FK `paymentMethodId` → `payment_method` RESTRICT; indici `(dateEpochDay, createdAt)`, `(categoryId, dateEpochDay)`, `(subcategoryId)`, `(paymentMethodId)` |

- **Data come `epochDay`.** Compatta, ordinabile, non passa mai da un istante o da un fuso. Il filtro del mese è `BETWEEN primoGiorno AND ultimoGiorno`, calcolato in Kotlin da `YearMonth`.
- **Nessuna colonna `yearMonth` sulla spesa.** Con 5.000 righe e l'indice sulla data non serve.
- **ON DELETE.** RESTRICT dalla spesa realizza "si elimina solo se senza spese". La FK composta garantisce che la sottocategoria appartenga alla categoria.
- **Importo > 0.** Room non genera vincoli CHECK: la regola sta in `domain/validation`, applicata da repository e validatore di import.
- **Nome unico tra le attive.** Controllo nel repository dentro una transazione, sui nomi attivi normalizzati in Kotlin (trim e minuscole con locale italiana).
- **Più usate (F9).** Query: conteggio delle spese degli ultimi 90 giorni per categoria attiva; a parità l'uso più recente, poi `position`. Stessa logica per le sottocategorie.
- **Versione 2 (M9, 1.2.0).** Solo la colonna `type` di `payment_method`. La migrazione 1 → 2 (`Migration1To2`) e l'import dei backup v1 usano la stessa funzione pura, `upgradePaymentMethods` (SPEC, F25): quella funzione è storia e non si cambia più dopo il rilascio.
- **Migrazioni.** `exportSchema = true` con i file in `app/schemas`. Dal primo APK consegnato, ogni modifica è una nuova versione con migrazione e test. Mai migrazione distruttiva.

## 4. Query e calcoli

SQL fa solo filtri per intervallo e somme di interi. Ogni regola di business è una funzione pura in `domain/calc`.

Tre query bastano:

- le spese di un intervallo, per l'elenco;
- i totali per `(dateEpochDay, categoryId)` di un intervallo: da questa sola forma derivano Home e tutti e tre i report, quindi i totali coincidono per costruzione;
- le spese di una categoria in un mese, per il dettaglio.

```kotlin
// money
fun formatEuro(cents: Long): String                       // "1.234,56 €", solo aritmetica intera
data class AmountInput(val text: String) {
    fun press(key: KeypadKey): AmountInput                // max 2 decimali, tetto all'importo
    fun toCents(): Long?
}

// calc
fun YearMonth.dayRange(): ClosedRange<LocalDate>
fun budgetFor(month: YearMonth, budgets: List<Budget>): Long?
fun monthSummary(month: YearMonth, today: LocalDate, spentCents: Long, budgetCents: Long?): MonthSummary
fun remainingDays(month: YearMonth, today: LocalDate): Int            // oggi INCLUSO
fun dailyAllowance(residualCents: Long, month: YearMonth, today: LocalDate): Long?   // floor al centesimo
fun uniformPaceCents(budgetCents: Long, dayOfMonth: Int, daysInMonth: Int): Long
fun cumulativeByDay(month: YearMonth, dailyTotals: Map<LocalDate, Long>, today: LocalDate): List<DayPoint>
fun percentRounded(partCents: Long, totalCents: Long): Int
fun categoryBreakdown(totalsByCategory: Map<Long, Long>): List<CategoryShare>
fun monthlyComparison(current: YearMonth, totalsByMonth: Map<YearMonth, Long>, budgets: List<Budget>): List<MonthBar>
fun categoryDeltas(current: Map<Long, Long>, previous: Map<Long, Long>): List<CategoryDelta>
fun groupByDay(expenses: List<Expense>): List<DayGroup>              // giorno desc, poi createdAt desc

// validation
fun validateExpenseDraft(draft: ExpenseDraft, today: LocalDate): Set<ExpenseError>
fun isNameAvailable(name: String, activeNames: List<String>): Boolean
```

`MonthSummary` contiene speso, budget, residuo, superato (solo se speso > budget), giorni rimanenti e quota giornaliera. Giorni e quota sono nulli nei mesi passati; la quota è nulla anche a budget superato e senza budget. Nell'ultimo giorno del mese i giorni rimanenti sono 1 e la quota coincide con il residuo.

Esempio di controllo: giorno 15 di 30, budget 1.400,00 €, speso 987,40 € → residuo 412,60 €, 16 giorni, quota 25,78 €, ritmo uniforme 700,00 €.

## 5. Backup

File `spicci-backup-AAAA-MM-GG.json`:

```json
{
  "format": "spicci-backup",
  "schemaVersion": 2,
  "exportedAt": "2026-11-16T10:15:30Z",
  "appVersion": "1.0.0",
  "counts": { "categories": 8, "subcategories": 12, "paymentMethods": 3, "budgets": 2, "expenses": 431 },
  "expensesTotalCents": 1234567,
  "categories": [{ "id": 1, "name": "Spesa", "colorIndex": 2, "iconKey": "cart", "position": 0, "archived": false }],
  "subcategories": [{ "id": 1, "categoryId": 1, "name": "Mercato", "position": 0, "archived": false }],
  "paymentMethods": [{ "id": 1, "name": "Contanti", "type": "cash", "position": 0, "archived": false }],
  "budgets": [{ "validFrom": "2026-11", "amountCents": 150000 }],
  "expenses": [{ "id": 1, "amountCents": 1250, "date": "2026-11-16", "categoryId": 1,
                 "subcategoryId": null, "paymentMethodId": 1, "note": null,
                 "createdAt": "2026-11-16T09:00:00Z" }]
}
```

- Gli id sono conservati, così il giro export–import restituisce dati identici.
- Date e mesi sono stringhe ISO. `schemaVersion` è indipendente dalla versione del database Room.
- Il parser è rigoroso: chiavi sconosciute rifiutate.
- `schemaVersion` 1 (fino alla 1.1.1) non ha `type`: alla lettura i metodi passano da `upgradePaymentMethods`. Un file v2 deve avere esattamente un metodo `electronic_generic`, attivo.

**Export.** `CreateDocument("application/json")`. Il database si legge in un'unica transazione di lettura e il file si apre in modalità di troncamento. La data dell'ultimo export si aggiorna solo a scrittura riuscita.

**Import atomico.**

1. Leggere il file in memoria con un limite di dimensione.
2. Decodificare nei DTO; qualunque eccezione significa file non valido.
3. Controllare `format` e `schemaVersion`: una versione vecchia passa per funzioni pure di aggiornamento v*n* → v*n+1*; una più recente è rifiutata con "file creato da una versione più recente dell'app".
4. Validare tutto con una funzione pura che restituisce l'elenco degli errori: id unici, riferimenti esistenti, sottocategoria della categoria giusta, importi > 0, date valide, `colorIndex` 0–9, nomi unici, un budget per mese, conteggi e totale coerenti.
5. Chiedere conferma mostrando data del backup e numero di spese.
6. In una sola transazione di scrittura: cancellare tutto in ordine di FK e inserire tutto in ordine di FK. Un'eccezione annulla l'intera transazione.

Due tolleranze volute: una `iconKey` sconosciuta ripiega su un'icona generica, e le date future nel file non sono rifiutate.

## 6. Test

Quasi tutto gira su JVM con `testDebugUnitTest`.

| Livello | Cosa copre |
| --- | --- |
| Unitari puri | Ogni funzione di `calc`, `money`, `validation`; codec e validatore del backup. Casi limite: mesi di 28–31 giorni, ultimo giorno, budget superato o uguale allo speso, nessun budget, cambio di budget a metà mese, arrotondamenti. |
| Room (Robolectric, in memoria) | DAO, FK (RESTRICT e FK composta), unicità dei nomi, query "più usate", seed, giro export–import, import fallito a metà, migrazioni da v2 in poi. |
| ViewModel | Stati con Turbine e `Clock` fisso, su Room in memoria. |
| Compose UI (Robolectric) | Tastierino, Nuova spesa (due tocchi dopo l'importo), primo avvio, snackbar Annulla, selettore mese, stato vuoto. |
| Screenshot (Roborazzi) | Le schermate dei mockup con stato finto, chiaro e scuro, più `fontScale` 1,5. Confronto a vista con `docs/design/screens/`, non al pixel. In CI i PNG sono un artefatto, senza blocco. |
| Maestro (APK release) | `01_primo_avvio`, `02_spesa_rapida`, `03_modifica_elimina_annulla`, `04_duplica`, `05_budget_home`, `06_mesi_passati`, `07_archivia_categoria`, `08_totali_coerenti`, `09_backup`, `10_cinquemila_spese`. |

Verifica dei criteri di accettazione (numeri come in `docs/SPEC.md`):

| Criterio | Verifica |
| --- | --- |
| 1. Spesa entro 5 secondi | Flusso `02`; cronometro dell'utente sull'APK release |
| 2. Due tocchi dopo l'importo | Test Compose UI |
| 3. Primo avvio senza uscire dall'inserimento | Test Compose UI e flusso `01`: la bozza sopravvive alla creazione della categoria |
| 4. Totali esatti su 50 spese | Test Room con 50 importi fissi e totale atteso scritto a mano |
| 5. Giorni 31 e 1 cambiando fuso | Test che cambia `TimeZone.setDefault` e la zona del `Clock` tra scrittura e lettura |
| 6. Budget a metà mese | Test di `budgetFor` e del repository |
| 7. Archiviare non cambia i totali | Test Room: totali uguali prima e dopo |
| 8. Report uguali alla Home | Test su dati casuali: Home, tre report e somma grezza coincidono; flusso `08` |
| 9. Giro export–import | Test che confronta tutte le tabelle, id inclusi; una prova manuale al rilascio |
| 10. File danneggiato | Test con file troncato, JSON valido ma incoerente, versione futura, errore iniettato in transazione |
| 11. 5.000 spese | Test JVM: ogni report sotto 1 secondo; flusso `10` sull'APK release |
| 12. Nessun permesso di rete | Task Gradle `checkReleaseManifestPermissions`, in CI |
| 13. Tutti i test passano | CI a ogni push; revisione indipendente a fine tappa |

**Controllo del manifest.** Il task legge il manifest unito tramite l'API delle varianti di AGP (`SingleArtifact.MERGED_MANIFEST`) e fallisce se trova un `uses-permission` diverso da `it.pinnella.spicci.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, che AndroidX aggiunge da solo. In più, nel manifest principale: `<uses-permission android:name="android.permission.INTERNET" tools:node="remove"/>`.

**5.000 spese.** Lo stesso generatore deterministico (seme fisso, 24 mesi) serve i test e un'azione "Dati di prova" visibile solo nella build debug.

## 7. Milestone

Tutti gli APK consegnati sono release firmati con la stessa chiave, così ogni tappa si installa sopra la precedente senza perdere dati. Fino a M4 l'utente usa solo dati di prova.

| Tappa | Obiettivo | Requisiti | Cosa vede l'utente | Verifica di uscita |
| --- | --- | --- | --- | --- |
| **M0 Scheletro** | Progetto, versioni, tema, tre schede vuote, firma, CI, prova tecnica Room 3 + Robolectric | — | L'app si installa, mostra le tre schede, segue chiaro e scuro | CI verde; APK firmato sul telefono; controllo permessi attivo; un test DAO verde in locale e in CI |
| **M1 Inserimento** | Schema completo, tastierino, Nuova spesa, creazione rapida della categoria, elenco del mese | F1, F4, F6 | Crea una categoria, salva spese, le vede per giorno | Flussi `01` e `02`; test dei 50 importi |
| **M2 Spesa completa** | Campi facoltativi, modifica, elimina con Annulla, duplica, più usate, ultimo metodo | F2, F3, F9, F19 | Tocca una spesa per modificarla; Annulla funziona | Flussi `03` e `04`; test delle query "più usate" |
| **M3 Budget e Home** | Schermata Budget, Home completa, selettore mese | F5, F10, F11 | Speso, residuo, giorni, quota; rosso a budget superato; mesi passati | Flussi `05` e `06`; casi limite; screenshot delle varianti Home |
| **M4 Backup** | Export, import atomico, avviso dei 30 giorni | F15, F16, F17 | Salva un file dove vuole e lo ripristina | Test di giro completo e di rifiuto; flusso `09`; prova manuale di reinstallazione |
| **M5 Categorie** | Gestione completa, riordino, archiviazione, metodi, Impostazioni | F7, F8, F18 | Riordina trascinando, archivia, gestisce i metodi | Flusso `07`; test "archiviare non cambia i totali" |
| **M6 Report** | Tre schede e Spese di categoria | F12, F13, F14 | Ripartizione, andamento, confronto a 12 mesi | Flusso `08`; test di coerenza dei totali; screenshot |
| **M7 Rilascio 1.0** | Conformità ai mockup, accessibilità, prestazioni, R8 | Tutti | Versione 1.0 | Tutti i criteri superati sull'APK release; flusso `10`; copia del keystore verificata; tag `v1.0.0` |

Una tappa alla volta: a fine tappa ci si ferma, si consegna l'APK e si aspetta il collaudo dell'utente.

## 8. Ambiente Windows e CI

**Da verificare all'inizio di M0** (riportare cosa manca prima di installare qualunque cosa):

1. Android Studio stabile con SDK Platform, Build Tools, Platform-Tools, Emulator e un'immagine x86_64. In alternativa all'emulatore, il telefono dell'utente via USB.
2. Variabili: `ANDROID_HOME` (di norma `%LOCALAPPDATA%\Android\Sdk`), `JAVA_HOME` puntato al JDK di Android Studio (17 o superiore), `platform-tools` nel PATH. Verifica: `java -version`, `adb devices`.
3. Android CLI: `winget install -e --id Google.AndroidCLI`, poi `android init`. Le skill aggiuntive: `android skills list`, `android skills add --skill=<nome>`.
4. Maestro nativo, non WSL: scaricare `maestro.zip`, estrarlo in `C:\maestro`, aggiungere `C:\maestro\bin` al PATH, verificare con `maestro --help`. Richiede Java 17 o superiore.
5. Git: `git config core.longpaths true`. Il file `.gitattributes` è già nel repository.

Note su Maestro: un altro server ADB attivo dà errori (chiudere i doppioni); i selettori `id:` richiedono `testTagsAsResourceId = true` sulla radice Compose; il selettore di file di sistema cambia da dispositivo a dispositivo, quindi un solo flusso di backup e il resto ai test JVM.

**Creazione del progetto.** Generare lo scheletro con `android create` o con il modello "Empty Activity" di Android Studio, poi allineare `gradle/libs.versions.toml` alla tabella della sezione 1.

**Comandi chiave** (in PowerShell `.\gradlew.bat`):

```
./gradlew testDebugUnitTest            # tutti i test JVM
./gradlew lintDebug                    # lint, HardcodedText come errore
./gradlew assembleRelease              # APK release firmato, con R8
./gradlew checkReleaseManifestPermissions
./gradlew recordRoborazziDebug         # rigenera gli screenshot
maestro test .maestro/                 # flussi end-to-end
adb install -r app/build/outputs/apk/release/app-release.apk
```

I nomi esatti dei task vanno verificati quando il progetto esiste e poi scritti in `CLAUDE.md`.

**CI (GitHub Actions).** Un solo workflow su `push` e `pull_request`, su `ubuntu-latest`: checkout, JDK, cache Gradle, poi `lintDebug testDebugUnitTest assembleDebug assembleRelease checkReleaseManifestPermissions`, e upload di APK debug, report e PNG di Roborazzi come artefatti. Senza keystore in CI il release resta non firmato: va bene per il controllo dei permessi. Maestro resta locale.

## 9. Rischi e scelte tecniche

| Punto | Scelta |
| --- | --- |
| **Librerie recenti** (AGP 9, Room 3, Navigation 3) | Prova tecnica in M0 con limite di tempo: se dopo tre tentativi documentati una libreria non funziona, fermarsi e proporre il ripiego (Room 2.8, Navigation 2). Consultare `android docs search` e le pagine citate prima di scrivere queste API. |
| **Room 3 e test su JVM** | Le librerie native del driver bundled potrebbero non caricarsi sotto Robolectric su Windows. Ripieghi da provare in M0: variante JVM di `sqlite-bundled` nei test, oppure `AndroidSQLiteDriver`. |
| **Firma e keystore** | Generato in M0 con `keytool` (RSA, validità di almeno 25 anni) **dall'utente nel proprio terminale**, così la password non passa dall'agente. File fuori dal repository; credenziali in `%USERPROFILE%\.gradle\gradle.properties`. Due copie custodite dall'utente. |
| **Snackbar di annullamento** | Eliminazione immediata; la spesa cancellata resta in memoria in un holder a livello di app e Annulla la reinserisce con lo stesso id e `createdAt`. Lo `SnackbarHost` sta nello Scaffold radice. |
| **Riordino** | Libreria Reorderable con maniglia dedicata. Azioni di accessibilità "Sposta su" e "Sposta giù". |
| **Tastierino e accessibilità** | Stato come funzione pura; tasti veri con ruolo pulsante, etichette ("virgola", "cancella") e area di almeno 48 dp; importo annunciato come regione live; screenshot a `fontScale` 1,5. |
| **Bozza durante "Nuova categoria"** | Il ViewModel di Nuova spesa resta sul back stack e conserva la bozza (anche in `SavedStateHandle`). Al ritorno la nuova categoria risulta selezionata. |
| **Prestazioni** | Si giudicano solo sull'APK release: il debug di Compose è lento. |
| **Backup di sistema** | `android:allowBackup="false"` più `dataExtractionRules` che esclude tutto. |
| **Edge-to-edge** | Gestire gli inset con Scaffold; il tastierino rispetta la barra di navigazione di sistema. |
