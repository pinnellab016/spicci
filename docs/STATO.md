# Spicci — Stato dei lavori

Aggiornato il 28 novembre 2026, fine sessione M1.

## Dove siamo

**Tappa M1 (Inserimento): completata e collaudata dall'utente il 28/11/2026 ("Tutto ok").**
Prossima tappa: M2 (Spesa completa). Si parte solo con il via dell'utente.
M0 è stata collaudata il 17/11/2026 ("Tutto ok").

**Fino a M4 l'app si usa solo con dati di prova** (il backup arriva in M4).

L'APK release firmato (`versionCode 2`, `versionName 0.2.0`) è installato sopra M0 sul telefono virtuale
`Medium_Phone_API_37.0`, con i dati dell'app azzerati per provare il primo avvio.
Impronta della firma verificata: uguale a quella della sezione Firma.

Verifiche di uscita M1 (`docs/sessioni/M1.md` e piano, sezione 7):

| Verifica | Esito |
| --- | --- |
| Test del dominio e dei repository | Verdi: 68 test JVM in tutto |
| Test dei 50 importi (criterio 4) | Verde: `ExpenseRepositoryTest.fiftyExpensesAddUpToTheHandWrittenTotal`, totale 2.502,08 € sommato a mano (ricontrollato dal revisore) |
| Cambio di fuso sui giorni 31 e 1 (criterio 5) | Verde: `ExpenseRepositoryTest.timeZoneChangeDoesNotMoveExpensesBetweenMonths` e `ViewModelClockTest.homeMonthFollowsTheClockZoneAndExpensesKeepTheirDay` |
| Due tocchi dopo l'importo (criterio 2) | Verde: `ExpenseEntryFlowTest.twoTapsAfterTheAmount` |
| Primo avvio senza uscire dall'inserimento (criterio 3) | Verde: `ExpenseEntryFlowTest.firstLaunchCreatesACategoryWithoutLeavingTheEntry` |
| Maestro `01_primo_avvio`, `02_spesa_rapida` sull'APK release | Verdi |
| Lint e controllo dei permessi | Verdi in locale (lint: solo avvisi su versioni più recenti delle librerie) |
| CI | Verde: GitHub Actions run 46079531026 (commit con JDK 21; il run precedente era rosso per Java 17, vedi Problemi) |
| `versionCode 2`, `versionName 0.2.0` | Sì |
| Schermate confrontate con i mockup, chiaro e scuro | Sì, con screenshot dal telefono virtuale (vedi "Confronto con i mockup") |

## Versioni fissate

Riconfermate il 17/11/2026 su Google Maven, Maven Central e note di rilascio di AGP. Sono tutte in `gradle/libs.versions.toml`, tranne Gradle, che sta nel wrapper.

| Voce | Versione |
| --- | --- |
| Android Gradle Plugin (Kotlin integrato) | 9.5.1 |
| Gradle (wrapper) | 9.6.0, predefinita per AGP 9.5; lint segnala la 9.9.1, lasciata apposta |
| Kotlin | 2.4.21 (verificato con `buildEnvironment`: AGP porta 2.2.10, la versione effettiva sale a 2.4.21) |
| KSP | 2.3.14 (da KSP 2.3 la versione non dipende più da Kotlin) |
| Compose BOM | 2026.09.00 |
| Room 3 | 3.0.3 (plugin Gradle `androidx.room3`, blocco `room3 { }`) |
| SQLite bundled (e `-jvm` per i test) | 2.7.1 |
| Navigation 3 | 1.2.1 |
| Lifecycle | 2.11.0 (`runtime-compose`, `viewmodel-compose`, `viewmodel-navigation3`) |
| Compose UI test (dal BOM) | `ui-test-junit4` nei test, `ui-test-manifest` in debug |
| Activity Compose | 1.13.0 |
| Core KTX | 1.19.1 |
| kotlinx.serialization | 1.13.0 (solo `core`, per le chiavi di Navigation 3) |
| JUnit / Robolectric / androidx.test core / coroutines-test | 4.13.2 / 4.18 / 1.7.0 / 1.11.0 |
| SDK | minSdk 34, compileSdk 37, targetSdk 37, Build Tools 36.0.0 |
| JDK | Java di Android Studio (JBR 25.0.4) in locale; Temurin 21 in CI (da M1: Robolectric con SDK 37 richiede Java 21); bytecode 17 |
| Azioni GitHub | checkout v7, setup-java v6, gradle/actions/setup-gradle v6, upload-artifact v7 |

