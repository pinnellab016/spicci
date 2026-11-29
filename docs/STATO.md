# Spicci — Stato dei lavori

Aggiornato il 29 novembre 2026, M3 collaudata. Prossima tappa: M4.

## Dove siamo

**Tappa M3 (Budget e Home): completata e collaudata dall'utente il 29/11/2026 ("collaudo ok").** Versione 0.4.0
(`versionCode 5`). M4 non è ancora iniziata. M2 è stata collaudata il 28/11/2026 ("Tutto ok"), M1 il 28/11/2026, M0 il
17/11/2026.

**Fino a M4 l'app si usa solo con dati di prova** (il backup arriva in M4).

Consegna di M3: l'APK release firmato è stato installato **sopra la 0.3.1 senza azzerare i dati** sul telefono
virtuale `Medium_Phone_API_37.0` (nessun telefono collegato via USB in questa sessione): le tre spese di prova del
collaudo M2 (sab 28 nov, 77,50 €) erano ancora lì dopo l'aggiornamento, con la nuova scheda "Speso del mese ·
Nessun budget impostato" (screenshot prima e dopo). Impronta della firma verificata: uguale a quella della sezione
Firma. Poi, come previsto dalle istruzioni M3, i flussi Maestro hanno azzerato i dati: l'app è rimasta con i dati
dell'ultimo flusso (`06`). **Criterio 1 (spesa entro 5 secondi) verificato dall'utente il 29/11/2026 sul suo
telefono vero** con l'APK release 0.4.0, installato a mano dal file: "siamo sotto i 5 secondi, molto rapido". Sul
telefono vero ci sono solo dati di prova.

Verifiche di uscita M3 (`docs/sessioni/M3.md`):

