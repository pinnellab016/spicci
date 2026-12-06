# Rapporto sugli scostamenti tra documenti e codice — 6 dicembre 2026

Confronto tra i documenti di `docs/` e il codice del ramo `ci/dependabot` (commit `ab4ac0c`, versione 1.1.0,
`versionCode 16`). Sono elencate solo le differenze. Le regole di calcolo, i testi, il manifest, il database, il
backup e i nomi citati in `STATO.md` e `NOTE-TECNICHE.md` sono stati controllati uno per uno; dove tutto coincide
la sezione dice "Nessuno scostamento".

## SPEC.md

- **Colore dell'accento.** "Requisiti tecnici → Tema" dice ancora "accento turchese vivo `#73EEDD`". Dalla M8 il
  token `accent` in `docs/design/tokens.json` e nel codice (`ui/theme/Color.kt:92`, `:112`) è l'azzurro polvere
  `#2b4678` / `#d8e2ff`. La sezione M8 della stessa specifica cambia il colore del pulsante +, ma la riga dei requisiti
  tecnici non è stata aggiornata: la specifica si contraddice.
- **Commenti superati su F18.** Il comportamento segue la regola "Nuova spesa parte sempre con Contanti". Però due
  commenti in `ui/expense/ExpenseEditorViewModel.kt` parlano ancora dell'"ultimo metodo usato", la regola abbandonata
  dopo M6: riga 136 ("[methodId] wins over the last used one") e riga 382 ("the last used one is proposed instead").
- **`createdAt` descritto a metà.** In `domain/model/Models.kt` il commento di `Expense.createdAt` dice che "only orders
  expenses within the same day". Secondo la specifica, quel campo decide anche "Più usate" (F9, uso più recente) e
  l'avviso dei 30 giorni (F17, prima spesa inserita), e il codice lo usa per entrambi (`MostUsed.kt`,
  `BackupReminder.kt`).

## PIANO-TECNICO.md

- **Versioni della sezione 1.** La tabella riporta le versioni trovate il 16/11. Il codice usa AGP 9.5.3 (non
  9.5.1), Compose BOM 2026.11.01 (non 2026.09.00), Navigation 3 1.2.2 (non 1.2.1), Lifecycle 2.11.1 (non 2.11.0),
  Robolectric 4.18.1 (non 4.18) e `compileSdk` 37.1 (non 37). Le versioni giuste sono registrate in `STATO.md`, ma il
  piano non lo dice.
- **Turbine non è usato.** La sezione 6 prevede i test dei ViewModel "con Turbine"; Turbine non è né in
  `gradle/libs.versions.toml` né in `app/build.gradle.kts` (anche `STATO.md` lo dà come "non ancora usato").
- **Struttura della sezione 2.** Mancano tre cose elencate: la classe `Navigator` in `ui/navigation/` (la pila delle
  schermate sta direttamente in `AppScaffold.kt` con `rememberNavBackStack`), la cartella `ui/components/charts/` (i
  grafici stanno in `ui/report/TrendTab.kt` e `MonthsTab.kt`) e i converter in `data/db/` (nessun `TypeConverter`:
  date e mesi sono convertiti a mano nei repository).
- **Firme della sezione 4.** `categoryBreakdown` e `categoryDeltas` hanno un parametro in più, `positions`, usato
  per l'ordine a parità di importo (`domain/calc/Reports.kt`). Mancano dall'elenco le funzioni aggiunte dopo
  (`subcategoryTotals`, `comparisonSelection`, `ChartGeometry.kt`, `ExpensePeriods.kt`, `MonthPicking.kt`,
  `paymentMethodKind`, `defaultPaymentMethodId`, `orderByUse`, `backupStatus`).
- **"Tre query bastano" (sezione 4).** `data/db/Daos.kt` ha anche: conteggi per categoria, sottocategoria e metodo
  (eliminazione, F8 e F18), prima data di creazione (F17), data più vecchia (F22), conteggio per giorno ed
  eliminazione per intervallo (F21), conteggio delle spese oltre il mese corrente. Sono tutti filtri e somme, quindi
  la regola "SQL fa solo filtri e somme" è rispettata; cambia solo il numero.
- **Indice della tabella `expense` (sezione 3).** Il piano prevede un indice su `(subcategoryId)`; il codice ha
  `(subcategoryId, categoryId)` (`data/db/Entities.kt:92`), che serve alla chiave esterna composta.
