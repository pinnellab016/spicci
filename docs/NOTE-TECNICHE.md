# Note tecniche su test, Maestro e strumenti

Trucchi e trappole scoperti da M1 a M5. Si leggono **solo** quando si scrivono test, flussi Maestro o screenshot, non a ogni sessione.

- **Test Compose**: chiudere il database dopo che la regola Compose ha chiuso le schermate (regola esterna con
  `@get:Rule(order = 0)`, come in `ListPagesFlowTest`), altrimenti una pagina ancora aperta può leggere un database
  chiuso. I test più vecchi chiudono in `@After`: per ora non ha dato problemi.
- **Maestro, fine mese**: l'ultimo giorno del mese la Home dice "Resta 1 giorno" (singolare). Il flusso `05` ora accetta
  entrambe le forme; scriverle così anche nei flussi nuovi.
- **Backup, test**: `testContainer(clock)` (in `TestDatabase.kt`) costruisce `AppContainer` con database in memoria,
  DataStore su file temporaneo e `FileDocuments` (file `file://` al posto del selettore). Nei test Compose il selettore
  di file si sostituisce con un `ActivityResultRegistry` finto passato in `LocalActivityResultRegistryOwner`
  (`BackupFlowTest`, `BackupScreenshotTest`).
- **Maestro `09_backup`** usa il selettore di Google (DocumentsUI): prima di farlo girare svuotare i backup vecchi con
  `adb shell rm /sdcard/Download/spicci-backup-*` (in Git Bash con `MSYS_NO_PATHCONV=1`). Il pulsante di salvataggio del
  selettore ha id `android:id/button1`; nel dialogo di conferma si tocca il testo "Sostituisci".
- **Fatto in M5**: l'eliminazione di categorie, sottocategorie e metodi conta la spesa in attesa di Annulla
  (`RecentlyDeleted.waiting`), così il ripristino non può fallire per un riferimento sparito.
- **Roborazzi**: `.\gradlew.bat recordRoborazziDebug` (o `testDebugUnitTest "-Proborazzi.test.record=true"`, **tra
  virgolette** in PowerShell, che altrimenti spezza il parametro al punto) scrive i PNG in `app/build/outputs/roborazzi/`.
  Senza quel parametro i test girano ma non salvano immagini. Gli screenshot usano l'app vera (`AppScaffold`) con
  database in memoria e orologio fisso (`HomeScreenshotTest`).
- **Maestro** legge l'albero "non unito": gli id dei testi dentro un blocco letto come uno solo (es. `budget_residual`,
  `budget_spent`) sono visibili a Maestro anche se non ai test Compose sull'albero unito. Per toccare le schede in basso
  usare gli id `tab_home`, `tab_report`, `tab_settings`: `tapOn: "Home"` può toccare il tasto Home di Android.
- Il calendario Material legge le etichette per l'accessibilità nella lingua del telefono; il flusso `06` cerca il
  pulsante "mese precedente" in inglese o italiano.
- Nei test dei ViewModel su Room: chiamare `stopViewModels(...)` (cancella e aspetta) su tutti i ViewModel creati prima
  di `db.close()` e `Dispatchers.resetMain()`; cancellare soltanto non basta (vedi Problemi, M4).
- Finestre di dialogo e menu sono finestre a sé: serve `testTagsAsResourceId` anche lì perché Maestro veda gli id.
- Nei test Robolectric il vecchio `OutlinedTextField(value, onValueChange)` dentro un `AlertDialog` non diventa mai
  "idle": usare la versione con `TextFieldState` (come in `SubcategoryNameDialog`).
- In Maestro `hideKeyboard` preme Indietro: se la tastiera è già chiusa, chiude la schermata. Per chiudere la tastiera
  dopo la nota, toccare l'importo (`id: amount`).
- Nei flussi Maestro le selezioni si verificano con `checked: true`; i flussi partono con `clearState: true`.
  Gli importi nei YAML si scrivono con ` ` tra virgolette doppie (alcuni strumenti scrivono il carattere vero: va
  bene lo stesso, ma per coerenza usare l'escape).
- Con il telefono virtuale acceso, compilare può lasciare poca memoria. In M3 una volta è comparso "System UI isn't
  responding" subito dopo un'installazione: toccare "Wait" e riaprire l'app è bastato.
- **Maestro, stringhe YAML** (M6): in una stringa tra virgolette doppie `\(` non si legge ("Parsing Failed"): per le parentesi
  usare `[(]` nelle espressioni regolari. Un id con espressione (`report_month_bar_.*`) più `index: 11` tocca l'ultima barra.
- **Telefono virtuale e RAM** (M6): con Gradle e Maestro insieme il telefono può chiudersi da solo o dire "System UI isn't
  responding" (scegliere "Wait"). Non lanciare Gradle mentre Maestro gira. `adb push` in Download può dare "Permission
  denied" nei primi minuti dopo l'avvio.
- **Test dei report**: i blocchi letti come uno solo (`clearAndSetSemantics`, `mergeDescendants`) vanno marcati con
  `testTag` PRIMA di `clearAndSetSemantics`, altrimenti il tag sparisce; per verificarne il testo usare
  `assertContentDescriptionContains`.
- **5.000 spese (M7)**: il generatore `SampleData` sta in `app/src/debug/kotlin` (visibile ai test di `testDebugUnitTest`,
  non al release; `testReleaseUnitTest` non compilerebbe i test che lo usano). `SampleDataRow` ha una gemella vuota in
  `src/release`. Il file per Maestro `10` si rigenera con `.\gradlew.bat testDebugUnitTest --tests "it.pinnella.spicci.debug.*"`
  (esce in `appuild\maestro\spicci-5000.json`). Nei YAML di Maestro il backslash va raddoppiato (`\.`).
- **Test e variante release (M7)**: `SampleDataTest` e `FiveThousandExpensesTest` usano `SampleData`, che sta solo in
  `src/debug`: `testReleaseUnitTest` (quindi `gradlew test`, `check`, `build`) non compila. Usare sempre
  `testDebugUnitTest`, come la CI. `FiveThousandExpensesTest` giudica la corsa più veloce su tre (il limite di 1 s è
  quello del criterio 11): a suite intera un picco del PC l'aveva portata a 1,9 s; se fallisce a vuoto in CI rilanciare.
  `SampleDataTest` usa `LocalDate.now()` per generare il file di Maestro: eccezione ammessa, solo in un test.
- **Finestre e menu nei test (M9)**: `DropdownMenu` e finestre non seguono la densità cambiata dal test, quindi uno screenshot al
  200% del menu inganna. Un salvataggio fatto di due scritture vuole `compose.waitForIdle()` dentro la condizione di `waitUntil`.
- **Report, scheda Mesi (M9)**: si apre sull'ultimo mese completo; per il mese corrente toccare `report_month_bar_<aaaa-mm>`.
