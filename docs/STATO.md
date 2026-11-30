# Spicci — Stato dei lavori

Aggiornato il 30 novembre 2026, M5 collaudata (con la correzione 0.6.1). Prossima tappa: M6.

## Dove siamo

**Tappa M5 (Categorie, metodi di pagamento e Impostazioni): completata e collaudata dall'utente il 30/11/2026
("il collaudo è ok").** Nel collaudo l'utente ha accettato le scelte 1 e 2 (Archivia e Ripristina salvano prima le
modifiche; "Categorie" conta le sottocategorie delle sole categorie attive) e ha chiesto **icone diverse per i metodi di
pagamento**: fatto nella **0.6.1** (`versionCode 8`), vedi "Correzione dopo il collaudo M5". M6 non è iniziata. M4 è stata collaudata il 30/11/2026 ("collaudo ok"), M3 il
29/11/2026, M2 il 28/11/2026, M1 il 28/11/2026, M0 il 17/11/2026.

**L'app si usa con dati veri** (da M4). Gli aggiornamenti si installano sempre sopra la versione precedente (stessa
firma), **mai disinstallare**, e prima di ogni aggiornamento si fa un export.

Consegna di M5 sul telefono virtuale `Medium_Phone_API_37.0`: prima un **export di sicurezza** dalla 0.5.0 (60 spese,
totale 7.869,85 €, Home di novembre "Speso 2.662,60 €, Budget 1.400,00 €, Budget superato di 1.262,60 €"), poi l'APK
release 0.6.0 installato **sopra, senza azzerare i dati**: stessa Home al centesimo (screenshot prima e dopo),
Impostazioni con "4 categorie, 4 sottocategorie", "Contanti, Carta" (Bonifico era archiviato nei dati di prova),
"Versione 0.6.0 · dati solo su questo telefono"; Categorie con Palestra in "Archiviate". Trascinamento vero provato
con il dito simulato (`adb shell input swipe` sulla maniglia): Alimentari in fondo e poi di nuovo in cima. Un secondo
export dalla 0.6.0 è identico al primo (60 spese, 786.985 centesimi, tutte le tabelle), salvo `exportedAt`,
`appVersion` e la posizione di Casa (da 4 a 3: il riordino chiude il buco lasciato da Palestra archiviata; l'ordine è
lo stesso). Impronta della firma verificata (sezione Firma). Poi Maestro ha azzerato i dati: vedi "Consegna M5".

Verifiche di uscita M5 (`docs/sessioni/M5.md`):

