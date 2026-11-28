# Spicci — Stato dei lavori

Aggiornato il 28 novembre 2026, fine sessione M2 (collaudata).

## Dove siamo

**Tappa M2 (Spesa completa): completata e collaudata dall'utente il 28/11/2026 ("Tutto ok"), sulla versione 0.3.1.**
Prossima tappa: M3 (Budget e Home). Si parte solo con il via dell'utente.
M1 è stata collaudata il 28/11/2026 ("Tutto ok"), M0 il 17/11/2026 ("Tutto ok").

**Fino a M4 l'app si usa solo con dati di prova** (il backup arriva in M4).

**Collaudo M2, primo giro (28/11/2026): un problema segnalato dall'utente.**
"Per modificare l'importo devo prima cancellare la cifra": in Modifica (e in Duplica) il primo tasto aggiungeva cifre
all'importo esistente. Corretto: dopo il precaricamento il **primo tasto numerico o la virgola scrive un importo
nuovo** ("2", "0" su 18,30 € dà 20 €); il tasto cancella invece corregge l'importo mostrato; dal secondo tasto il
tastierino funziona come sempre. Nuova spesa non cambia. Regola in `ExpenseEditorViewModel.onKey`
(`replaceAmountOnType`, salvato anche in `SavedStateHandle`), 6 test ViewModel e 1 test Compose; flusso `03` aggiornato.
APK `versionCode 4`, `versionName 0.3.1` (correzione dentro M2), installato sopra la 0.3.0 con i dati dell'utente
intatti; poi, con il suo permesso, i flussi Maestro hanno azzerato i dati e l'app è stata lasciata vuota per il collaudo.
Verifiche dopo la correzione: 165 test JVM, lint, permessi, 4/4 flussi Maestro sull'APK release, firma verificata.

Consegna iniziale di M2: l'APK release firmato (`versionCode 3`, `versionName 0.3.0`) era stato installato **sopra M1 senza azzerare i dati** sul
telefono virtuale `Medium_Phone_API_37.0`: le due spese "Spesa" del collaudo M1 (ven 27 nov, 57,00 €) ci sono ancora
e si aprono in Modifica. Impronta della firma verificata: uguale a quella della sezione Firma.
Prima prova (12:16): installazione sopra M1, dati intatti e spese di M1 apribili in Modifica (screenshot prima e dopo).
Poi i flussi Maestro hanno azzerato i dati; il telefono era stato salvato prima nell'istantanea `m1_dati`. Dopo un arresto
del telefono virtuale e due riavvii (vedi Problemi) il disco è tornato allo stato di `m1_dati` e l'APK finale è stato
installato di nuovo sopra M1 (`versionCode` 2 → 3): dati presenti, controllati con uno screenshot.

Verifiche di uscita M2 (`docs/sessioni/M2.md`):