| Verifica | Esito |
| --- | --- |
| Test del dominio con i casi limite | Verdi: `MonthSummaryTest` (mesi di 28, 29, 30, 31 giorni; primo e ultimo giorno; speso = budget; nessun budget; budget cambiato a metà mese; mese passato; residuo negativo; esempio di controllo 25,78 €; notte del cambio d'ora) e `ValidationTest.budgetAmountIsPositiveAndWithinTheKeypadLimit` |
| Test del repository, criterio 6 | Verdi: `BudgetRepositoryTest.changingTheBudgetMidMonthDoesNotTouchPastMonths` e altri 6 |
| Test dei ViewModel con orologio fisso, mezzanotte di fine mese | Verdi: `BudgetHomeViewModelTest` (17 test, tra cui `atMidnightAtTheEndOfTheMonthTheHomeMovesToTheNewMonth`, `aPastMonthPickedByTheUserStaysAcrossMidnight`, `aPageLeftOpenAcrossMidnightSavesIntoTheNewMonth`, `pickedMonthSurvivesTheViewModelBeingRecreated`) |
| Test Compose UI | Verdi: `BudgetHomeFlowTest` (5 test: Impostazioni → Budget → Home, Home senza budget, budget superato con testo, selettore del mese, mese che resta dopo Nuova spesa) |
| Maestro `05_budget_home`, `06_mesi_passati` sull'APK release, più `01`–`04` | Verdi, tutti e 6 nella stessa esecuzione |
| Screenshot Roborazzi registrati e confrontati | Sì, 19 immagini (vedi "Confronto con i mockup (M3)") |
| Lint e controllo dei permessi | Verdi in locale (lint: solo i due avvisi già noti) |
| CI | Verde: GitHub Actions run 46262003690 (con l'artefatto `screenshots`) |
| `versionCode 5`, `versionName 0.4.0` | Sì |
| Tutti i test JVM | 240 test verdi (165 a fine M2) |

## Cosa è stato fatto in M3

1. **Decisioni chiuse dopo M2** scritte in `docs/SPEC.md`, "Chiarimenti": "uso più recente" = spesa inserita più di
   recente; Annulla solo per l'ultima eliminazione.
2. **Dominio** (`domain/calc/MonthSummary.kt`): `budgetFor`, `remainingDays` (oggi incluso), `dailyAllowance`
   (per difetto al centesimo), `monthSummary`, `totalCents`; in `Days.kt` `millisUntilNextDay` (per aggiornare
   "oggi" a mezzanotte). Modello `Budget`; `isValidBudgetAmount` (maggiore di zero, al massimo 999.999,99 €).
3. **Dati**: `BudgetDao` (lettura e `@Upsert` di Room 3, dalla documentazione ufficiale) e `BudgetRepository`:
   `setFromCurrentMonth` scrive solo la riga del mese di oggi (`yyyymm`); i mesi passati non cambiano mai.
   **Schema del database invariato (versione 1)**: la tabella `budget` esisteva già.
4. **Budget mensile** (`ui/budget/`): pagina a tutto schermo con freccia Indietro, importo grande, nota "La modifica
   vale da novembre 2026. I mesi passati mantengono il loro budget.", tastierino dell'app (lo stesso componente di
   Nuova spesa) e Salva. Si apre con il budget in vigore; come in Modifica, il primo tasto scrive un importo nuovo.
   Zero o niente: "Scrivi un importo maggiore di zero.". La nota segue il mese anche a pagina aperta a mezzanotte.
5. **Impostazioni** (`ui/settings/`): una sola riga "Budget mensile" con l'importo in vigore o "Non impostato".
6. **Home** (`ui/home/`): frecce del mese ai lati del titolo (avanti spenta sul mese corrente, indietro senza limite);
   scheda del budget (`BudgetCard.kt`) con residuo grande, barra, Speso e Budget, "Restano N giorni · X € al giorno";
   budget superato in rosso con avviso "Budget superato di X €" e icona; senza budget il riquadro con "Imposta il
   budget" e, se ci sono spese, "Speso del mese". La scheda scorre con l'elenco.
7. **Mese mostrato**: salvato in `SavedStateHandle` (resta dopo rotazione, chiusura del processo e Nuova spesa).
   "Nessun mese scelto" vuol dire mese corrente: a mezzanotte di fine mese la Home passa da sola al mese nuovo (anche
   restando aperta, con un timer fino alla mezzanotte successiva); un mese passato scelto dall'utente resta.
8. **Icone nuove** (Material Symbols Outlined, repository Google): `ic_chevron_left`, `ic_chevron_right`,
   `ic_arrow_back`, `ic_info`, `ic_warning`. La riga delle Impostazioni usa `ic_cat_wallet`.
9. **Roborazzi 1.79.0** (plugin e due librerie di test, motivate dal piano): `HomeScreenshotTest`. La CI registra gli
   screenshot e li allega come artefatto `screenshots`, senza bloccare.
10. **Accessibilità**: barra di avanzamento letta come "Speso il N% del budget" e come indicatore di avanzamento;
    il titolo del mese viene annunciato quando cambia; avviso, riga dei giorni e nota sono letti come una frase sola.
11. Le schede in basso hanno gli id `tab_home`, `tab_report`, `tab_settings` (per Maestro).

Scelte fatte dove i documenti non dicevano tutto (accettate così con il collaudo del 29/11/2026, che non ha chiesto
modifiche):
- **Mese corrente oltre il budget**: restano "Restano N giorni" (senza "X € al giorno"), sotto l'avviso. F11 e il piano
  tolgono solo la quota; il mockup del budget superato è un mese passato e non mostra il caso. Suggerito dalla revisione.
- **Mese passato senza budget**: "Speso del mese X €" e "Nessun budget per questo mese", **senza** il pulsante "Imposta il
  budget" (il budget si imposta solo dal mese corrente in poi).
- **Mese corrente senza budget ma con spese**: sopra il riquadro "Nessun budget impostato" c'è "Speso del mese X €".
- **Mese passato senza spese**: "Nessuna spesa a ottobre", senza la frase "Tocca + per aggiungere la prima".
- **Percentuale letta ad alta voce**: arrotondata all'intero più vicino, ma mai 100% se il budget non è raggiunto né se
  è superato (99,96% → 99%, 100,3% → 101%), così concorda con l'avviso. La barra si riempie per millesimi, piena dal 100%.
- **Mese mostrato dopo un orologio tornato indietro** (cambio di fuso): mai oltre il mese corrente.

## Revisione indipendente M3

Fatta da un sottoagente che aveva solo `docs/SPEC.md`, `docs/PIANO-TECNICO.md` e il diff. **Nessun difetto sui calcoli**:
ricontrollati da lui quota per difetto con oggi incluso, ultimo giorno, mesi di 28–31 giorni e bisestili, barra,
budget del mese corrente contro i mesi passati (criterio 6), "superato" solo se speso > budget, mese della Home a
mezzanotte, dopo la rotazione e dopo Nuova spesa, testi tutti in `strings.xml`, niente `Double`/`Float` per il denaro,
niente `now()` senza orologio.

| Segnalazione | Gravità | Correzione |
| --- | --- | --- |
| Nel mese corrente oltre il budget sparivano anche i giorni rimanenti, che F11 chiede | Da correggere o chiedere | Restano "Restano N giorni" senza quota (scelta da confermare, vedi sopra). Test Compose e flusso `05` aggiornati |
| Flussi Maestro `05` e `06` non ancora nel commit al momento della revisione | Da completare | Fatti girare verdi e salvati |
| La nota di Budget mensile restava sul mese vecchio a pagina aperta oltre la mezzanotte (e il salvataggio andava nel mese nuovo) | Minore | Timer di mezzanotte anche su Budget mensile, come nella Home |
| Il totale della Home non viene dalla query unica dei totali prevista dal piano (§4) | Minore, futuro | Lasciato: oggi i numeri sono giusti (somma dei centesimi delle spese del mese). Da allineare in M6, vedi "Cose da sapere" |
| Un test ViewModel (spesa in un altro mese) poteva passare senza aspettare il database | Minore | Il test ora aspetta un segnale certo (una spesa da 1 centesimo nel mese mostrato) |
| Percentuale letta e barra potevano dire "100%" sotto o sopra il budget | Minore | Mai 100% se speso ≠ budget. Test `spokenPercentAgreesWithOverBudget` |
| La barra non era esposta come indicatore di avanzamento | Minore | Aggiunto `progressBarRangeInfo` |
| Il cambio di mese non veniva annunciato | Osservazione | Titolo del mese come regione "live" |
| Un budget non valido nel database (es. 0 da un import sbagliato) farebbe chiudere la Home | Osservazione, M4 | Lasciato: il validatore del backup (M4) deve rifiutare budget ≤ 0. Annotato in "Cose da sapere" |
| `fontScale` 1,5 fotografato solo sulla Home normale | Osservazione | Aggiunti Budget mensile e Home senza budget a 1,5: nessun testo tagliato |
| Nomi dei mesi da `java.time` e non da `strings.xml` | Osservazione | Lasciato: stesso schema di M1 (lingua fissa italiana) |

## Confronto con i mockup (M3)

Screenshot Roborazzi (app vera su database in memoria, orologio fisso a domenica 15 novembre 2026, schermo 390×844 dp
a 2x), in `app/build/outputs/roborazzi/` (artefatto `screenshots` in CI). Confrontati a vista:
- `home_normale` (chiaro e scuro) con `home.html` e `home-scuro.html`: 412,60 €, barra al 71%, Speso 987,40 €,
  Budget 1.400,00 €, "Restano 16 giorni · 25,78 € al giorno". Uguali.
- `home_budget_superato` (chiaro e scuro) con `home-budget-superato.html` (ottobre): −62,40 € in rosso, barra piena
  rossa, avviso con icona. Uguali.
- `home_nessun_budget` con `home-primo-avvio.html`: uguale.
- `home_dopo_eliminazione` con `home-spesa-eliminata.html`: snackbar con Annulla, + sopra lo snackbar. Uguale (colori
  dello snackbar come in M2).
- `budget_mensile` con `budget-mensile.html` e `impostazioni` con la prima riga di `impostazioni.html`: uguali.
- In più: `home_mese_passato`, `home_budget_superato_mese_corrente` (con "Restano 16 giorni"), e a `fontScale` 1,5
  `home_normale`, `home_nessun_budget`, `budget_mensile`: l'importo grande si rimpicciolisce invece di essere tagliato;
  la riga dei giorni va a capo.
- Contrasto calcolato per ogni coppia nuova, nei due temi: residuo rosso su scheda 5,26 / 8,46; avviso 7,24 / 7,24;
  testi secondari su scheda 7,56 / 8,43; barra blu e rossa sul binario ≥ 4,99; pulsanti ≥ 6,45; frecce del mese ≥ 8,86.
  Tutti sopra le soglie.

Differenze volute: la scheda scorre con l'elenco (nel mockup l'elenco è corto); a budget superato nel mese corrente
c'è la riga dei giorni (vedi Scelte); le Impostazioni hanno una sola riga (le altre in M4 e M5).

