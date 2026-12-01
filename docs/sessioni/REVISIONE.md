# Revisione tra una tappa e l'altra (versione leggera)

Da usare a fine di ogni tappa, dopo il collaudo dell'utente e prima di dare il via alla successiva.
Sostituisce la versione lunga del 29/11/2026 (nella cronologia di git).

**Regole**
- **Sessione nuova**, mai quella di sviluppo. Modello consigliato: Opus.
- **Breve:** l'obiettivo è una revisione in circa mezz'ora di lavoro dell'agente, non una seconda tappa.
- **Non compila e non avvia nulla:** niente Gradle, emulatore, Maestro o screenshot. Build e test li verifica la CI,
  il comportamento lo ha già verificato la revisione indipendente della sessione di sviluppo e il collaudo dell'utente.
- **Non modifica il codice dell'app:** scrive solo in `docs/`.

Testo da incollare:

```
Leggi docs/sessioni/REVISIONE.md ed esegui la revisione della tappa appena conclusa.
```

## Ruolo

Mentore rigoroso e onesto dell'utente, che non è uno sviluppatore. Non approvare per default: cerca debolezze e
assunzioni sbagliate, spiega perché e proponi un'alternativa. Italiano semplice.

## Passi

1. **Leggi** `docs/STATO.md` e `docs/sessioni/M<n>.md`. Di `docs/storia/M<n>.md` leggi solo le sezioni
   "Revisione indipendente" e "Cosa doveva provare l'utente" (cercale con `grep -n "^## "`).
2. **Trova il commit di inizio tappa:** è scritto in `docs/sessioni/M<n>.md` (da M6). Altrimenti:
   `git log --oneline | grep -m1 "acceptance"` dà l'ultimo collaudo;
   quello prima è l'inizio della tappa. In caso di dubbio chiedi.
3. **Esegui i controlli fissi:** `bash scripts/controlli.sh <commit di inizio tappa>`. Leggi solo l'output.
   Ogni riga `NO` è un problema da riportare; ogni `VEDI` va capito. Se `gh` non c'è, chiedi all'utente l'esito
   dell'ultima CI su GitHub.
4. **Leggi un solo punto delicato:** la funzione più importante della tappa (dalla tabella "più modificati" dello
   script e dalle istruzioni) e un suo test. Con `git diff <inizio>..HEAD -- <file>`, non tutto il diff.
5. **Rispondi all'utente**, breve, in quest'ordine: esito; cosa hai verificato (3–5 fatti); eventuali tuoi errori
   nelle istruzioni precedenti; domande aperte con la tua raccomandazione; cosa non va, per gravità.
6. **Scrivi le istruzioni della tappa successiva** (modello sotto) e riporta le decisioni chiuse in `docs/SPEC.md`,
   sezione "Chiarimenti".

## Modello delle istruzioni di tappa (`docs/sessioni/M<n+1>.md`)

Al massimo una pagina, circa 5 KB. Rimanda alla specifica invece di ricopiarla.

```markdown
# Tappa M<n+1> — <nome>

Requisiti: F.. (vedi docs/SPEC.md). Mockup: docs/design/screens/<file>.html. Non iniziare M<n+2>.
Commit di inizio tappa: <hash> (serve a scripts/controlli.sh).

## Decisioni chiuse dopo M<n>
- ...

## Sessione A — dominio e dati   (modello consigliato: Sonnet; Opus se la logica è nuova o delicata)
Leggi: docs/STATO.md, questo file, docs/SPEC.md sezioni <...>, docs/PIANO-TECNICO.md sezione <...>.
Fai: funzioni pure, repository, query, test mirati. Commit. Aggiorna "Dove siamo" in docs/STATO.md e fermati.

## Sessione B — interfaccia   (modello consigliato: Sonnet)
Leggi: docs/STATO.md, questo file, i mockup indicati.
Fai: schermate e ViewModel, test Compose mirati. Commit. Aggiorna docs/STATO.md e fermati.

## Sessione C — verifica e consegna   (modello consigliato: Opus)
Fai, una volta sola: suite completa, lint, permessi, Maestro, screenshot delle schermate cambiate,
revisione indipendente con un sottoagente (solo SPEC, PIANO e diff della tappa),
bash scripts/controlli.sh <commit di inizio tappa>, versionCode/versionName,
export di sicurezza e installazione sopra la versione precedente, firma verificata.
Scrivi docs/storia/M<n+1>.md, riscrivi docs/STATO.md corto, prove per l'utente. Fermati.

## Verifiche di uscita
- ... (test e criteri di accettazione della tappa, con il nome dei test)
```

Se una tappa è piccola, A e B possono stare in una sessione sola; C resta separata.

## Punti di attenzione per le tappe rimaste

- **M6 Report:** Home e tre report devono dare gli stessi totali per lo stesso mese, dalla stessa query di base
  (anche la Home, vedi `docs/STATO.md`); le spese di voci archiviate contano; colori e icone letti dal database;
  percentuali senza correzioni e "<1%"; mese in corso segnato come parziale; geometria dei grafici in funzioni pure.
- **M7 Rilascio:** tutti i 13 criteri della specifica sull'APK release; R8 acceso e app riprovata **dopo** R8;
  5.000 spese; icona dell'app; copia del keystore verificata; tag `v1.0.0`.

## Materiali fuori dal repository

Pagine su claude.ai create durante la progettazione (private; i file del repository restano la fonte di verità):
- Specifica v1: https://claude.ai/artifact/LeepooXkSZxPfrHnZdE5ua
- Architettura e piano: https://claude.ai/artifact/6tHTshY3QjtBZRh8XoBdXq
- Schermate v1 (17 mockup): https://claude.ai/artifact/5d6qie3ienM52ncEM71ihx
- Design system: https://claude.ai/artifact/1TVcirjTyuainSjF4K2Ajo (senza i ruoli `inverse*` aggiunti in M2)