Rilevate ma non ancora usate (da aggiungere quando servono, versioni del 17/11/2026): DataStore 1.3.0,
kotlinx.serialization-json 1.13.0, Reorderable 3.1.0, Turbine 1.2.1, Roborazzi 1.79.0.

Il 27/11/2026 lint segnala versioni più recenti (AGP 9.5.3, Compose BOM 2026.11.01, Lifecycle 2.11.1,
Navigation 3 1.2.2, Robolectric 4.18.1, Gradle 9.9.3). Non aggiornate a metà tappa: valutarle a inizio di una tappa.

## Ambiente del PC

- Windows 11, RAM 15,2 GB (sotto i 16 GB consigliati per l'emulatore), disco C: con circa 20 GB liberi.
- Android Studio 2026.2.2; SDK in `%LOCALAPPDATA%\Android\Sdk` con platform 37, Build Tools 36.0.0 e Platform-Tools.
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

## Cosa è stato fatto in M1

1. **Schema completo del database, ancora versione 1** (`data/db/Entities.kt`): le cinque tabelle del piano con chiavi
   esterne (RESTRICT dalla spesa, CASCADE da sottocategoria a categoria, chiave composta sottocategoria+categoria),
   indice unico `(id, categoryId)` e indici. Schema rigenerato in `app/schemas/.../1.json`.
   **Da qui l'APK apre il database: ogni modifica allo schema vuole versione nuova, migrazione e test.**
2. **Seed** di Contanti, Carta, Bonifico solo alla creazione del file (`SeedCallback`, nomi da `strings.xml`).
3. **`SpicciApp` e `AppContainer`**: database (`spicci.db`, driver bundled), repository e `Clock`.
   Il clock dell'app legge il fuso del telefono a ogni chiamata, così "oggi" segue un cambio di fuso.
4. **Dominio** (`domain/`): `formatEuro`, `AmountInput` (tetto 999.999,99 €), `validateExpenseDraft`,
   `isNameAvailable`/`normalizeName`, `groupByDay`, `YearMonth.dayRange()`. Test con casi limite.
5. **Nuova spesa** (`ui/expense/`): tastierino dell'app, importo, chip della data (calendario senza date future,
   sempre in italiano), riga scorrevole delle categorie per posizione con "Nuova" in fondo, Salva.
   La data è oggi salvo scelta: se non è stata scelta, a Salva vale l'oggi del momento (bozza aperta a mezzanotte).
   Errori spiegati sopra il tastierino ("Scrivi un importo maggiore di zero.", "Scegli una categoria.").
6. **Nuova categoria** (`ui/category/`): nome, dieci colori, 25 icone, senza sottocategorie. Colore proposto a rotazione.
   Al ritorno la categoria creata è selezionata e la bozza è intatta (ViewModel sul back stack + `SavedStateHandle`).
7. **Home** (`ui/home/`): titolo del mese, spese del mese per giorno (Oggi/Ieri/data, totale del giorno), stato vuoto,
   pulsante + con il colore `accent`. Niente scheda del budget né selettore del mese (M3).
8. **Navigazione**: Nuova spesa e Nuova categoria a tutto schermo, senza barra in basso; ViewModel legati alla pagina
   con `rememberViewModelStoreNavEntryDecorator`. `testTagsAsResourceId = true` sulla radice.
9. **Icone**: 25 icone di categoria + 1 generica (chiave sconosciuta) + 5 di interfaccia, Material Symbols Outlined
   dal repository ufficiale Google, come vector drawable. Le chiavi salvate nel database sono in `CategoryIcon`.
10. **Test**: dominio, Room (vincoli, seed, unicità, 50 importi, fuso), ViewModel con orologio che avanza,
    Compose UI su Robolectric. Flussi Maestro `01` e `02` in `.maestro/`.

## Revisione indipendente M1