## Collaudo e verifiche di uscita M2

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
| Roborazzi (plugin Gradle e librerie `roborazzi`, `roborazzi-compose`, solo test) | 1.79.0 (da M3, riconfermata su Maven Central il 29/11/2026) |
| SDK | minSdk 34, compileSdk 37.1 (da M2: `compileSdk { version = release(37) { minorApiLevel = 1 } }`), targetSdk 37, Build Tools 36.0.0 |
| JDK | Java di Android Studio (JBR 25.0.4) in locale; Temurin 21 in CI (da M1: Robolectric con SDK 37 richiede Java 21); bytecode 17 |
| Azioni GitHub | checkout v7, setup-java v6, gradle/actions/setup-gradle v6, upload-artifact v7 |

Rilevate ma non ancora usate (da aggiungere quando servono, versioni del 17/11/2026): DataStore 1.3.0,
kotlinx.serialization-json 1.13.0, Reorderable 3.1.0, Turbine 1.2.1.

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
- **Icona dell'app:** è ancora quella standard di Android, mancando un'icona nei documenti di design.
- **R8 spento** fino a M7, come da tabella milestone. Nei comandi chiave del piano `assembleRelease` è indicato "con R8".
- **`versionName`:** schema scelto `0.<tappa+1>.0` (M0 = 0.1.0, M1 = 0.2.0…, M7 = 1.0.0); una correzione durante il
  collaudo aumenta l'ultima cifra (M2: 0.3.1) e il `versionCode`.