| Verifica | Esito |
| --- | --- |
| Archiviare non cambia i totali (criterio 7) | Verdi: `ArchiveKeepsTotalsTest` (4 test): Home del mese corrente e di due mesi passati, totali degli elenchi dei tre mesi e somma grezza di tutte le spese uguali prima e dopo l'archiviazione di una categoria, di una sottocategoria, di un metodo, di tutti e tre insieme e dopo il ripristino |
| Eliminazione | Verdi: `ListManagementTest.deleteIsRefusedWithExpenses`, `deleteIsRefusedWhileTheOnlyExpenseWaitsForUndoThenAllowedAndUndoStillWorks` (rifiutata con la spesa in attesa di Annulla per categoria, sottocategoria e metodo; Annulla nella finestra rimette la spesa identica; scaduta la finestra l'eliminazione passa, la categoria va via con le sue sottocategorie; un Annulla successivo funziona ancora), `anUndoWaitingForAnotherCategoryDoesNotBlock`, `deletingACategoryDeletesItsSubcategoriesAndClosesTheGap`, `anArchivedItemWithoutExpensesCanBeDeleted`; regola pura in `DeletionTest`; finestra dell'Annulla in `RecentlyDeletedTest`; ViewModel in `ListViewModelsTest` (Elimina nascosto finché la spesa aspetta l'Annulla, offerto dopo) |
| Nomi | Verdi: rinomina con nome occupato (maiuscole e spazi), ripristino con nome occupato, nomi unici solo dentro la stessa categoria, stesse regole per i metodi (`ListManagementTest`, 5 test); "rinomina e ripristina" in un passo (`ListViewModelsTest`, 2 test) |
| Riordino e azioni di accessibilità | Verdi: posizioni 0…n-1 con archiviate escluse, elenco non attivo rifiutato, sottocategorie dentro la loro categoria, metodi (`ListManagementTest`, 5 test; `ReorderTest`); "Sposta su/giù" su categorie, sottocategorie e metodi e assenza di "Sposta su" sulla prima riga e "Sposta giù" sull'ultima (`ListPagesFlowTest`, 4 test) |
| Tocco lungo (Compose) | Verdi: `ListPagesFlowTest` (menu → Elimina con Annulla che rimette la spesa identica; menu → Duplica con data di oggi; tocco normale apre ancora Modifica; azioni di accessibilità "Elimina spesa" e "Duplica spesa" sulla riga) |
| Modifica di una spesa sparita (caso di M2) | Verdi: `ExpenseEditorViewModelTest.editOfAnExpenseDeletedMeanwhileDoesNotSaveOrRecreateIt` (Modifica aperta, spesa eliminata con lo stesso codice del tocco lungo: Salva non scrive nulla e Annulla rimette l'originale), `editOfAMissingExpenseSaysSoAndSavesNothing`, `duplicateOfAMissingExpenseSaysSo` |
| Correzione dell'export | Verdi: `BackupAfterListChangesTest.anExportWhoseDateCannotBeSavedIsStillDoneAndKeepsTheFile`, `BackupViewModelTest.exportWhoseDateCannotBeSavedKeepsTheFile` (il file resta, messaggio "Export riuscito") |
| Compatibilità con il backup | Verde: `BackupAfterListChangesTest.aSequenceOfListChangesStaysExportableAndComesBackIdentical` (crea, rinomina con spazi e maiuscole, archivia, ripristina, riordina, elimina, poi rinomina archiviate con i nomi di attive; export riuscito, `validateBackup` vuoto, import in un database vuoto con tutte le tabelle identiche, id compresi, e secondo export identico al byte) |
| Maestro `07_archivia_categoria` (nuovo) e `03` con il tocco lungo, più `01`–`06` e `09` | Verdi, tutti e 8 nella stessa esecuzione (13 min 17 s). Nel primo giro il `05` (di M3) era fallito perché oggi, ultimo giorno del mese, la Home dice giustamente "Resta 1 giorno" e l'espressione del flusso accettava solo il plurale: corretto il flusso, non l'app |
| Screenshot Roborazzi | Sì, 15 immagini nuove (vedi "Confronto con i mockup (M5)") |
| Lint e controllo dei permessi | Verdi in locale (lint: solo i due avvisi già noti; unico permesso `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) |
| CI | Verde: GitHub Actions run 46386180124 (commit del codice di M5) |
| `versionCode 7`, `versionName 0.6.0` | Sì (verificati nell'APK) |
| Tutti i test JVM | 427 test verdi (345 a fine M4) |

## Correzione dopo il collaudo M5 (0.6.1)

Richiesta dell'utente: "sui metodi di pagamento usa icone diverse, per contanti una banconota o una moneta, bonifico il
simbolo dell'euro". Un metodo non ha un'icona nel database e lo schema non deve cambiare, quindi **l'icona si sceglie
dal nome** (`domain/calc/PaymentMethodKind.kt`, funzione pura, maiuscole e spazi ignorati):
banconota per i contanti ("contanti", "monete", "cash"…), carta ("carta", "bancomat", "visa", "postepay"…), euro per i
bonifici ("bonifico", "IBAN", "SEPA"), telefono per le app di pagamento ("Satispay", "PayPal", "… Pay"), portafoglio per
tutto il resto. Rinominare un metodo può cambiarne l'icona, mai i dati. Le icone compaiono in Metodi di pagamento e
nel chip del metodo di Nuova spesa. Icone nuove `ic_method_cash` (payments) e `ic_method_transfer` (euro), Material
Symbols Outlined dal repository Google. Test `PaymentMethodKindTest` (4).

Verifiche: lint, tutti i test JVM, permessi verdi in locale; screenshot `metodi_di_pagamento` ricontrollato (carta,
banconota, euro); APK release 0.6.1 installato **sopra la 0.6.0 senza azzerare i dati** sul telefono virtuale (Home
uguale: speso 2.662,60 €; Metodi di pagamento con banconota per Contanti e carta per Carta), firma verificata;
Maestro sull'APK 0.6.1: 7 flussi su 8 verdi nello stesso giro; il `01` si era fermato perché la pagina Nuova categoria si è chiusa da sola subito dopo la scrittura del nome (codice non toccato dalla 0.6.1, verde nei due giri precedenti); rilanciato da solo, verde. Poi i dati di prova sono stati reimportati (60 spese). CI: verde, GitHub Actions run 46397720961.

## Cosa è stato fatto in M5

1. **Correzioni di M4 fatte per prime.** Export: se il file è scritto per intero e fallisce solo il salvataggio della
   data, l'export è riuscito e il file resta (come già l'import). Tocco lungo sulle righe della Home: menu con Duplica
   ed Elimina, anche come azioni di accessibilità della riga; il tocco normale apre sempre Modifica. Elimina passa da
   **una sola funzione** (`deleteExpenseWithUndo`, in `ui/expense/RecentlyDeleted.kt`) usata da Modifica e dal tocco
   lungo. Modifica di una spesa che non c'è più (eliminata nel frattempo): non salva nulla (il repository controlla
   nella sua transazione) e dice "Questa spesa non c'è più: è stata eliminata. Tocca la X per uscire."; prima si
   chiudeva senza messaggio.
2. **Dominio**: `moved` e `positionsFor` (`domain/calc/Reorder.kt`); regola "si elimina solo senza spese, una spesa in
   attesa di Annulla conta" come funzione pura `canDeleteItem` (`domain/validation/Deletion.kt`).
3. **Annulla e eliminazioni**: `RecentlyDeleted.waiting(now)` dice quale spesa aspetta ancora l'Annulla, guardando
   l'orologio (vale anche quando l'utente è su una pagina a tutto schermo e lo snackbar non c'è); a finestra scaduta la
   dimentica, così non può più tornare. La durata è la stessa dello snackbar (10 s, di più con i tempi lunghi
   dell'accessibilità).
4. **Repository**: rinomina, archivia, ripristina, elimina e riordina per categorie, sottocategorie e metodi; creazione
   di metodi; modifica di nome, colore e icona della categoria. Regole comuni in `data/repo/ManagedList.kt`. Ogni
   scrittura in una transazione con i controlli dei nomi e il conteggio delle spese dentro. Le attive hanno sempre
   posizioni 0…n-1 (dopo riordino, archiviazione, ripristino ed eliminazione); una voce ripristinata o nuova va in
   fondo. **Schema del database invariato (versione 1)**, formato del backup invariato (`schemaVersion` 1).
5. **Categorie** (`ui/category/CategoriesScreen.kt`) come `categorie.html`: maniglia per trascinare, "Sposta su" e
   "Sposta giù" per l'accessibilità, sottocategorie espandibili (riordinabili dentro la categoria, archiviate in grigio
   con Ripristina, "Aggiungi sottocategoria"), sezione Archiviate, + per Nuova categoria. Una sottocategoria si tocca
   per una finestra con nome, Archivia (o Ripristina) ed Elimina.
6. **Modifica categoria**: la schermata di Nuova categoria con nome, colore, icona, Archivia o Ripristina, Elimina (solo
   senza spese, con conferma) e "Salva modifiche".
7. **Metodi di pagamento** (`ui/payment/`) come `metodi-di-pagamento.html`: maniglia, "Ultimo usato: proposto alla
   prossima spesa" (stessa query di Nuova spesa), testo di aiuto, + per un metodo nuovo, sezione Archiviati.
8. **Impostazioni** complete: Budget mensile, Categorie ("N categorie, M sottocategorie"), Metodi di pagamento (nomi
   degli attivi in ordine), Backup, Informazioni ("Versione 0.6.0 · dati solo su questo telefono", non toccabile).
9. **Dipendenza nuova**: Reorderable 3.1.0 (`sh.calvin.reorderable`), prevista dal piano; versione riconfermata su
   Maven Central il 30/11/2026, nessun permesso nel suo manifest. Si usa `ReorderableColumn` (liste corte, una sola
   scrittura quando si lascia la voce). Icone nuove `ic_drag_handle`, `ic_expand_more`, `ic_expand_less` (Material
   Symbols Outlined, repository Google).
10. **Test**: 82 test nuovi (dominio, Room, ViewModel, Compose, screenshot). Flusso Maestro `07_archivia_categoria`;
    tocco lungo aggiunto al flusso `03`.

Scelte fatte dove i documenti non dicevano tutto (da confermare nel collaudo):
- **Archivia e Ripristina salvano prima le modifiche scritte** nella pagina (nome, colore, icona) o nella finestra
  (nome). Così una voce archiviata con un nome ormai occupato si rinomina e si ripristina in un passo solo, senza
  uscire e rientrare. Elimina invece non salva nulla (la voce va via).
- **"Categorie" nelle Impostazioni** conta le sottocategorie attive delle sole categorie attive.
- **Sottocategorie di una categoria archiviata** non si vedono in Categorie (la categoria archiviata non si espande);
  restano com'erano e tornano con lei.
- **Icona dei metodi**: una sola (carta) per tutti. **Non accettata nel collaudo**: icone diverse dalla 0.6.1.
- **Messaggi dei rifiuti** (Ripristina con nome occupato, Elimina rifiutato perché nel frattempo è arrivata una spesa):
  in rosso sopra l'elenco o nella finestra, letti dal lettore di schermo.
- **Annulla con l'orologio spostato indietro** (cambio di fuso) mentre l'utente è su una pagina a tutto schermo: la
  spesa resta "in attesa" fino a 10 secondi dopo l'ora dell'eliminazione sul nuovo orologio, quindi Elimina della sua
  categoria può restare nascosto più a lungo. Lasciato così: è il lato sicuro (osservazione della revisione).
- **Export riuscito ma data non salvata**: il messaggio è "Export riuscito"; l'avviso dei 30 giorni può restare finché
  un export successivo salva la data.

## Revisione indipendente M5

Fatta da un sottoagente che aveva solo `docs/SPEC.md`, `docs/PIANO-TECNICO.md` e il diff. **Nessun difetto su calcoli
e dati**: ricontrollati da lui nessun filtro `archived` nelle somme, transazioni e controlli dei nomi dentro, posizioni
0…n-1, riordino con elenco sbagliato rifiutato, nomi coerenti con `validateBackup`, spesa in attesa di Annulla contata
anche dalle pagine a tutto schermo, stesso codice di eliminazione per Modifica e tocco lungo, Modifica che non salva su
una spesa sparita, export con data non salvata, testi tutti in `strings.xml`.

| Segnalazione | Gravità | Correzione |
| --- | --- | --- |
| L'esito di un'operazione arrivava anche a una finestra aperta dopo (chiusa e riaperta durante la scrittura) | Minore | Ogni apertura ha un numero; un esito vecchio è ignorato (`ItemDialogLogic`) |
| I test Compose "Elimina non c'è" potevano passare anche con la regola rotta (il calcolo arriva dopo) | Minore | Stato `deleteChecked`; test dei ViewModel che lo aspettano (`ListViewModelsTest`, 3 test) |
| Errore del database all'apertura di Modifica categoria non gestito (chiusura dell'app) | Minore | Gestito: messaggio "Non sono riuscito a salvare la modifica" e niente Elimina |
| Archivia e Ripristina perdevano le modifiche non salvate; la conferma mostrava il nome scritto | Minore | Salvano prima le modifiche (vedi Scelte); la conferma mostra il nome salvato |
| Riordino rifiutato (elenco cambiato nel frattempo): la pagina mostrava l'ordine trascinato | Osservazione | La pagina torna all'ordine salvato (`revision`). Test `aRefusedReorderMovesTheRevision…` |
| Orologio indietro: la spesa resta "in attesa" più a lungo | Osservazione | Lasciato (vedi Scelte) |
| Nessun test che snackbar e regola usino la stessa durata con i tempi lunghi dell'accessibilità | Osservazione | Lasciato: la durata viene da un solo punto (`UndoDeleteEffect`, `SideEffect`) |
| "Export riuscito" ma avviso dei 30 giorni ancora visibile se la data non si salva | Osservazione | Lasciato (vedi Scelte) |
| Stringa inutilizzata, import inutilizzato | Minore | Tolti |

Durante il lavoro sono emersi anche: tre avvisi di lint nuovi (corretti) e un test di M3
(`BudgetHomeFlowTest.homeWithoutBudgetOpensTheBudgetPage`) fallito una volta: aspettava la scheda del budget ma leggeva
il residuo un istante prima che arrivasse il budget salvato. Corretto il test (aspetta il residuo); l'app era giusta.

## Confronto con i mockup (M5)

Screenshot Roborazzi (app vera su database in memoria con i dati dei mockup, orologio fisso a domenica 15 novembre
2026, 390×844 dp a 2x), in `app/build/outputs/roborazzi/` (artefatto `screenshots` in CI). Confrontati a vista:
- `categorie` (chiaro e scuro) con `categorie.html`: maniglie, cerchi colorati con icona, "3 sottocategorie",
  Alimentari aperta con Supermercato, Mercato, Panetteria e "Aggiungi sottocategoria", "Nessuna sottocategoria",
  Archiviate con Palestra, cerchio tratteggiato e Ripristina. Uguali.
- `categorie_fontscale150`: testi più grandi, la nota dell'archiviata va a capo, niente tagliato.
- `impostazioni_complete` (chiaro e scuro) con `impostazioni.html`: "1.400,00 €", "5 categorie, 9 sottocategorie",
  "Carta, Contanti, Bonifico" (riordinati come nel mockup), "Ultimo export 12 giorni fa", divisore, Informazioni senza
  freccia. Uguali, salvo la versione (nei test "0.5.0-test", nell'app la vera).
- `metodi_di_pagamento` (chiaro e scuro) con `metodi-di-pagamento.html`: "Ultimo usato" sotto Carta, testo di aiuto;
  in più la sezione Archiviati (con Satispay), che il mockup non disegna.
- Stati non disegnati: `modifica_categoria` (titolo "Modifica categoria", Archivia, "Salva modifiche"),
  `sottocategoria_finestra` (nome, Archivia, Elimina, Annulla, Salva), `home_tocco_lungo` (menu Duplica/Elimina), in
  chiaro e scuro.
- Contrasto calcolato per le coppie nuove, chiaro / scuro: testo grigio di archiviate, note e maniglia 8,86 / 10,91;
  Ripristina, Aggiungi sottocategoria, Archivia (primary) 6,15 / 10,88; cerchio tratteggiato e bordo di Archivia
  (outline) 4,27 / 5,84 (soglia 3); icona del metodo 7,20 / 7,20; voci del menu 14,75 / 12,75 e loro icone 7,97 / 9,65;
  Elimina nella finestra (error) 5,26 / 8,46; pulsanti della finestra (primary) 5,25 / 8,41; messaggi d'errore 6,16 /
  10,94. Tutti sopra le soglie.

Differenze volute: righe delle sottocategorie alte 48 dp (il mockup 44) per l'area di tocco della maniglia; un'icona
sola per i metodi; nessun "Archivia" disegnato nel mockup di Nuova categoria (aggiunto per la modalità Modifica).

## Consegna M5

Dopo l'installazione sopra la 0.5.0 e i controlli (vedi "Dove siamo"), Maestro ha azzerato i dati, come previsto. Poi **i dati di prova sono stati reimportati** dall'export di sicurezza fatto sulla 0.5.0, ora in Download come `spicci-prima-della-0.6.0.json` (60 spese, "Import riuscito: 60 spese.", Home di novembre "Speso 2.662,60 €"). In Download restano anche `spicci-prova.json`, `spicci-prima-della-reinstallazione.json` e `spicci-rovinato.json`; i file `spicci-backup-*` sono stati tolti per il flusso `09`.

## Consegna e verifiche di uscita M4

Consegna di M4: l'APK release firmato è stato installato **sopra la 0.4.0 senza azzerare i dati** sul telefono
virtuale `Medium_Phone_API_37.0`: le spese del collaudo M3 (dom 29 nov, Svago 55,00 € "ffffgg" e 7,00 €, budget
800,00 €, residuo 738,00 €) erano ancora lì dopo l'aggiornamento, e le Impostazioni mostravano la nuova riga
"Backup · Nessun export" (screenshot e testo della schermata prima e dopo). Impronta della firma verificata: uguale a
quella della sezione Firma. Poi, come previsto dalle istruzioni, Maestro e la prova di reinstallazione hanno azzerato
i dati: **sul telefono virtuale ora ci sono i dati di prova della reinstallazione** (60 spese da agosto a novembre,
vedi sotto, reimportati dopo l'ultimo giro di Maestro), con budget superato a novembre. Nella cartella Download ci sono
`spicci-prova.json`, `spicci-prima-della-reinstallazione.json` (validi) e `spicci-rovinato.json` (tagliato a metà, per
la prova del file non valido).

Verifiche di uscita M4 (`docs/sessioni/M4.md`):

| Verifica | Esito |
| --- | --- |
| Correzione del budget (mesi successivi) | Verde: `BudgetRepositoryTest.savingRemovesTheValuesOfLaterMonths` (gennaio 2027 presente, salvataggio a novembre 2026: dicembre e gennaio valgono il nuovo importo, ottobre non cambia) |
| Giro completo del codec (criterio 9) | Verdi: `BackupServiceTest.roundTripGivesIdenticalTables` (dati inseriti con i repository dell'app, categoria, sottocategoria e metodo archiviati, note, metodi nulli, 3 budget, `createdAt` con millisecondi; export → database nuovo → import: tutte le tabelle identiche, id compresi), `roundTripOfTheSampleFile`, `BackupCodecTest.roundTripGivesTheSameFile` e `millisecondsOfCreatedAtSurvive` |
| Test di rifiuto (criterio 10), dati intatti | Verdi: `BackupServiceTest.everyDamagedFileIsRefusedWithoutTouchingTheData` (24 file rovinati: troncato, non JSON, chiave sconosciuta o mancante, formato sbagliato, conteggio e totale sbagliati, id doppio, riferimenti inesistenti, sottocategoria di un'altra categoria, importo 0, negativo, decimale, testo, oltre il tetto, budget 0, oltre il tetto e doppio, data e mese inesistenti, `colorIndex` 10, nomi attivi doppi, nota su due righe), `newerVersionIsRefusedWithItsOwnOutcome`, `fileOverTheSizeLimitIsRefusedWithoutReadingItAll`, `errorInTheMiddleOfTheImportChangesNothing` (errore iniettato con un trigger SQLite a metà dell'inserimento delle spese). In più `BackupCodecTest` (21) e `BackupValidatorTest` (19) |
| Data dell'ultimo export | Verdi: invariata se l'apertura o la scrittura falliscono (`failedOpenLeavesTheDateUnchanged`, `writeFailingHalfWayLeavesTheDateUnchanged`, `BackupViewModelTest.failedExportKeepsTheOldDate`), uguale a `exportedAt` del file dopo un import (`dateAfterImportIsTheFilesMoment`, al millisecondo) |
| `RecentlyDeleted` vuoto dopo un import | Verdi: `BackupViewModelTest.importEmptiesTheUndoOfTheLastDeletion`, `BackupFlowTest.importRemovesTheUndoSnackbar` |
| Regola dei 30 giorni | Verdi: `BackupReminderTest` (13: nessuna spesa; prima spesa inserita 30 e 31 giorni fa; mai esportato; ultimo export 30 e 31 giorni fa; export con data futura; fuso del `Clock` sia per l'export sia per la prima spesa) |
| Prova manuale di reinstallazione sul telefono virtuale | Superata, vedi "Prova di reinstallazione (M4)" |
| Maestro `09_backup` sull'APK release, più `01`–`06` | Verdi, tutti e 7 nella stessa esecuzione (9 min 26 s), e di nuovo 7/7 sull'APK finale dopo la correzione della nota (9 min 25 s) |
| Screenshot Roborazzi registrati e confrontati | Sì, 18 immagini nuove (vedi "Confronto con i mockup (M4)") |
| Lint e controllo dei permessi | Verdi in locale (lint: solo i due avvisi già noti; unico permesso `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) |
| CI | Verde: GitHub Actions run 46299815114 (le due esecuzioni precedenti erano rosse per due test instabili di M2, vedi "Difetto trovato in M4 nel codice di M2" e Problemi) |
| `versionCode 6`, `versionName 0.5.0` | Sì |
| Tutti i test JVM | 345 test verdi (240 a fine M3) |

## Cosa è stato fatto in M4

1. **Budget**: `BudgetRepository.setFromCurrentMonth` scrive il mese corrente e, nella stessa transazione, cancella i
   valori con mese successivo (decisione dopo M3).
2. **Dipendenze nuove** (previste dal piano, versioni riconfermate il 29/11/2026 su Maven Central e Google Maven):
   `kotlinx-serialization-json` 1.13.0 (si usa solo l'albero JSON: lettura e scrittura) e DataStore Preferences 1.3.0
   (data dell'ultimo export). Nessun permesso nuovo.
3. **Formato del file** (`data/backup/BackupFile.kt`, `BackupCodec.kt`) come nel piano, sezione 5. Nome
   `spicci-backup-AAAA-MM-GG.json` con la data dal `Clock`. File leggibile (indentato), circa 300 byte per spesa (5.000 spese: circa 1,6 MB).
   Lettura rigorosa scritta a mano sull'albero JSON: chiavi sconosciute, mancanti o **ripetute** rifiutate a ogni
   livello; importi, id, posizioni e conteggi solo numeri interi JSON (`12.5`, `1e3`, `"1250"` rifiutati); date, mesi e
   istanti solo nella forma esatta che scrive l'app (anno di 4 cifre, `2026-02-30` rifiutato, istanti in UTC al
   millisecondo). `format` e `schemaVersion` si controllano per primi: una versione più recente ha il suo messaggio.
4. **Validatore** (`BackupValidator.kt`, funzione pura): conteggi e totale (somma con `Math.addExact`), id da 1 in su e
   unici, riferimenti, sottocategoria della categoria giusta, importi e budget tra 1 centesimo e 999.999,99 €, un budget
   per mese, `colorIndex` 0–9, nomi non vuoti e senza spazi esterni, nomi attivi unici (stesso confronto di
   `normalizeName`), note assenti o come le produce `normalizeNote`. Tollerate: icone sconosciute e date future.
5. **Export** (`BackupService.export`): tutte le tabelle in una transazione di lettura (`withReadTransaction` di Room 3,
   firma letta nel jar della libreria), file costruito in memoria e **ricontrollato** (deve rileggersi identico e passare
   il validatore, altrimenti non si scrive nulla), scrittura in modalità `"wt"` con `fsync`, poi la data dell'ultimo
   export. Se la scrittura fallisce: messaggio, data invariata e il file creato dal selettore viene cancellato.
6. **Import** (`BackupService.check` e `import`): lettura con limite di 10 MB (si smette di leggere appena lo supera),
   decodifica, versione, validazione, conferma con data e numero di spese; poi in **una sola transazione di scrittura**
   si cancellano tutte le tabelle e si reinseriscono con i loro id in ordine di chiavi esterne. `import` rivalida il file
   da sé. Dopo l'import la data dell'ultimo export è `exportedAt` del file. Il seed dei metodi predefiniti non si ripete.
   `RecentlyDeleted` si svuota prima della transazione (lo snackbar con Annulla sparisce).
7. **Schermata Backup** (`ui/backup/`) come `backup.html`, pagina a tutto schermo con freccia Indietro. Stati in più:
   "Nessun export", avviso dei 30 giorni con testo e icona (stesso riquadro di "Budget superato", ora componente
   `WarningBadge`), finestra di conferma con "Annulla" e "Sostituisci", messaggi di esito (export riuscito o non
   riuscito, import riuscito o non riuscito, file non valido, versione più recente, file troppo grande, file illeggibile,
   dati non esportabili). Selettore di file di sistema (`CreateDocument`, `OpenDocument`): nessun permesso.
8. **Impostazioni**: seconda riga "Backup" con "Ultimo export oggi / ieri / N giorni fa" o "Nessun export", e l'avviso
   dei 30 giorni con testo e icona. Icone nuove `ic_download` e `ic_upload` (Material Symbols Outlined, repository Google).
9. **Regola dei 30 giorni** in `domain/calc/BackupReminder.kt` (funzione pura, giorni di calendario nel fuso del `Clock`).
10. **Test**: 105 test nuovi (dominio, codec, validatore, servizio su Room, ViewModel, Compose UI con un selettore di
    file finto, screenshot). Flusso Maestro `09_backup`.

Scelte fatte dove i documenti non dicevano tutto (da confermare nel collaudo):
- **Export con data futura** (orologio spostato): conta come oggi ("Oggi", nessun avviso), mai "−3 giorni fa".
- **Mai esportato e nessuna spesa vecchia**: la scheda dice "Nessun export · Avviso dopo 30 giorni senza export".
- **Tipi di file proposti all'import**: JSON, ma anche "binario" e "testo", perché un file passato da un'altra app o da
  un cloud non sempre è etichettato come JSON. Tanto il file viene controllato.
- **Messaggi di esito** in un riquadro sotto la scheda dell'ultimo export (non uno snackbar): restano finché non si fa
  un'altra azione, e il lettore di schermo li annuncia.
- **Annulla perso se l'import fallisce**: si svuota prima di iniziare, così nessuna spesa vecchia può tornare in mezzo ai
  dati nuovi (suggerito dalla revisione).

## Difetto trovato in M4 nel codice di M2 (nota di Modifica e Duplica)

Un test di M2 (`ExpenseEditFlowTest.duplicateOpensACopyDatedToday`) è fallito una volta in CI: la copia era stata
salvata **senza la nota**. Causa: il campo della nota mandava al ViewModel il suo testo iniziale (vuoto) in modo
asincrono; se nel frattempo Modifica o Duplica aveva già letto la spesa, quel testo vuoto **sovrascriveva la nota
appena caricata**. In Modifica, salvando, la nota della spesa sarebbe stata cancellata. Raro (dipende dai tempi del
telefono), ma tocca i dati. Corretto: il campo non rimanda più il suo valore iniziale, che viene già dal ViewModel
(`ExpenseEditorScreen.NoteField`, `drop(1)`). Test nuovo `NoteFieldRaceTest`, che riproduceva il meccanismo prima della
correzione. Flussi Maestro `03` e `04` di nuovo verdi sull'APK finale.

## Prova di reinstallazione (M4)

Sul telefono virtuale, con l'APK release 0.5.0 e il selettore di file vero (cartella Download):
1. Importato un file di prova (60 spese da agosto a novembre 2026, totale 7.869,85 €; 5 categorie di cui una archiviata,
   6 sottocategorie di cui una archiviata, Bonifico archiviato, 3 budget, note con accenti e "·", `createdAt` con
   millisecondi): conferma "…backup del 20 novembre 2026? Contiene 60 spese…", poi "Import riuscito: 60 spese.".
2. Export (file A, 20.664 byte). Il file è stato rinominato `spicci-prima-della-reinstallazione.json`.
3. `adb uninstall`, `adb install` dello stesso APK: app vuota ("Nessun budget impostato", "Nessun export").
4. Import del file A: "Contiene 60 spese", "Import riuscito: 60 spese.". Home di novembre: speso 2.662,60 € (= somma
   delle 18 spese di novembre nel file), budget 1.400,00 €, "Budget superato di 1.262,60 €".
5. Nuovo export (file B) e confronto con A: conteggi, totale (786.985 centesimi) e **tutte e cinque le tabelle identiche**,
   id e `createdAt` compresi; cambiano solo `exportedAt`. Anche A è identico al file di prova del punto 1.

## Revisione indipendente M4

Fatta da un sottoagente che aveva solo `docs/SPEC.md`, `docs/PIANO-TECNICO.md` e il diff. **Nessun difetto su calcoli
e dati**: ricontrollati da lui import atomico (cancellazioni e inserimenti in una transazione, rivalidazione dentro
`import`), validazione prima di scrivere, importi solo interi, millisecondi conservati, somma con controllo di overflow,
data dell'ultimo export scritta solo dopo una scrittura riuscita, budget ≤ 0 impossibile, orologio iniettato, testi in
`strings.xml`, nessun `Double`/`Float`, `NonCancellable` su export e import.

| Segnalazione | Gravità | Correzione |
| --- | --- | --- |
| Flusso `09` e `STATO.md` mancanti nel diff | Da completare | Flusso scritto e verde; questo documento |
| Un export fallito lasciava nella cartella un file vuoto o a metà con il nome di un backup; un unico messaggio anche per "dati non esportabili" | Minore | Il file creato dal selettore viene cancellato (`DocumentsContract.deleteDocument`); messaggio a parte per i dati non esportabili. Test `failedWriteRemovesThePartialFile`, `dataThatWouldNotImportBackIsNotWritten` |
| Annulla svuotato solo dopo la transazione | Minore | Svuotato prima. (Sulla pagina Backup lo snackbar comunque non si vede: compare solo sulle schede) |
| Nessun `fsync` prima di salvare la data | Minore | `fd.sync()` sul flusso del file prima di chiuderlo |
| `hasRepeatedKey` fuori dal blocco protetto di `decodeBackup` | Minore | Spostato dentro |
| Commento impreciso sulla data dopo un import | Minore | Corretto |
| Alcuni fornitori potrebbero rifiutare la modalità `"wt"` | Osservazione | Ripiego su `"w"` (il file appena creato dal selettore è vuoto) |
| Le Impostazioni mostrano "N giorni fa", non la data | Osservazione | Lasciato: è come `impostazioni.html`; la data è nella pagina Backup |
| Un file vicino ai 10 MB occupa molta memoria | Osservazione | Lasciato: limite deciso nelle istruzioni; un backup reale da 5.000 spese è circa 1,6 MB |

## Confronto con i mockup (M4)

Screenshot Roborazzi (app vera su database in memoria, orologio fisso a domenica 15 novembre 2026, 390×844 dp a 2x),
in `app/build/outputs/roborazzi/` (artefatto `screenshots` in CI). Confrontati a vista:
- `backup_normale` (chiaro e scuro) con `backup.html`: "Ultimo export", "3 novembre 2026", "12 giorni fa · avviso dopo
  30 giorni", Esporta dati pieno, Importa da file con contorno, riquadro rosso sull'importazione. Uguali.
- `impostazioni_backup` (chiaro e scuro) con `impostazioni.html`: righe "Budget mensile 1.400,00 €" e "Backup · Ultimo
  export 12 giorni fa" con l'icona di download. Uguali (le altre righe arrivano in M5).
- Stati non disegnati: `backup_mai_esportato`, `backup_avviso_30_giorni` e `impostazioni_avviso_backup` (avviso con
  triangolo e testo), `backup_conferma_import`, `backup_import_riuscito`, `backup_file_non_valido`, in chiaro e scuro;
  `backup_normale` e `backup_avviso_30_giorni` a `fontScale` 1,5 (testi a capo, niente tagliato).
- Contrasto calcolato per le coppie nuove, chiaro / scuro: "Sostituisci" (error) sul dialogo 5,26 / 8,46; "Annulla"
  (primary) sul dialogo 5,25 / 8,41; testo del bottone a contorno 6,15 / 10,88; contorno 4,27 / 5,84 (soglia 3);
  messaggio di esito riuscito 7,20 / 7,20; avvisi 7,24 / 7,24. Tutti sopra le soglie.

Differenze volute: nessuna sulla schermata disegnata; gli stati in più usano componenti e colori già esistenti.

## Consegna e verifiche di uscita M3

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

## Cose da sapere per M6 e oltre

- **M5, liste**: categorie, sottocategorie e metodi passano da `CategoryRepository` e `PaymentMethodRepository`, con le
  regole comuni in `data/repo/ManagedList.kt` (nomi unici tra le attive, posizioni 0…n-1, voce ripristinata in fondo).
  Ogni scrittura nuova su queste tabelle deve passare da lì, dentro una transazione.
- **M5, eliminazione**: "si elimina solo senza spese" è `canDeleteItem` (dominio) con il conteggio di
  `ExpenseRepository.countUsing` e la spesa in attesa di Annulla di `RecentlyDeleted.waiting(now)`. Ogni nuova via per
  eliminare una spesa deve usare `deleteExpenseWithUndo`.
- **M6, report**: le spese di categorie, sottocategorie e metodi archiviati contano in tutti i totali (regola 9; test
  `ArchiveKeepsTotalsTest` da estendere ai report). I report devono leggere anche le archiviate (`observeAll`, non
  `observeActive`).
- **M6, colori**: la Modifica categoria permette di cambiare colore e icona: i grafici devono leggerli dal database a
  ogni apertura, non memorizzarli.
- **Test Compose**: chiudere il database dopo che la regola Compose ha chiuso le schermate (regola esterna con
  `@get:Rule(order = 0)`, come in `ListPagesFlowTest`), altrimenti una pagina ancora aperta può leggere un database
  chiuso. I test più vecchi chiudono in `@After`: per ora non ha dato problemi.
- **Maestro, fine mese**: l'ultimo giorno del mese la Home dice "Resta 1 giorno" (singolare). Il flusso `05` ora accetta
  entrambe le forme; scriverle così anche nei flussi nuovi.


- **Il database esiste sul telefono** (versione 1, invariata in M2, M3 e M4). Ogni modifica dello schema: versione 2,
  migrazione, test di migrazione, schema esportato. Mai migrazioni distruttive.
- **Budget**: una riga per mese di inizio validità (`validFromMonth` = `yyyymm`); `budgetFor` prende l'ultima con mese
  ≤ al mese richiesto. Si scrive solo dal mese corrente (`BudgetRepository.setFromCurrentMonth`), che cancella anche i
  valori dei mesi successivi. Un budget con mese futuro può arrivare da un import: vale da quel mese.
- **Backup (M4)**: ogni regola nuova sui dati (M5: rinomina, archiviazione, metodi di pagamento) deve restare
  compatibile con `validateBackup`, altrimenti l'export rifiuta i dati ("dati non esportabili"). In particolare: nomi
  sempre con `trim()` e unici tra gli attivi con `normalizeName`, `colorIndex` 0–9, id da 1. **Cambiare il formato del
  file vuol dire `schemaVersion` 2** e una funzione pura di aggiornamento v1 → v2 (piano, sezione 5).
- **Backup, test**: `testContainer(clock)` (in `TestDatabase.kt`) costruisce `AppContainer` con database in memoria,
  DataStore su file temporaneo e `FileDocuments` (file `file://` al posto del selettore). Nei test Compose il selettore
  di file si sostituisce con un `ActivityResultRegistry` finto passato in `LocalActivityResultRegistryOwner`
  (`BackupFlowTest`, `BackupScreenshotTest`).
- **Maestro `09_backup`** usa il selettore di Google (DocumentsUI): prima di farlo girare svuotare i backup vecchi con
  `adb shell rm /sdcard/Download/spicci-backup-*` (in Git Bash con `MSYS_NO_PATHCONV=1`). Il pulsante di salvataggio del
  selettore ha id `android:id/button1`; nel dialogo di conferma si tocca il testo "Sostituisci".
- **M6, report**: il piano (§4) vuole Home e tre report dalla stessa query dei totali per `(giorno, categoria)`. Oggi la
  Home somma in Kotlin (`totalCents`) le spese del mese che già legge per l'elenco: in M6, quando arriva quella query,
  far passare anche la Home da lì (criterio 8, totali coincidenti per costruzione).
- Home e Budget mensile aggiornano "oggi" alla ripresa e con un timer fino alla mezzanotte successiva
  (`millisUntilNextDay`). Il mese scelto nella Home sta in `SavedStateHandle` con la chiave `month` (assente = mese corrente).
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
- Per provare un aggiornamento senza perdere i dati e far girare anche Maestro (che li azzera): prima l'aggiornamento e
  il controllo, poi Maestro. Non affidarsi alle istantanee del telefono virtuale.

## Domande aperte all'utente

- Chiuse con il collaudo M5 del 30/11/2026: Archivia e Ripristina salvano prima le modifiche scritte (accettata);
  "Categorie" nelle Impostazioni conta le sottocategorie delle sole categorie attive (accettata); icona dei metodi:
  diversa per ciascuno, scelta dal nome (richiesta dall'utente, fatta nella 0.6.1). Le altre scelte di M5 (messaggi
  dei rifiuti, orologio indietro, export con data non salvata) restano come sono.
- Chiuse con il collaudo M4 del 30/11/2026 (accettate come sono, vedi "Cosa è stato fatto in M4"):
  un export con data futura conta come "Oggi"; all'import il selettore mostra anche file non etichettati come JSON;
  i messaggi di esito restano in un riquadro sulla pagina Backup; se l'import fallisce, l'Annulla dell'ultima
  eliminazione si perde.
- Chiuse con il collaudo M3 (accettate come sono): a budget superato nel mese corrente restano "Restano N giorni"
  senza quota; un mese passato senza budget mostra "Nessun budget per questo mese" senza pulsante.
- Chiusa il 29/11/2026: il file `spiccipswd` (mai aperto dall'agente) resta accanto al keystore, per scelta
  dell'utente. Da rivedere solo se l'app verrà distribuita ad altri.
- Chiusa il 29/11/2026: provata sul telefono vero, criterio 1 superato (sotto i 5 secondi). Gli aggiornamenti futuri
  sul telefono vero vanno installati sopra (stessa firma), senza disinstallare, per non perdere i dati.

## Cosa doveva provare l'utente (collaudo M5, superato il 30/11/2026)

**Prima parte, sul telefono virtuale** (già acceso, versione 0.6.0). Dentro ci sono di nuovo i dati di prova (60 spese
da agosto a novembre, budget 1.400 € superato a novembre), reimportati dopo le prove automatiche.

1. **Tocco lungo.** Nella Home tieni il dito su una spesa: compare un menu con **Duplica** ed **Elimina**.
   - Tocca **Elimina**: la spesa sparisce subito e in basso compare "Spesa eliminata · Annulla". Tocca **Annulla**: torna
     identica.
   - Rifallo e tocca **Duplica**: si apre Nuova spesa con importo, categoria e nota della spesa e la data di oggi. Salva:
     la copia compare in cima. Eliminala con il tocco lungo.
   - Un tocco normale (breve) apre ancora Modifica spesa.
2. **Impostazioni**: ora ci sono cinque righe: Budget mensile, **Categorie** ("4 categorie, 4 sottocategorie"),
   **Metodi di pagamento** ("Contanti, Carta"), Backup e, sotto la riga, **Informazioni** ("Versione 0.6.0 · dati solo
   su questo telefono"), che non si tocca.
3. **Categorie.** Tocca la riga Categorie.
   - **Trascina** una categoria tenendo il dito sulle due lineette a sinistra e portala più in basso. Torna nella Home e
     tocca +: a parità di uso le categorie seguono il nuovo ordine (le più usate restano prime).
   - Tocca la **freccia** a destra di Alimentari: si aprono le sottocategorie. Trascinale dalle lineette a destra.
     Tocca "**Aggiungi sottocategoria**" e creane una. Tocca una sottocategoria: si apre una finestra per rinominarla,
     archiviarla o (se non ha spese) eliminarla.
   - Tocca una **categoria**: si apre "Modifica categoria". Cambia nome, colore o icona e tocca "Salva modifiche": la
     Home mostra subito il nuovo colore, **i totali non cambiano**.
   - In "Modifica categoria" di una categoria con spese c'è **Archivia** ma non Elimina. Tocca **Archivia**: la categoria
     va in "Archiviate" in fondo. Nella Home le sue spese ci sono ancora e **speso e residuo sono gli stessi**; in Nuova
     spesa la categoria non c'è più. Tocca **Ripristina**: torna in fondo all'elenco.
   - Crea una categoria nuova con il **+** in alto, senza spese: in "Modifica categoria" c'è **Elimina**, che chiede
     conferma.
   - Prova un nome già usato (anche con maiuscole o spazi diversi): l'app lo rifiuta e dice cosa fare.
4. **Metodi di pagamento.** Sotto il metodo che Nuova spesa ti proporrebbe c'è "Ultimo usato: proposto alla prossima
   spesa". In "Archiviati" c'è **Bonifico**: tocca **Ripristina**. Con il **+** crea un metodo nuovo (per esempio
   "Satispay"), trascinalo dove vuoi e controlla che Nuova spesa lo mostri in quell'ordine. Toccando un metodo lo
   rinomini, lo archivi o (se mai usato) lo elimini.
5. **Annulla e Elimina insieme.** Crea una categoria "Prova" con una sola spesa. Elimina la spesa dalla Home e, entro 10
   secondi, vai in Impostazioni → Categorie → Prova: **Elimina non c'è** (la spesa può ancora tornare). Aspetta qualche
   secondo, esci e rientra: ora Elimina c'è.
6. Cambia il tema del telefono in **scuro** e ricontrolla Categorie, Modifica categoria, Metodi di pagamento e
   Impostazioni.

**Seconda parte, sul tuo telefono vero** (con la 0.5.0 e i tuoi dati veri):
1. **Prima di aggiornare fai un export**: Impostazioni → Backup → Esporta dati, e tieni una copia del file anche fuori
   dal telefono.
2. Installa la 0.6.0 **sopra** la 0.5.0, dal file come le altre volte, **senza disinstallare**.
3. Apri Spicci: spese, budget e totali devono essere quelli di prima. In Impostazioni guarda le righe nuove; prova con
   calma riordino, tocco lungo e archiviazione sui tuoi dati (archiviare non cambia nessun totale e si annulla con
   Ripristina).

Dopo il collaudo, sul telefono vero: installa la **0.6.1** sopra la 0.6.0 (export prima, come sempre) e guarda le
icone in Metodi di pagamento e nel chip del metodo di Nuova spesa.

## Cosa doveva provare l'utente (collaudo M4, superato il 30/11/2026)

**Prima parte, sul telefono virtuale** (già acceso, versione 0.5.0). Dentro ci sono i dati di prova della prova di
reinstallazione: 60 spese da agosto a novembre, budget 1.400 € superato a novembre.

1. Tocca **Impostazioni**: sotto "Budget mensile" c'è la riga **Backup** con "Ultimo export oggi". Toccala.
2. La pagina **Backup** mostra "Ultimo export", la data di oggi e "Oggi · avviso dopo 30 giorni". Tocca **Esporta dati**:
   si apre il selettore di file di Android, con il nome già scritto (`spicci-backup-` e la data). Tocca **Salva**.
   Torni in Backup con "Export riuscito".
3. Torna alla Home e aggiungi una spesa qualsiasi, per esempio 99 €. Annotati il residuo del mese.
4. Impostazioni → Backup → **Importa da file**: scegli il file appena salvato (il più recente). Compare la domanda
   "Sostituire tutti i dati con il backup del …? Contiene N spese. I dati attuali andranno persi.". Prova prima
   **Annulla**: non cambia niente (la spesa da 99 € c'è ancora). Poi rifallo e tocca **Sostituisci**: "Import
   riuscito". Nella Home la spesa da 99 € non c'è più e il residuo è tornato quello di prima.
5. Prova un file rovinato: Importa da file e scegli **`spicci-rovinato.json`** (un backup tagliato a metà, preparato
   apposta nella cartella Download). Deve comparire "Questo file non è un backup valido di Spicci. I tuoi dati non sono
   cambiati." e i dati restano quelli.
6. Cambia il tema del telefono in **scuro** e ricontrolla Impostazioni e Backup.

**Seconda parte, sul tuo telefono vero** (con la 0.4.0 e i dati di prova). Qui provi anche la reinstallazione:
1. Installa la 0.5.0 **sopra** la 0.4.0, dal file come le altre volte (senza disinstallare). Apri Spicci: le spese di
   prova devono esserci ancora, e in Impostazioni compare **Backup · Nessun export**.
2. Impostazioni → Backup → **Esporta dati** → salva il file in **Download** (o dove preferisci, ma ricordati dove).
   Controlla con l'app File che il file `spicci-backup-…json` ci sia. Annotati quante spese ci sono e il totale speso
   del mese nella Home.
3. **Disinstalla** Spicci (tieni premuta l'icona → Disinstalla). Il file di backup resta nella cartella.
4. Reinstalla la 0.5.0 dal file. Spicci si apre vuota ("Nessun budget impostato", "Nessun export").
5. Impostazioni → Backup → **Importa da file** → scegli il file del punto 2 → **Sostituisci**. Controlla che tornino
   tutte le spese, le categorie, il budget e lo stesso totale della Home. In Backup la data dell'ultimo export è quella
   del file.

**Dopo questo collaudo puoi iniziare a usare Spicci con i dati veri.** Da lì in poi:
- gli aggiornamenti si installano **sempre sopra** la versione che hai, **mai disinstallare** (disinstallare cancella i
  dati);
- **prima di ogni aggiornamento fai un export** e tieni una copia del file anche fuori dal telefono (per esempio su
  Google Drive o sul PC);
- dopo 30 giorni senza export, Impostazioni e Backup te lo ricordano con un avviso rosso.

Se va tutto bene, rispondi "collaudo ok"; altrimenti scrivi cosa non va. Puoi anche rispondere alle domande aperte qui
sopra.

## Cosa doveva provare l'utente (collaudo M3, superato il 29/11/2026)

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