Fatta da un sottoagente che aveva solo `docs/SPEC.md`, `docs/PIANO-TECNICO.md` e il diff. Nessun difetto bloccante.
Ricontrollati da lui a mano: importi solo in centesimi `Long`, formato `1.234,56 €`, date in epochDay senza fusi,
testi tutti in `strings.xml`, vincoli e indici del database, totale dei 50 importi.

| Segnalazione | Gravità | Correzione |
| --- | --- | --- |
| La data predefinita restava quella dell'apertura: bozza aperta il 30/11 alle 23:58 e salvata il 1/12 finiva a novembre | Da correggere | La data si memorizza solo se scelta; altrimenti segue l'oggi alla ripresa e al salvataggio. Test `ViewModelClockTest` |
| Un errore del database durante Salva o Crea categoria chiudeva l'app | Minore | Errore gestito: la bozza resta, compare un messaggio, si può riprovare |
| Test del primo avvio: l'attesa trovava subito il testo nel campo Nome | Minore | Attesa della chiusura di Nuova categoria e della categoria nella riga |
| Il test del fuso non toccava il "mese corrente" della Home | Minore | Nuovo test: stesso istante, novembre a Roma e ottobre a Los Angeles |
| Nessun test riapriva Nuova spesa dopo Salva o Chiudi | Minore | Due test: si riapre vuota (0 €, nessuna categoria, Oggi) |
| Il controllo del dominio cercava solo `LocalDate.now()` | Minore | Ora cerca ogni `now()` senza clock e il clock di sistema |

Nessun difetto aperto su calcoli e dati.

## Confronto con i mockup (M1)

Screenshot dal telefono virtuale in chiaro e in scuro di: Home vuota, Nuova spesa vuota e compilata, Nuova categoria,
calendario, Home con l'elenco. Corrispondono a `home-primo-avvio.html` (senza riquadro del budget), `nuova-spesa-a.html`
(senza sottocategorie, metodo e nota), `nuova-categoria.html` (senza sottocategorie) e `home.html` (senza scheda budget
e frecce del mese). Differenze volute:
- Nelle righe della Home manca la seconda riga "Sottocategoria · Metodo": quei campi arrivano in M2.
- Il titolo della Home non ha le frecce del mese (M3).
- Importo vuoto mostrato come "0 €" in grigio; mentre si scrive appare come digitato ("18,3 €"), salvato diventa "18,30 €".
- Nuova categoria ha 25 icone (5 righe) invece delle 10 del mockup; il piano ne prevede 30–40 in totale.
- Il calendario è quello di Material 3; era in inglese sul telefono virtuale (lingua inglese): ora è forzato in italiano.

## Cosa è stato fatto in M0

1. Controllo dell'ambiente e installazioni approvate dall'utente, una per una.
2. Repository git, primo commit con i documenti, collegamento a GitHub.
3. Progetto generato con `android create empty-activity` e poi allineato al piano.
   Kotlin integrato, nessun toolchain né foojay, `.debug` e "Spicci (debug)" per la build debug,
   HardcodedText come errore di lint.
4. Tema chiaro e scuro scritto a mano da `docs/design/tokens.json` (`ui/theme/`).
   Contiene i colori estesi (accento, 10 colori categoria) via `MaterialTheme.spicciColors`,
   la tipografia con `AmountStyles` (cifre tabellari), gli spazi e i raggi.
5. Navigation 3 con un solo back stack: Home sempre in fondo, le altre schede sopra (`ui/navigation/`).
   Barra in basso conforme ai mockup, con icone Material Symbols Outlined copiate come vector drawable.
6. Manifest: `allowBackup=false`, `dataExtractionRules` che esclude tutto, INTERNET rimosso con `tools:node="remove"`,
   orientamento verticale. Task `check<Variante>ManifestPermissions` scritto con l'API delle varianti (`SingleArtifact.MERGED_MANIFEST`).
7. Prova tecnica Room 3: tabella `payment_method` con il suo DAO, `AppDatabase` versione 1 e schema esportato in `app/schemas`.
   Test su database in memoria con Robolectric, più 3 test sulla logica delle schede.
8. Firma del release, workflow GitHub Actions, consegna sul telefono virtuale, comandi in `CLAUDE.md`.

## Problemi incontrati e come sono stati risolti

