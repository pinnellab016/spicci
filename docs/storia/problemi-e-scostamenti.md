# Problemi incontrati e scostamenti dal piano (M0–M5)

Spostato da `docs/STATO.md` il 30/11/2026. Da leggere quando un problema sembra già visto.

## Problemi incontrati e come sono stati risolti

| Problema | Soluzione |
| --- | --- |
| M5: Maestro `05` rosso l'ultimo giorno del mese ("Resta 1 giorno" non accettato dall'espressione del flusso) | Espressione corretta: accetta singolare e plurale |
| M5: Maestro `01` rosso una volta sulla 0.6.1: la pagina Nuova categoria si è chiusa da sola dopo la scrittura del nome | Rilanciato da solo: verde. Probabile intoppo della tastiera del telefono virtuale; da tenere d'occhio se si ripete |
| M5: un test Compose nuovo chiudeva il database mentre la pagina lo leggeva ancora ("Database is closed") | Regola esterna che chiude il database dopo la regola Compose (`ListPagesFlowTest`, `ListScreenshotTest`) |
| M4: CI rossa su `ExpenseEditFlowTest.duplicateOpensACopyDatedToday` (copia senza nota) | Difetto vero dell'app, vedi "Difetto trovato in M4 nel codice di M2" |
| M4: CI rossa una volta su `ViewModelClockTest` ("Dispatchers.Main is used concurrently with setting it"), test di M2 non toccato; in locale verde | Corsa già latente: un ViewModel del test non veniva fermato e gli altri erano cancellati senza aspettarli, così una lettura dal database ancora in corso tornava su Main mentre il test lo ripristinava. Ora `stopViewModels` cancella e aspetta la fine di tutti i ViewModel prima di chiudere il database |
| M4: il lettore JSON di kotlinx accetta in silenzio una chiave ripetuta (vale l'ultima) | Controllo apposito `hasRepeatedKey` prima di leggere i campi; test `repeatedKeyIsRefused` |
| M4: Kotlin dava "Return type mismatch: expected Nothing" su `withWriteTransaction { … }` dentro un `try` con `return@withContext` nel `catch` | Tipo esplicito: `withWriteTransaction<Unit> { … }` |
| M4: script Python su Windows riscrivevano i file con fine riga CRLF | Aprire i file con `newline=''`; il repository vuole LF (`.gitattributes`) |
| M4: in Git Bash `adb shell cat /sdcard/…` diventava `C:/Program Files/Git/sdcard/…` | `export MSYS_NO_PATHCONV=1` prima dei comandi `adb shell` con percorsi |
| M4: `FileOutputStream.write(array)` non passa da `write(array, off, len)` (test di scrittura interrotta) | Nel test si ridefiniscono entrambi |
| M3: in PowerShell `-Proborazzi.test.record=true` diventa il task ".test.record=true" | Parametro tra virgolette: `"-Proborazzi.test.record=true"` (in CI, con bash, va bene senza) |
| M3: Maestro, `tapOn: "Home"` ha toccato il tasto Home di Android e il flusso è uscito dall'app | Schede in basso con id `tab_home`, `tab_report`, `tab_settings`; i flussi usano gli id |
| M3: Maestro non trovava "Residuo del mese … 100,00 €" come testo unico | Maestro vede i testi separati con il loro id: il flusso controlla `id: budget_residual` |
| M3: test Compose, i tag dentro un blocco letto come uno solo non si trovano nell'albero unito | Si aspetta la scheda (`budget_card`) e si legge il tag con `useUnmergedTree = true` |
| M3: "System UI isn't responding" sul telefono virtuale subito dopo l'installazione | Toccato "Wait", app riaperta: dati intatti |
| M3: un comando Gradle lanciato con `-q` in background non dava segni di vita per molti minuti | Fermato e rilanciato in primo piano da PowerShell: compilazione in 1 minuto |
| M2: Compose BOM 2026.11.01 chiede `compileSdk` 37.1 ("requires ... version 37.1 or later") | Piattaforma SDK 37.1 installata con il permesso dell'utente; `compileSdk { version = release(37) { minorApiLevel = 1 } }` (sintassi dalla documentazione ufficiale) |
| M2: test Compose bloccati ("Compose did not get idle") aprendo la finestra della sottocategoria | Il vecchio `OutlinedTextField(value, ...)` dentro un `AlertDialog` non si ferma mai sotto Robolectric: passato alla versione con `TextFieldState` |
| M2: Maestro non trovava gli id nella finestra della sottocategoria | Le finestre di dialogo e i menu sono radici a sé: `testTagsAsResourceId` anche lì |
| M2: Maestro, il giorno di ieri nel calendario non si trovava toccando "27" | Le celle hanno un'etichetta lunga nella lingua del telefono ("Friday, November 27, 2026"): espressione che cerca il numero seguito dall'anno |
| M2: Maestro `hideKeyboard` chiudeva Nuova spesa | Preme Indietro anche senza tastiera aperta: nei flussi si tocca l'importo per chiudere la tastiera |
| M2: il telefono virtuale si è chiuso durante il flusso 04 (errori grafici, poca memoria dopo una compilazione) | Riacceso, flusso 04 rilanciato da solo: verde. L'istantanea `m1_dati` non è stata toccata |
| M2: dopo l'arresto, avvio dall'istantanea `m1_dati` bloccato ("device offline" per oltre 10 minuti); caricata a telefono acceso, sistema non rispondente | Telefono spento a forza e avviato a freddo (`-no-snapshot-load`): è ripartito con il disco di `m1_dati`. Le istantanee di questo telefono virtuale non sono affidabili con poca RAM: meglio non usarle |
| M2: strumenti di scrittura dei file che trasformavano ` ` (sed/perl con `\u`, scrittura diretta) | Nei test si usa la costante `NO_BREAK_SPACE`; nei YAML `" "` |
| M1: avviso di Room, chiave esterna composta della spesa senza indice | Indice `(subcategoryId, categoryId)` al posto di `(subcategoryId)`: copre la chiave e serve anche le ricerche per sottocategoria |
| M1: test Compose, Espresso 3.5 (portato da `ui-test-junit4`) chiama `InputManager.getInstance()`, assente nell'API 37 | Test Compose con `@Config(sdk = [35])`, il ripiego previsto dal piano. Gli altri test restano sull'SDK predefinito |
| M1: CI rossa, "Android SDK 37 requires Java 21 (have Java 17)" nei test Robolectric | CI portata a Temurin 21; in locale Gradle usa già Java 25. Bytecode sempre 17 |
| M1: Robolectric simula uno schermo di 320×470 dp: tastierino e Salva fuori schermo | Test Compose con `qualifiers = "w390dp-h844dp-port"`, le misure dei mockup |
| M1: Maestro, primo flusso fallito per la finestra "System UI isn't responding" subito dopo l'accensione | Problema del telefono virtuale, non dell'app: rilanciato, verde |
| M1: Maestro non vede `selected` sulle categorie | Compose espone la selezione come `checked`: il flusso usa `checked: true` |
| M1: calendario in inglese sul telefono virtuale | `WithItalianLocale` attorno al dialogo e dentro il dialogo (che ha una configurazione sua) |
| SDK incompleto all'inizio (setup di Android Studio interrotto) | Android Studio lo ha completato da solo |
| `android emulator start` rinuncia dopo 300 s con poca RAM libera | Avvio diretto con `emulator.exe -no-snapshot-load` (74 s a freddo) |
| GitHub CLI: installer MSI fallito due volte (errore 1603, poi file bloccato) | Terzo tentativo: zip portatile ufficiale con impronta verificata |
| Icone Material: `?attr/colorControlNormal` inesistente senza AppCompat | Rimosso l'attributo `tint`: il colore lo dà Compose |
| Plugin Room 3: la guida KMP mostra il blocco `room { }` | Il plugin registra l'estensione `room3` (letto nel bytecode del plugin) |
| Room 3 + Robolectric su Windows, tentativo 1: `UnsatisfiedLinkError: no sqliteJni` (la variante Android del driver non ha la libreria per Windows) | Tentativo 2, primo ripiego del piano: `testImplementation` di `sqlite-bundled-jvm`. Passa |
| Su Windows, la copia di `sqlite-bundled-jvm` trasformata da Gradle non contiene la libreria Linux | Il jar originale la contiene; in CI (Linux) il test passa |
| Prima creazione del keystore non riuscita (probabile sintassi cmd/PowerShell) | Comando ridato in entrambe le forme; seconda volta riuscita |

## Scostamenti dal piano

- **M1, Roborazzi non ancora aggiunto:** il confronto con i mockup è stato fatto con screenshot dal telefono virtuale
  (Maestro `takeScreenshot`). Roborazzi resta previsto dal piano per le varianti della Home (M3).
- **M1, Turbine non aggiunto:** i ViewModel sono provati con l'orologio che avanza e attese semplici, senza nuova dipendenza.
- **M1, ordine delle categorie per posizione**, come da istruzioni M1: "più usate" arriva in M2.

- **Cache di Gradle su D:** (`GRADLE_USER_HOME=D:\gradle-home`), scelta dell'utente per lo spazio su C:.
  Per questo le credenziali di firma stanno in `D:\gradle-home\gradle.properties` e non in `%USERPROFILE%\.gradle`.
- **GitHub CLI portatile** invece dell'installazione con winget.
- **Telefono virtuale** invece del telefono USB, scelta dell'utente nonostante la RAM sotto i 16 GB.
  Con l'emulatore acceso resta circa 1 GB libero: spegnerlo durante le compilazioni pesanti.
- **Test Room:** oltre a Robolectric serve `sqlite-bundled-jvm` tra le dipendenze di test.
  Google sconsiglia Robolectric per Room; il piano lo prevede e funziona.
- **Nessun JDK 17 locale:** Gradle gira sulla Java 25 di Android Studio, con bytecode 17.
  Il modello prevedeva `jvmToolchain(17)` con download automatico del JDK: tolto, per non installare nulla senza conferma.
- **Ruoli di colore assenti da `tokens.json`:** `background`=`surface`, `onBackground`=`onSurface`,
  `surfaceVariant`=`surfaceContainerHighest`, `surfaceTint`=`primary`. Da M2 `inverseSurface`, `inverseOnSurface` e il
  colore esteso `inverseAccent` sono in `tokens.json` e nel tema (snackbar).
- **M2, Turbine e Roborazzi ancora non aggiunti:** ViewModel provati con attese semplici, confronto con i mockup con
  screenshot Maestro. **Da M3 Roborazzi c'è** (varianti della Home, Impostazioni, Budget mensile); Turbine no.
- **M3, totale della Home:** somma in Kotlin delle spese del mese già lette per l'elenco, non la query dei totali per
  `(giorno, categoria)` del piano (§4), che ancora non esiste: da allineare in M6.
- **M3, screenshot sull'app vera:** gli screenshot Roborazzi usano `AppScaffold` con database in memoria invece di
  uno stato finto, così mostrano anche barra in basso e snackbar.
- **M4, lettura del file senza DTO `@Serializable`:** il piano dice "decodificare nei DTO"; i DTO ci sono (classi Kotlin
  semplici), ma si riempiono a mano dall'albero JSON invece che con il plugin di serializzazione, per poter rifiutare
  numeri tra virgolette, esponenti, chiavi ripetute e date scritte in forma diversa.
- **Icona dell'app:** è ancora quella standard di Android, mancando un'icona nei documenti di design.
- **R8 spento** fino a M7, come da tabella milestone. Nei comandi chiave del piano `assembleRelease` è indicato "con R8".
- **`versionName`:** schema scelto `0.<tappa+1>.0` (M0 = 0.1.0, M1 = 0.2.0…, M7 = 1.0.0); una correzione durante il
  collaudo aumenta l'ultima cifra (M2: 0.3.1) e il `versionCode`.
- **`android init`** ha installato la skill `android-cli` anche nelle cartelle di altri assistenti
  (`.gemini`, `.codex`, `.cursor`, …) dell'utente. Effetto collaterale innocuo, segnalato.
