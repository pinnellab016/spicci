# Decisioni chiuse con l'utente nei collaudi (M3–M5)

Spostato da `docs/STATO.md` il 30/11/2026.

## Domande chiuse nei collaudi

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
- Decise il 2/12/2026 (M7, sessione A): icona "Pila di monete" (`docs/design/icona/`); le spese con data dopo il mese in
  corso si segnalano con un testo nella Home (da fare in sessione B); barre di Mesi con area di tocco di almeno 48 dp e
  barre non scelte più scure (da fare in sessione B). Dettagli in `docs/SPEC.md`, "Chiarimenti".