| Problema | Soluzione |
| --- | --- |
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
  `surfaceVariant`=`surfaceContainerHighest`, `surfaceTint`=`primary`. Gli `inverse*` restano quelli predefiniti di Material.
  Lo snackbar (M2) va colorato dal mockup `home-spesa-eliminata.html`: sfondo `#1A1B20`, testo `#F9F9FF`, azione `#69E5D5`.
- **Icona dell'app:** è ancora quella standard di Android, mancando un'icona nei documenti di design.
- **R8 spento** fino a M7, come da tabella milestone. Nei comandi chiave del piano `assembleRelease` è indicato "con R8".
- **`versionName`:** schema scelto `0.<tappa+1>.0` (M0 = 0.1.0, M1 = 0.2.0…, M7 = 1.0.0).
- **`android init`** ha installato la skill `android-cli` anche nelle cartelle di altri assistenti
  (`.gemini`, `.codex`, `.cursor`, …) dell'utente. Effetto collaterale innocuo, segnalato.

## Cose da sapere per M2

- **Il database ora esiste sul telefono** (versione 1). Ogni modifica dello schema: versione 2, migrazione, test di
  migrazione, schema esportato. Mai migrazioni distruttive.
- Nuova spesa servirà anche per Modifica e Duplica: oggi il ViewModel conosce solo la creazione. La bozza è in
  `SavedStateHandle` con le chiavi `amount`, `dateEpochDay` (solo se scelta), `categoryId`.
- La riga della Home ha già spazio per la seconda riga "Sottocategoria · Metodo" (mockup `home.html`).
- I test Compose devono girare con `@Config(sdk = [35], qualifiers = "w390dp-h844dp-port")` finché Espresso non viene
  aggiornato (si potrebbe fissare `espresso-core` più recente: da valutare con l'utente, è una dipendenza in più).
- Nei flussi Maestro le categorie selezionate si verificano con `checked: true`.
- I flussi Maestro partono con `clearState: true`: gli id delle categorie create partono da 1.
- La CI segnala che `ubuntu-latest` passa a Ubuntu 26: nessuna azione richiesta per ora.

## Domande aperte all'utente

- Accanto al keystore c'è un file `spiccipswd`, mai aperto dall'agente. Consigliato di non tenere la password accanto
  alla chiave: decide l'utente.

## Cosa deve provare l'utente (collaudo M1)

Sul telefono virtuale, già acceso con l'app installata e i dati azzerati. **Usa solo dati di prova.**

1. Apri **Spicci**. In alto c'è "Novembre 2026" e al centro "Ancora nessuna spesa a novembre". In basso a destra
   c'è il pulsante **+** turchese.
2. Tocca **+**. Si apre "Nuova spesa" senza barra in basso. Scrivi **18,30** con il tastierino dell'app
   (non compare la tastiera del telefono). Prova anche il tasto cancella.
3. Nella riga "Categoria" c'è solo **Nuova**. Toccala, scrivi un nome (per esempio "Alimentari"), scegli un colore
   e un'icona, tocca **Crea categoria**.
4. Torni a "Nuova spesa": l'importo è ancora **18,30 €** e la nuova categoria è già scelta (cerchio con il segno di spunta).
   Tocca **Salva**.
5. Sei sulla Home: c'è il gruppo "Oggi · ..." con il totale del giorno e la riga della spesa.
6. Spesa veloce: tocca **+**, scrivi un importo, tocca la categoria e poi **Salva**. Bastano questi due tocchi dopo
   l'importo. Se vuoi, cronometra: dall'apertura dell'app al salvataggio dovrebbero bastare 5 secondi.
7. Tocca **Salva** senza importo o senza categoria: compare un messaggio che dice cosa manca.
8. Tocca il chip **Oggi**: si apre il calendario in italiano; i giorni dopo oggi non si possono scegliere.
   Scegli ieri e salva: la Home mostra un gruppo "Ieri · ...".
9. Prova a creare una seconda categoria con lo stesso nome scritto in minuscolo: l'app dice che esiste già.
10. Chiudi Nuova spesa con la **X**: non viene salvato nulla.
11. Cambia il tema del telefono in **scuro** e ricontrolla Home, Nuova spesa e Nuova categoria.
12. Chiudi l'app e riaprila: le spese e le categorie sono ancora lì.