- **`android init`** ha installato la skill `android-cli` anche nelle cartelle di altri assistenti
  (`.gemini`, `.codex`, `.cursor`, …) dell'utente. Effetto collaterale innocuo, segnalato.

## Cose da sapere per M4 e oltre

- **Il database esiste sul telefono** (versione 1, invariata in M2 e M3). Ogni modifica dello schema: versione 2,
  migrazione, test di migrazione, schema esportato. Mai migrazioni distruttive.
- **Budget**: una riga per mese di inizio validità (`validFromMonth` = `yyyymm`); `budgetFor` prende l'ultima con mese
  ≤ al mese richiesto. Si scrive solo dal mese corrente (`BudgetRepository.setFromCurrentMonth`).
- **M4, backup**: il validatore deve rifiutare budget ≤ 0 (o oltre 999.999,99 €, come il tastierino) e mesi non validi:
  `monthSummary` lancia un'eccezione con un budget ≤ 0 e la Home si chiuderebbe. Un budget con mese futuro (import o
  orologio spostato) è tollerato: vale da quel mese.
- **M6, report**: il piano (§4) vuole Home e tre report dalla stessa query dei totali per `(giorno, categoria)`. Oggi la
  Home somma in Kotlin (`totalCents`) le spese del mese che già legge per l'elenco: in M6, quando arriva quella query,
  far passare anche la Home da lì (criterio 8, totali coincidenti per costruzione).
- Home e Budget mensile aggiornano "oggi" alla ripresa e con un timer fino alla mezzanotte successiva
  (`millisUntilNextDay`). Il mese scelto nella Home sta in `SavedStateHandle` con la chiave `month` (assente = mese corrente).
- **M5**: prima di permettere l'eliminazione di categorie o metodi senza spese, controllare che non ci sia una spesa in
  attesa di Annulla che li usa (`RecentlyDeleted`), altrimenti il ripristino fallisce.
- **M4**: `AmountInput.fromCents` restituisce `null` sopra 999.999,99 €: un import con un importo così grande si aprirebbe
  in Modifica con importo vuoto. Il validatore del backup dovrà decidere se accettarli.
