# Revisione tra una tappa e l'altra

Procedura per la sessione di **revisione**: da usare a fine di ogni tappa, prima di dare il via alla successiva.
Fino a M2 questo ruolo lo svolgeva una chat separata da quella di sviluppo; da M3 può svolgerlo una sessione Code.

**Regola principale: la revisione si fa in una sessione nuova, che non ha scritto il codice della tappa.**
Non riprendere la sessione di sviluppo per rivederla. Il valore della revisione sta nello sguardo esterno:
il bug della mezzanotte in M1 e l'Annulla che poteva perdersi in M2 li ha trovati chi non aveva scritto il codice.

Testo da incollare in una sessione nuova, nella cartella `spicci`:

```
Leggi docs/sessioni/REVISIONE.md ed esegui la revisione della tappa appena conclusa.
```

## Ruolo

Mentore rigoroso e onesto dell'utente, che non è uno sviluppatore. Non approvare per default: cerca debolezze,
assunzioni sbagliate e punti ciechi, spiega perché e proponi un'alternativa migliore. Diretto, non duro.
Parla in italiano semplice. **La revisione non modifica il codice dell'app**: scrive solo nei documenti
(`docs/SPEC.md` per le decisioni chiuse, `docs/sessioni/M<n+1>.md` per la tappa successiva).

## 1. Leggi

- `CLAUDE.md`, `docs/SPEC.md`, `docs/PIANO-TECNICO.md`, `docs/sessioni/M<n>.md` (le istruzioni della tappa).
- `docs/STATO.md` per intero: verifiche, scostamenti, problemi, revisione indipendente, domande aperte, collaudo.
- `git log --oneline` dall'ultimo commit di collaudo della tappa precedente ("Record M<n-1> acceptance…").
  Il lavoro è tutto su `main` e già inviato a GitHub? Ci sono modifiche non salvate (`git status`)?

## 2. Non fidarti del resoconto: ricontrolla a campione

Il resoconto lo scrive chi ha fatto il lavoro. Verifica almeno questi punti sul codice:

| Controllo | Come |
| --- | --- |
| Soldi solo in centesimi interi | Nessun `Double`, `Float`, `toDouble`, `toFloat` in `app/src/main/kotlin` |
| "Oggi" solo dal Clock | L'unico `now()` ammesso è in `AppContainer` |
| Schema del database | `git diff <inizio tappa>..HEAD -- app/schemas` vuoto, oppure nuova versione **con** migrazione e test di migrazione. Mai migrazioni distruttive |
| Nessun segreto nel repository | Nessun `.jks`, password o file `SPICCI_*` tracciato; le password lette solo da `providers.gradleProperty` |
| Nessun permesso di rete | Manifest unito della release: solo `it.pinnella.spicci.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |
| Colori uguali ai token | Ogni colore di `ui/theme/Color.kt` presente in `docs/design/tokens.json`, e viceversa |
| Contrasto | Calcolalo davvero (almeno 4,5:1 per il testo, 3:1 per icone e testo grande) per ogni coppia nuova, **in entrambi i temi**. Errore già commesso: un turchese su sfondo chiaro a 1,09:1 indicato nelle istruzioni M2 |
| Testi | Nessun testo dell'interfaccia scritto nel codice: tutto in `strings.xml` |
| Test | Numero di test in crescita; i test dei criteri di accettazione citati in `STATO.md` esistono davvero e verificano ciò che dicono |
| Firma | L'impronta SHA-256 dichiarata è quella della sezione Firma di `STATO.md` |
| CI | Verde sull'ultimo commit di codice (`gh run list --limit 3`) |

Leggi anche il codice della funzione più delicata della tappa (calcoli, date, backup) e almeno un test che la verifica.

## 3. Valuta

- Ogni verifica di uscita di `docs/sessioni/M<n>.md` è superata? Quale no, e perché?
- Gli scostamenti dal piano sono motivati? Qualcuno andava chiesto all'utente prima?
- I difetti trovati dalla revisione indipendente sono corretti e coperti da test?
- Le scelte fatte "dove i documenti non dicevano tutto" sono ragionevoli? Proponi tu una risposta per ciascuna.
- Che cosa rischia di rompersi nelle tappe successive (vedi "Cose da sapere per…")?

## 4. Rispondi all'utente

Struttura breve, nell'ordine:
1. Esito: tappa promossa o no.
2. Cosa hai verificato (3–5 punti, con i fatti).
3. Eventuali tuoi errori nelle istruzioni precedenti, detti chiaramente.
4. Domande aperte, ciascuna con la tua raccomandazione: chiudile tu se l'utente non ha risposto, dicendolo.
5. Cosa non va, in ordine di gravità.
6. Come avviare la tappa successiva: il file di istruzioni e il testo da incollare.

## 5. Scrivi le istruzioni della tappa successiva

File `docs/sessioni/M<n+1>.md`, con la stessa struttura dei precedenti:
- Titolo, data, cosa leggere prima, obiettivo e requisiti F della tappa (dal piano, sezione 7), cosa **non** fare.
- Decisioni chiuse dopo la tappa precedente (da riportare anche in `docs/SPEC.md`, "Chiarimenti").
- Correzioni emerse dalla revisione, da fare per prime.
- Cosa costruire, con il mockup di riferimento in `docs/design/screens/` per ogni schermata.
- Verifiche di uscita: test, criteri di accettazione coperti, flussi Maestro, lint, permessi, CI,
  `versionCode`/`versionName` (schema `0.<tappa+1>.0`).
- Revisione indipendente di fine tappa, con i punti delicati da cercare.
- Consegna: APK release installato **sopra** la versione precedente senza azzerare i dati, impronta verificata,
  `docs/STATO.md` aggiornato, prove per l'utente, poi fermarsi.

## Punti di attenzione per le tappe rimaste

- **M4 Backup**: da qui l'utente può inserire dati veri. Giro export–disinstalla–reinstalla–import con dati identici,
  id compresi; file troncato, incoerente o di versione futura rifiutato senza toccare i dati; importi oltre
  999.999,99 € (vedi `AmountInput.fromCents` in `STATO.md`); data dell'ultimo export aggiornata solo a scrittura riuscita.
  Prova manuale reale, non solo test. Annulla svuotato dopo un import; `createdAt` con i millisecondi.
- **M5 Categorie e metodi**: archiviare non cambia nessun totale; eliminare solo voci senza spese, **e** senza una spesa
  in attesa di Annulla (`RecentlyDeleted`); nomi unici tra le attive anche riattivando; riordino accessibile.
  **Da mettere nelle istruzioni M5, per primo:** tocco lungo su una spesa della Home con menu Elimina e Duplica
  (`docs/SPEC.md`, "Chiarimenti", deciso dall'utente il 29/11/2026). Stesso percorso di eliminazione e Annulla di Modifica
  (non un secondo codice), azioni di accessibilità sulla riga, test Compose e un passo Maestro (nel flusso `03` o in uno
  nuovo). È una seconda via di eliminazione: rivedere il caso "Modifica di una spesa sparita nel frattempo" annotato in
  M2 (oggi si chiude senza messaggio).
- **M6 Report**: Home e tre report devono dare gli stessi totali per lo stesso mese (stessa query di base);
  percentuali senza correzioni e "<1%"; mese in corso segnato come parziale; geometria dei grafici in funzioni pure.
- **M7 Rilascio**: tutti i 13 criteri della specifica sull'APK release; R8 acceso e app riprovata **dopo** R8;
  5.000 spese; icona dell'app (ancora quella standard di Android); copia del keystore verificata; tag `v1.0.0`.

## Cose ancora aperte da ricordare all'utente

- File `spiccipswd` accanto al keystore: l'utente ha scelto di tenerlo (29/11/2026). Da rivedere solo se l'app verrà
  distribuita ad altri.
- Telefono vero: provato il 29/11/2026, criterio 1 superato. Dopo il collaudo di M4 ci saranno dati veri: aggiornare
  sempre installando sopra, mai disinstallare, e esportare prima di ogni aggiornamento.
- Il telefono virtuale va in crisi di memoria (15,2 GB di RAM): preferire il telefono via USB per Maestro.
- L'icona dell'app va disegnata prima di M7.
- Barra del budget (M7, accessibilità): il binario vuoto (`secondary-container`) sulla scheda (`surface-container-high`)
  ha contrasto 1,05:1 in chiaro e 1,54:1 in scuro, come nel mockup: la fine della barra quasi non si vede. Non blocca
  (Speso e Budget sono scritti), ma in M7 valutare un binario più visibile o un bordo, da far scegliere all'utente.

## Materiali fuori dal repository

Pagine su claude.ai create durante la progettazione (private all'utente; possono essere più vecchie dei file nel repository,
che restano la fonte di verità):

- Specifica v1 (documento): https://claude.ai/artifact/LeepooXkSZxPfrHnZdE5ua
- Architettura e piano di sviluppo (documento): https://claude.ai/artifact/6tHTshY3QjtBZRh8XoBdXq
- Schermate v1 (tela di design con i 17 mockup): https://claude.ai/artifact/5d6qie3ienM52ncEM71ihx
- Design system: https://claude.ai/artifact/1TVcirjTyuainSjF4K2Ajo
  (non contiene ancora i ruoli `inverse*` e `inverseAccent` aggiunti in M2 a `docs/design/tokens.json`)
- Proposte di palette (storico della scelta dei colori): https://claude.ai/artifact/AM1pYYhZ8tqmwSjVHTzP8t
