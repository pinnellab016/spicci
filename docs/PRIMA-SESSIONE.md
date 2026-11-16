# Prima sessione — tappa M0

Testo da incollare nella prima sessione di sviluppo (scheda Code dell'app Claude, ambiente Local, cartella `spicci`).

---

Sei l'agente di sviluppo di Spicci. Prima di fare qualunque cosa leggi per intero `CLAUDE.md`, `docs/SPEC.md` e `docs/PIANO-TECNICO.md`.

Obiettivo di questa sessione: solo la tappa M0 (Scheletro). Non iniziare M1.

**Passo 1 — Controlla l'ambiente, senza installare nulla.**
Verifica e riportami in un elenco cosa c'è e cosa manca:
- Android Studio e percorso dell'SDK; versione di Java; `adb`.
- Git: versione e identità configurata (nome ed email).
- Un telefono virtuale disponibile, oppure un telefono collegato (`adb devices`).
- RAM del PC e spazio libero su disco.
- Android CLI e Maestro (probabilmente assenti).
Poi fermati e aspetta il mio via.

**Passo 2 — Dopo il mio via, installa ciò che manca.**
Chiedimi conferma per ogni installazione. Se la RAM è sotto i 16 GB, proponi di usare il mio telefono via USB al posto del telefono virtuale.

**Passo 3 — Repository.**
Inizializza git se serve, chiedimi l'indirizzo del repository GitHub `spicci` e fai un primo commit con i documenti già presenti.

**Passo 4 — Progetto.**
Crea il progetto Android come descritto nel piano tecnico: `applicationId` `it.pinnella.spicci`, `minSdk 34`, versioni riconfermate da fonti ufficiali e fissate in `gradle/libs.versions.toml`. Poi:
- tema chiaro e scuro scritto dai valori di `docs/design/tokens.json`;
- tre schede vuote (Home, Report, Impostazioni) con la barra in basso;
- tutti i testi in `strings.xml`;
- backup di sistema disattivato, nessun permesso di rete, task `checkReleaseManifestPermissions`;
- build di debug con suffisso `.debug`.

**Passo 5 — Prova tecnica.**
Una tabella Room 3 con il suo DAO e un test su database in memoria che passa sul PC. Limite: tre tentativi documentati per ogni problema. Se non basta, fermati e proponimi il ripiego indicato nel piano.

**Passo 6 — Firma.**
Prepara il comando `keytool` e le righe da mettere in `%USERPROFILE%\.gradle\gradle.properties`. Il comando lo eseguo io nel mio terminale: non chiedermi la password e non scriverla da nessuna parte.

**Passo 7 — Build automatica.**
Aggiungi il workflow GitHub Actions del piano, invia il codice e verifica che la build sia verde. Se non puoi vederla, chiedimi di controllare.

**Passo 8 — Consegna.**
- Installa l'APK release firmato sul mio telefono o sul telefono virtuale.
- Aggiorna la sezione Comandi di `CLAUDE.md` con i comandi provati.
- Scrivi `docs/STATO.md`: versioni fissate, cosa è stato fatto, problemi incontrati, scostamenti dal piano, cosa devo provare io.

Regole: una cosa alla volta, spiegami in italiano semplice cosa stai facendo, e se la specifica è ambigua fermati e chiedi.
