# Spicci

App Android personale per registrare le uscite e mostrare il residuo del budget mensile.
Un utente, un telefono, nessun server. L'utente non è uno sviluppatore: decide e collauda l'APK.

Leggere prima di lavorare:
- `docs/SPEC.md` — requisiti (fonte di verità).
- `docs/PIANO-TECNICO.md` — stack, struttura, database, test, milestone.
- `docs/design/` — colori e misure (`tokens.json`, `README.md`) e i mockup approvati (`screens/`).
- `docs/STATO.md` — a che punto siamo (aggiornarlo a fine sessione).

## Principi non negoziabili
1. Inserire una spesa è l'azione più veloce dell'app.
2. Nessun permesso di rete. L'unica uscita dei dati è il file di backup.
3. Importi sempre in centesimi interi (Long). Mai Double o Float per il denaro.

## Come si lavora
- Una tappa alla volta (M0…M7). A fine tappa: fermarsi, consegnare l'APK, aspettare il collaudo.
- Se la specifica è ambigua o contraddittoria: fermarsi e chiedere, non interpretare.
- Chiedere conferma prima di installare qualunque cosa sul PC.
- Ogni sessione parte senza memoria: tutto ciò che serve alla prossima va scritto in `docs/STATO.md`.
- Parlare all'utente in italiano, senza gergo: cosa è stato fatto, cosa deve provare, cosa non va.

## Architettura
- `domain/`: Kotlin puro, nessun import Android o Room. Qui stanno tutte le regole di calcolo.
- `data/`: Room, repository, backup, preferenze. Dipende da `domain`.
- `ui/`: Screen + ViewModel + UiState per funzione. Non accede mai ai DAO.
- SQL fa solo filtri e somme. Ogni regola di business è una funzione pura con test.
- "Oggi" arriva dal `Clock` iniettato. Vietato `LocalDate.now()` senza clock.
- Le date sono LocalDate salvate come epochDay. Mai passare da Instant o fusi.
- Versioni solo in `gradle/libs.versions.toml`.
- `applicationId` e namespace: `it.pinnella.spicci`.

## Definizione di "fatto"
- Test, lint e controllo dei permessi verdi in locale e in CI.
- Ogni nuova regola di calcolo ha test, casi limite inclusi.
- Ogni schermata toccata è confrontata con il mockup (chiaro e scuro).
- Tutti i testi sono in `strings.xml`.
- Se lo schema cambia: nuova versione, migrazione, test di migrazione, schema esportato.
- A fine tappa: flussi Maestro verdi sull'APK release, `versionCode` incrementato, `docs/STATO.md` aggiornato.

## Cosa non fare
- Non aggiungere dipendenze senza motivarlo; mai librerie che richiedono INTERNET.
- Non usare migrazioni distruttive. Non cambiare applicationId né chiave di firma.
- Non mettere keystore o password nel repository, né chiedere la password all'utente.
- Non scrivere a memoria API di AGP 9, Room 3 o Navigation 3: consultare
  `android docs search` o la documentazione ufficiale.
- Non introdurre moduli, framework di DI, use case o interfacce "per il futuro".
- Non cambiare il formato di backup senza aumentare `schemaVersion`.
- Non consegnare all'utente APK di debug.
- Non aggiungere funzioni fuori perimetro (vedi "Fuori perimetro v1" nella specifica).

## Convenzioni
- Codice e identificatori in inglese; testi dell'interfaccia in italiano.
- Formato importi: `1.234,56 €`, sempre tramite `formatEuro`.
- Commit piccoli, messaggio all'imperativo, un argomento per commit.

## Comandi
Da compilare in M0, dopo averli provati su questo PC.