- **Nome del flusso Maestro 08.** Il piano lo chiama `08_totali_coerenti`; il file è `.maestro/08_report.yaml`.
  Inoltre il piano non elenca i flussi `11_note_ed_elimina` e `12_scegli_mese`, aggiunti in M8.
- **Posto delle credenziali di firma (sezione 9).** Il piano dice `%USERPROFILE%\.gradle\gradle.properties`; secondo
  `CLAUDE.md` e `STATO.md` sono nel `gradle.properties` personale, in un'altra cartella.
- **Milestone M2.** Prevede "ultimo metodo"; la regola è stata sostituita da "sempre Contanti" dopo M6. La sezione 1
  lo dice, la tabella della sezione 7 no.
- **Nessuna sezione per M8.** F20, F21 e F22 e la nuova apertura di Nuova spesa (`ui/navigation/AddExpenseTransition.kt`,
  `ui/deletion/`, `ui/components/MonthPicker.kt`) non compaiono nel piano tecnico. Sono descritti solo in `SPEC.md`
  e in `docs/storia/M8.md`.

## NOTE-TECNICHE.md

- **Percorso rovinato.** Nella nota "5.000 spese (M7)" il percorso del file per Maestro è scritto `appuild\maestro\spicci-5000.json`:
  `\b` è stato perso. Il percorso giusto è `app\build\maestro\spicci-5000.json`.

## STATO.md

Nessuno scostamento: versioni, `versionCode`, nomi di funzioni, chiavi di `SavedStateHandle`, file di test e
Dependabot coincidono con il codice.

## design/README.md

- **Accento non più turchese.** Il README dice ancora che `accent` "è il turchese vivo scelto per l'app", e tra i
  principi "il turchese [indica] l'azione di aggiungere". Da M8 `tokens.json` e il codice hanno l'azzurro polvere.
- **Accento nei grafici.** Il README dice che `accent` si usa "per la serie evidenziata nei grafici". Nel codice
  `spicciColors.accent` compare solo nel pulsante + (`ui/home/HomeScreen.kt:180`) e nella sua animazione
  (`ui/navigation/AddExpenseTransition.kt:96`). I grafici di Andamento e Mesi usano `primary`, `onSurface`,
  `onSurfaceVariant` e `surfaceContainerHigh`.
- **`inverse-accent` non descritto.** Il token esiste in `tokens.json` e nel codice (pulsante Annulla della snackbar,
  `ui/expense/UndoSnackbar.kt:120`), ma il README non lo cita tra i colori estesi (`accent`, `on-accent`, `category-*`,
  `on-category`).

## design/tokens.json

Nessuno scostamento: colori chiaro e scuro, spazi (`space-1`…`space-8`) e raggi (`radius-sm`…`radius-xl`)
coincidono con `ui/theme/Color.kt` e `ui/theme/Dimens.kt`.

## design/screens/ (mockup)

- **Pulsante + turchese.** `home.html`, `home-budget-superato.html`, `home-primo-avvio.html` e
  `home-spesa-eliminata.html` mostrano ancora il + turchese `#73eedd`. L'app ha l'azzurro polvere scelto in M8.
  La specifica registra la decisione, ma i mockup non sono stati aggiornati.
- **Mockup assenti per F21 e F22.** La pagina Elimina spese e la finestra "Scegli il mese" non hanno un mockup. La
  specifica lo dice per F21; per F22 dice solo "come nel mockup" riferito al titolo.
- Il confronto immagine per immagine con l'app non fa parte di questo rapporto: è stato fatto nelle tappe (vedi
  `docs/storia/M7.md` e `M8.md`).

## design/icona/LEGGIMI.md

- **Nome del colore delle monete.** Chiama `accent` il colore `#73eedd`. Oggi `accent` è `#2b4678`. Il colore
  disegnato nell'icona è giusto (`res/drawable/ic_launcher_foreground.xml` usa `#73eedd`); è sbagliato solo il nome del
  token.

## sito/pagina-spicci.md

Nessuno scostamento.

## PRIMA-SESSIONE.md, sessioni/M1.md … M7.md, sessioni/REVISIONE.md

Sono istruzioni per sessioni già concluse, non descrizioni dello stato attuale: non sono state confrontate con il
codice. Le parti che oggi non valgono più (per esempio "ultimo metodo usato" in M2) sono state sostituite da decisioni
registrate in `SPEC.md` e `docs/storia/decisioni.md`.

## storia/M0.md … M8.md, storia/decisioni.md, storia/problemi-e-scostamenti.md

Sono il diario delle tappe concluse: non sono state confrontate con il codice.