- **Roborazzi**: `.\gradlew.bat recordRoborazziDebug` (o `testDebugUnitTest "-Proborazzi.test.record=true"`, **tra
  virgolette** in PowerShell, che altrimenti spezza il parametro al punto) scrive i PNG in `app/build/outputs/roborazzi/`.
  Senza quel parametro i test girano ma non salvano immagini. Gli screenshot usano l'app vera (`AppScaffold`) con
  database in memoria e orologio fisso (`HomeScreenshotTest`).
- **Maestro** legge l'albero "non unito": gli id dei testi dentro un blocco letto come uno solo (es. `budget_residual`,
  `budget_spent`) sono visibili a Maestro anche se non ai test Compose sull'albero unito. Per toccare le schede in basso
  usare gli id `tab_home`, `tab_report`, `tab_settings`: `tapOn: "Home"` può toccare il tasto Home di Android.
- Il calendario Material legge le etichette per l'accessibilità nella lingua del telefono; il flusso `06` cerca il
  pulsante "mese precedente" in inglese o italiano.
- Nei test dei ViewModel su Room: cancellare `viewModelScope` dei ViewModel creati prima di `db.close()`.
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
- Per provare un aggiornamento senza perdere i dati e far girare anche Maestro (che li azzera): prima l'aggiornamento e
  il controllo, poi Maestro. Non affidarsi alle istantanee del telefono virtuale.

## Domande aperte all'utente

- Chiuse con il collaudo M3 (accettate come sono): a budget superato nel mese corrente restano "Restano N giorni"
  senza quota; un mese passato senza budget mostra "Nessun budget per questo mese" senza pulsante.
- Chiusa il 29/11/2026: il file `spiccipswd` (mai aperto dall'agente) resta accanto al keystore, per scelta
  dell'utente. Da rivedere solo se l'app verrà distribuita ad altri.
- Chiusa il 29/11/2026: provata sul telefono vero, criterio 1 superato (sotto i 5 secondi). Gli aggiornamenti futuri
  sul telefono vero vanno installati sopra (stessa firma), senza disinstallare, per non perdere i dati.

## Cosa deve provare l'utente (collaudo M3, superato il 29/11/2026)

Sul telefono virtuale, già acceso, con la versione 0.4.0. Dentro ci sono i dati lasciati dall'ultimo flusso automatico
(una categoria "Svago", budget 300 €). **Usa solo dati di prova.**

1. Apri **Spicci**. In alto ci sono il mese e due frecce. Sotto, la scheda del budget: **Residuo del mese**, la barra,
   **Speso** e **Budget**, e la riga "Restano N giorni · X € al giorno". Controlla a mano un conto: residuo = budget −
   speso; quota = residuo diviso i giorni che restano, oggi compreso, arrotondata per difetto.
2. Tocca **Impostazioni**: c'è la riga **Budget mensile** con l'importo. Toccala: si apre la pagina con il tastierino e
   la nota "La modifica vale da novembre 2026. I mesi passati mantengono il loro budget.". Scrivi subito un importo
   nuovo (il primo tasto sostituisce quello vecchio) e tocca **Salva**. Torna alla Home: la scheda è aggiornata.
3. Aggiungi spese finché superi il budget: residuo e barra diventano **rossi**, compare l'avviso **"Budget superato di
   X €"** con il triangolo, e la quota giornaliera sparisce (restano i giorni). Se spendi esattamente quanto il budget,
   non è "superato" e la quota è 0,00 €.
4. Tocca la **freccia a sinistra**: vedi il mese scorso, con le sue spese, speso e residuo, ma senza giorni né quota.
   Torna indietro quanto vuoi; la **freccia a destra** si ferma al mese corrente (lì è spenta).
5. Stando su un mese passato, tocca **+** e salva una spesa di oggi: la Home resta sul mese passato. Con la freccia a
   destra torni al mese corrente e la trovi.
6. Cambia il tema del telefono in **scuro** e ricontrolla Home, budget superato, Impostazioni e Budget mensile.
7. Rispondi, se vuoi, alle domande aperte qui sopra.