| Verifica | Esito |
| --- | --- |
| Test del dominio, dei repository e dei ViewModel | Verdi: 158 test JVM in tutto (68 a fine M1) |
| Query "più usate" | Verdi: `ExpenseEditingTest.categoryUsageCountsTheLastNinetyDaysOnly` (confine dei 90 giorni), `categoriesAreOfferedMostUsedFirst`, `subcategoryUsageIgnoresExpensesWithoutSubcategory`; regola pura in `MostUsedTest` |
| Ultimo metodo usato | Verdi: `ExpenseEditingTest.lastMethodIsTheOneOfTheMostRecentlyCreatedExpense`, `archivedMethodIsSkipped`, `ExpenseEditorViewModelTest.lastUsedMethodIsProposed` |
| Sottocategoria che appartiene alla categoria | Verdi: `ValidationTest.subcategoryMustBelongToTheChosenCategory`, `ExpenseEditingTest.subcategoryOfAnotherCategoryIsRefused`, `editWithASubcategoryOfAnotherCategoryIsRefused`, `ExpenseEditorViewModelTest.changingCategoryClearsTheSubcategory` |
| Annulla che ripristina la spesa identica | Verdi: `ExpenseEditingTest.undoPutsBackTheIdenticalExpense`, `undoAfterAnotherExpenseKeepsBothAndTheOldId` |
| Duplica con data di oggi | Verdi: `ExpenseEditorViewModelTest.duplicateTakesTodaysDateAndSavesANewExpense` (originale del 3 ottobre) |
| Test Compose UI: Modifica, Elimina e Annulla, Duplica | Verdi: `ExpenseEditFlowTest` (9 test, compresi Annulla dopo una nuova spesa e scadenza dei 10 secondi) |
| Maestro `01`, `02`, `03_modifica_elimina_annulla`, `04_duplica` sull'APK release | Verdi (04 rilanciato da solo dopo un arresto del telefono virtuale, vedi Problemi) |
| Lint e controllo dei permessi | Verdi in locale (lint: solo l'avviso su Gradle 9.9.3 e quello già noto sui cambi di lingua) |
| CI | Verde: GitHub Actions run 46141311491 (fine lavori) e 46146196513 (dopo le correzioni della revisione) |
| `versionCode 3`, `versionName 0.3.0` | Sì; dopo il primo collaudo `versionCode 4`, `versionName 0.3.1` |
| Schermate confrontate con i mockup, chiaro e scuro | Sì, snackbar in scuro compreso (vedi "Confronto con i mockup (M2)") |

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
| kotlinx.serialization | 1.13.0 (solo `core`, per le chiavi di Navigation 3) |
| JUnit / Robolectric / androidx.test core / coroutines-test | 4.13.2 / 4.18.1 (da M2) / 1.7.0 / 1.11.0 |
| SDK | minSdk 34, compileSdk 37.1 (da M2: `compileSdk { version = release(37) { minorApiLevel = 1 } }`), targetSdk 37, Build Tools 36.0.0 |
| JDK | Java di Android Studio (JBR 25.0.4) in locale; Temurin 21 in CI (da M1: Robolectric con SDK 37 richiede Java 21); bytecode 17 |
| Azioni GitHub | checkout v7, setup-java v6, gradle/actions/setup-gradle v6, upload-artifact v7 |

Rilevate ma non ancora usate (da aggiungere quando servono, versioni del 17/11/2026): DataStore 1.3.0,
kotlinx.serialization-json 1.13.0, Reorderable 3.1.0, Turbine 1.2.1, Roborazzi 1.79.0.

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

## Cosa è stato fatto in M2

1. **Aggiornamenti di patch** (commit a parte): AGP 9.5.3, Compose BOM 2026.11.01, Lifecycle 2.11.1, Navigation 3 1.2.2,
   Robolectric 4.18.1. Il nuovo BOM richiede `compileSdk` 37.1: piattaforma SDK 37.1 installata con il permesso
   dell'utente; in CI AGP la scarica da solo. Il BOM porta Espresso 3.7.0, quindi i test Compose **non hanno più
   bisogno del ripiego `@Config(sdk = [35])`** e girano su Android 37, senza dipendenze in più.
2. **`formatEuro`**: spazio non separabile (U+00A0) prima di `€` e segno meno U+2212. Anche il testo del tastierino
   usa lo spazio non separabile. Test e flussi Maestro aggiornati (nei YAML: `" "` tra virgolette doppie).
3. **Dominio**: `Subcategory`, `PaymentMethod`; `ExpenseDraft` con sottocategoria, metodo e nota;
   `validateExpenseDraft(..., subcategoryOwnerId)` rifiuta una sottocategoria di un'altra categoria;
   `normalizeNote` (una riga, vuota = nessuna nota); `areNamesDistinct`; `AmountInput.fromCents` (testo con due
   decimali, `null` sopra 999.999,99 €); `orderByUse` e `mostUsedWindowStart` in `domain/calc/MostUsed.kt`.
4. **Dati**: query di uso per categoria e sottocategoria (conteggio delle spese dal primo giorno della finestra,
   ultimo `createdAt`), ultimo metodo attivo, `update`, `delete`, `restore` (stesso id e `createdAt`; gli id non si
   riusano grazie ad AUTOINCREMENT), sottocategorie create con la categoria o da sole, `PaymentMethodRepository`.
   **Schema del database invariato (versione 1)**: solo nuove query.
5. **Un solo editor** (`ui/expense/ExpenseEditorScreen.kt` e `ExpenseEditorViewModel.kt`, prima `NewExpense*`) con tre
   modi: Nuova spesa, Modifica (`EditExpenseKey`) e Duplica (`DuplicateExpenseKey`). Chip delle sottocategorie con
   "Aggiungi" (finestra con il nome; la sottocategoria si crea subito e resta anche se la spesa non si salva),
   chip del metodo con menu (metodi attivi più "Nessuno"), nota su una riga. Mentre si scrive la nota con la tastiera
   del telefono il tastierino dell'app si fa da parte e resta visibile Salva.
6. **Modifica** si apre toccando una riga della Home; titolo "Modifica spesa" allineato a sinistra, Duplica ed Elimina
   in alto a destra, pulsante "Salva modifiche". La categoria, la sottocategoria e il metodo della spesa restano
   visibili e scelti anche se archiviati.
7. **Elimina con Annulla**: eliminazione immediata, ritorno alla Home, snackbar "Spesa eliminata · Annulla" nello
   Scaffold radice (`UndoSnackbar.kt`) per 10 secondi (di più se il telefono chiede tempi lunghi per l'accessibilità).
   La spesa eliminata sta in `RecentlyDeleted` (in `AppContainer`). Sulle pagine a tutto schermo lo snackbar si
   nasconde ma il tempo corre; tornando su una scheda entro i 10 secondi ricompare per il tempo che resta.
   Il pulsante + sale sopra lo snackbar, come nel mockup.
8. **Duplica**: sostituisce Modifica con Nuova spesa precompilata, data di oggi. Categoria archiviata: nessuna categoria
   scelta e il messaggio "La categoria X è archiviata: scegline un'altra.". Metodo archiviato: si propone l'ultimo usato.
9. **Nuova categoria** con "Sottocategorie · facoltative": chip con la crocetta per toglierle, "Aggiungi" con la stessa
   finestra; nomi doppi rifiutati. Categoria e sottocategorie si creano in una sola transazione.
10. **Home**: seconda riga "Sottocategoria · Metodo"; senza nessuno dei due, la nota.
11. **Tema**: `inverseSurface`/`inverseOnSurface` e il colore esteso `inverseAccent` per "Annulla", anche in `tokens.json`.
12. **Icone nuove**: `ic_duplicate` (content_copy) e `ic_delete` (delete), Material Symbols Outlined dal repository Google.
13. **Test**: 90 test nuovi (dominio, repository, ViewModel, Compose). Flussi Maestro `03` e `04`.

Scelte fatte dove i documenti non dicevano tutto (da confermare nel collaudo, vedi Domande aperte):
- "Uso più recente" (F9, a parità di conteggio) = la spesa **inserita** più di recente (`createdAt`), a qualunque data.
  Il conteggio dei 90 giorni usa invece la **data** della spesa, oggi compreso (dal giorno oggi−89).
- Si può annullare **solo l'ultima** eliminazione: eliminarne un'altra entro 10 secondi rende definitiva la prima.
- Seconda riga della Home: sottocategoria e metodo, quelli che ci sono; la nota solo se mancano entrambi.
- Duplica da Modifica copia la spesa **salvata**: eventuali modifiche non salvate si perdono, come con la X.
- Chip del metodo senza metodo: "Nessun metodo". Nel menu la voce si chiama "Nessuno".
- Colore di "Annulla" nel tema scuro: `#00655c` (scelto dall'utente; `#73eedd` aveva contrasto 1,09:1).

## Revisione indipendente M2

Fatta da un sottoagente che aveva solo `docs/SPEC.md`, `docs/PIANO-TECNICO.md` e il diff. Nessun difetto bloccante,
nessun difetto sui calcoli. Ricontrollati da lui: importi solo `Long`, formato con U+00A0 e U+2212, finestra dei 90
giorni, ordine delle più usate, ultimo metodo, date senza fusi, testi tutti in `strings.xml`, schema invariato,
sottocategoria della categoria giusta su tre livelli (ViewModel, repository in transazione, chiave esterna composta).

| Segnalazione | Gravità | Correzione |
| --- | --- | --- |
| La nota poteva perdere lettere scrivendo in fretta: il campo veniva riallineato al ViewModel a ogni cambio | Da correggere | Il campo prende il testo dal ViewModel solo dopo il precaricamento di Modifica/Duplica (`noteRevision`). Test `prefilledNoteReachesTheFieldOnce` |
| Eliminazione o Annulla potevano interrompersi a metà se la schermata o l'attività si chiudevano in quell'istante: spesa eliminata senza Annulla, o Annulla perso | Da correggere | Salva, Elimina e il ripristino girano in `NonCancellable`; il ripristino parte subito (`UNDISPATCHED`). Duplica ed Elimina spenti mentre si salva o si carica |
| Un secondo Elimina entro 10 secondi chiude l'Annulla del primo | Da decidere con l'utente | Lasciato così (vedi Domande aperte) |
| "Uso più recente" è un'interpretazione | Da decidere con l'utente | Lasciato così (vedi Domande aperte) |
| Modifica di una spesa sparita nel frattempo: si chiude senza messaggio | Minore | Lasciato: oggi non può succedere (un solo editor aperto). Da rivedere se arrivano altre vie di eliminazione |
| Tasti premuti mentre Modifica/Duplica legge la spesa venivano sovrascritti | Minore | Input ignorato durante il caricamento |
| Salva subito dopo un ripristino del processo poteva dire "Scegli di nuovo la sottocategoria" a torto | Minore | Prima della prima lettura il controllo resta al repository. Test `saveBeforeTheFirstReadLeavesTheSubcategoryCheckToTheRepository` |
| In Modifica, la categoria archiviata della spesa spariva dopo averne scelta un'altra | Minore | Resta nella riga finché la schermata è aperta (anche sottocategoria e metodo). Test `editLetsTheUserGoBackToTheArchivedCategory` |
| `restore` non ricontrolla i riferimenti: in M5, eliminando una categoria o un metodo senza spese mentre la sua unica spesa aspetta l'Annulla, il ripristino fallirebbe | Futuro (M5) | Annotato in "Cose da sapere per M3 e oltre" |
| Mancavano test sulla seconda riga e sul tempo rimasto dell'Annulla | Minore | `ExpenseDetailsTest`, `UndoTimeLeftTest`; il tempo rimasto ora è la funzione pura `undoTimeLeft` |
| Stile: lo snackbar scrive nel repository senza un ViewModel | Osservazione | Lasciato: è un effetto della radice, non tocca i DAO |

Nessun difetto aperto su calcoli e dati.

## Confronto con i mockup (M2)

Screenshot dal telefono virtuale (Maestro `takeScreenshot`), in chiaro e in scuro, di: Nuova categoria con
sottocategorie, Nuova spesa con sottocategorie e metodo, Home con le due righe, Modifica spesa, Home dopo
un'eliminazione con lo snackbar. Corrispondono a `nuova-categoria.html`, `nuova-spesa-a.html`, `home.html`,
`modifica-spesa.html` e `home-spesa-eliminata.html`. Differenze volute:
- Snackbar: colori dai ruoli `inverse*` (chiaro `#2f3036`/`#f0f0f7`, azione `#69e5d5`; scuro `#e2e2e9`/`#2f3036`, azione
  `#00655c`) invece del `#1A1B20` del mockup, come da istruzioni M2.
- Nuova spesa ha il chip "Aggiungi" dopo le sottocategorie (non c'è nel mockup, chiesto dalle istruzioni M2).
- In Nuova categoria i chip delle sottocategorie hanno una crocetta per toglierle.
- Restano le differenze di M1: niente scheda del budget né frecce del mese (M3), 25 icone.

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
  screenshot Maestro. Roborazzi resta previsto per le varianti della Home (M3).
- **Icona dell'app:** è ancora quella standard di Android, mancando un'icona nei documenti di design.
- **R8 spento** fino a M7, come da tabella milestone. Nei comandi chiave del piano `assembleRelease` è indicato "con R8".
- **`versionName`:** schema scelto `0.<tappa+1>.0` (M0 = 0.1.0, M1 = 0.2.0…, M7 = 1.0.0); una correzione durante il
  collaudo aumenta l'ultima cifra (M2: 0.3.1) e il `versionCode`.
- **`android init`** ha installato la skill `android-cli` anche nelle cartelle di altri assistenti
  (`.gemini`, `.codex`, `.cursor`, …) dell'utente. Effetto collaterale innocuo, segnalato.

## Cose da sapere per M3 e oltre

- **Il database esiste sul telefono** (versione 1, invariata in M2). Ogni modifica dello schema: versione 2, migrazione,
  test di migrazione, schema esportato. Mai migrazioni distruttive.
- L'editor delle spese è uno solo per tre modi (`EditorMode`). La bozza è in `SavedStateHandle` (chiavi `amount`,
  `dateEpochDay` solo se scelta, `categoryId`, `subcategoryId`, `paymentMethodChosen`, `paymentMethodId`, `note`,
  `archivedCategoryId`, `kept*`, `prefilled`).
- La Home in M3 riceve scheda del budget e selettore del mese: il pulsante + ha già lo spostamento per lo snackbar
  (`snackbarShown`), e `UndoDeleteEffect` sta nella radice.
- **M5**: prima di permettere l'eliminazione di categorie o metodi senza spese, controllare che non ci sia una spesa in
  attesa di Annulla che li usa (`RecentlyDeleted`), altrimenti il ripristino fallisce.
- **M4**: `AmountInput.fromCents` restituisce `null` sopra 999.999,99 €: un import con un importo così grande si aprirebbe
  in Modifica con importo vuoto. Il validatore del backup dovrà decidere se accettarli.
- Il calendario Material legge le etichette per l'accessibilità (es. "Friday, November 27, 2026") nella lingua del
  telefono, non in italiano, anche se a schermo è italiano. Sul telefono virtuale (inglese) si vede; su un telefono in
  italiano no. Il flusso `04` cerca il giorno in modo indipendente dalla lingua.
- Nei test dei ViewModel su Room: cancellare `viewModelScope` dei ViewModel creati prima di `db.close()`, altrimenti
  le letture ancora attive lanciano "Connection pool is closed" e fanno fallire un test successivo a caso.
- Finestre di dialogo e menu sono finestre a sé: serve `testTagsAsResourceId` anche lì perché Maestro veda gli id.
- Nei test Robolectric il vecchio `OutlinedTextField(value, onValueChange)` dentro un `AlertDialog` non diventa mai
  "idle": usare la versione con `TextFieldState` (come in `SubcategoryNameDialog`).
- In Maestro `hideKeyboard` preme Indietro: se la tastiera è già chiusa, chiude la schermata. Per chiudere la tastiera
  dopo la nota, toccare l'importo (`id: amount`).
- Nei flussi Maestro le selezioni si verificano con `checked: true`; i flussi partono con `clearState: true`.
- Con il telefono virtuale acceso, compilare può lasciare poca memoria: in M2 l'emulatore si è chiuso due volte
  (una durante un flusso, una da solo dopo la consegna). Riaccenderlo a freddo con `-no-snapshot-load` funziona.
- L'istantanea temporanea `m1_dati` è stata cancellata dopo il collaudo M2.
- Per provare un aggiornamento senza perdere i dati e far girare anche Maestro (che li azzera): prima l'aggiornamento e
  il controllo, poi Maestro; oppure Maestro prima, sull'APK nuovo, e l'aggiornamento finale da una copia dei dati.
  Non affidarsi alle istantanee del telefono virtuale.

## Domande aperte all'utente

Le due domande su F9 e Annulla sono rimaste senza risposta nel collaudo M2 ("Tutto ok"): il comportamento attuale resta
finché l'utente non dice altro. Riproporle all'inizio di M3.

- **F9, "uso più recente"**: ora vince la spesa inserita più di recente, anche se con una data vecchia. Va bene, o deve
  contare la data della spesa?
- **Annulla**: si può annullare solo l'ultima eliminazione. Va bene?
- Accanto al keystore c'è un file `spiccipswd`, mai aperto dall'agente. Consigliato di non tenere la password accanto
  alla chiave: decide l'utente.

## Cosa deve provare l'utente (collaudo M2)

Sul telefono virtuale, già acceso, con la versione 0.3.1 e l'app vuota (dati cancellati dai flussi automatici, con il
permesso dell'utente). **Usa solo dati di prova.**

1. Apri **Spicci**: la Home è vuota ("Ancora nessuna spesa a novembre").
2. Tocca **+**. Scrivi un importo, scegli una categoria. Sotto compaiono le sue sottocategorie e il chip **Aggiungi**:
   toccalo, scrivi per esempio "Supermercato" e conferma. La nuova sottocategoria è già scelta.
3. Tocca il chip del metodo di pagamento (accanto a "Oggi"): scegli **Carta**. Prova anche **Nessuno**.
4. Tocca **Aggiungi una nota** e scrivi qualcosa: compare la tastiera del telefono e il tastierino dell'app si fa da parte.
   Premi Indietro una volta: si chiude solo la tastiera. Tocca **Salva**.
5. Sulla Home la riga ha la seconda riga "Supermercato · Carta" (o la nota, se non hai scelto né sottocategoria né metodo).
6. Fai un'altra spesa: il metodo proposto è quello usato per ultimo.
7. Tocca una riga: si apre **Modifica spesa** con tutto compilato. **Scrivi subito il nuovo importo** con il
   tastierino: sostituisce quello vecchio senza doverlo cancellare (il tasto cancella, se lo premi per primo,
   corregge invece l'ultima cifra). Cambia anche la data (perfino al mese scorso) e tocca **Salva modifiche**:
   la Home si aggiorna (una spesa spostata a ottobre sparisce da novembre).
8. Apri una spesa e tocca il **cestino**: torni subito alla Home con "Spesa eliminata · **Annulla**". Tocca Annulla
   entro 10 secondi: la spesa torna uguale. Riprova senza toccare Annulla: dopo circa 10 secondi sparisce del tutto.
9. Elimina una spesa, poi tocca subito **+**, salva un'altra spesa e torna alla Home entro 10 secondi: Annulla c'è ancora.
10. Apri una spesa e tocca **Duplica** (le due pagine): si apre "Nuova spesa" con gli stessi dati e la data **Oggi**.
    Cambia qualcosa e salva: ci sono due spese, l'originale è intatta.
11. Crea una **Nuova categoria** con una o due sottocategorie (tasto Aggiungi; la crocetta le toglie). Prova a mettere
    due volte lo stesso nome: l'app lo dice.
12. Le categorie più usate negli ultimi 90 giorni vengono per prime nella riga di Nuova spesa.
13. Cambia il tema del telefono in **scuro** e ricontrolla Nuova spesa, Modifica, la Home e lo snackbar dopo un'eliminazione.
14. Rispondi, se vuoi, alle due domande aperte qui sopra (uso più recente, Annulla solo dell'ultima eliminazione).
