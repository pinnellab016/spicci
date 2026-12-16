# Spicci

App Android per registrare le spese e vedere in ogni momento quanto si è speso del budget del mese.

Nessun account, nessun server, nessuna pubblicità: **l'app non ha il permesso di accedere a internet**.
I dati restano sul telefono; l'unico modo per farli uscire è il file di backup che crei tu.

<p>
  <img src="docs/img/home.png" width="240" alt="Home: speso del mese, budget e spese">
  <img src="docs/img/home-scuro.png" width="240" alt="Home in tema scuro">
  <img src="docs/img/report.png" width="240" alt="Report per categoria">
</p>

## Cosa fa

- **Inserire una spesa è l'azione più veloce**: importo, categoria, conferma.
- Lo speso del mese sempre in vista, con il budget, i giorni che mancano e quanto si può spendere al giorno.
- Categorie e sottocategorie, nota e metodo di pagamento facoltativi. I metodi sono divisi tra contanti e pagamento
  elettronico.
- Report: ripartizione per categoria, andamento sul budget, confronto tra mesi, anche per un solo metodo di pagamento.
- Backup e ripristino su file, eliminazione delle spese per mese, anno o tutto l'archivio.
- Tema chiaro e scuro. Importi sempre esatti (centesimi interi, mai numeri con la virgola mobile).

## I tuoi dati restano tuoi
Spicci non ha il permesso di accedere a internet: non può inviare niente a nessuno, nemmeno volendo. Non ci sono account, pubblicità o statistiche d'uso. Le spese restano sul telefono e l'unico modo per farle uscire è il file di backup che crei tu.

## Installazione

Serve Android 14 o successivo.

1. Scarica `spicci-<versione>.apk` dalla pagina [Releases](../../releases/latest).
2. Aprilo sul telefono. Android chiede di permettere l'installazione da questa fonte, perché l'app non arriva
   dal Play Store; Play Protect può mostrare un avviso "app non riconosciuta": scegli "Installa comunque".
3. Per aggiornare, installa la nuova versione **sopra** quella vecchia: le spese restano. Prima conviene fare un backup.

### Verificare che l'APK sia autentico

Ogni versione è firmata con la stessa chiave. L'impronta SHA-256 del certificato è:

```
c8e1f8109dbdd5b5ff7c2859f5a0904e2cf3c8b42b0264d9e58e5b3e3f88ad59
```

Con gli strumenti di Android: `apksigner verify --print-certs spicci-<versione>.apk`.

## Come è stata costruita

L'app è stata progettata e scritta con un agente di programmazione (Claude Code), a tappe, con collaudo dell'autore
alla fine di ognuna. Il percorso è documentato nel repository:

- [`docs/SPEC.md`](docs/SPEC.md): i requisiti;
- [`docs/PIANO-TECNICO.md`](docs/PIANO-TECNICO.md): stack, struttura, database, test;
- [`docs/design/`](docs/design/): colori, misure e mockup approvati;
- [`docs/storia/`](docs/storia/): cosa è successo in ogni tappa, verifiche e collaudi.

Tecnologie: Kotlin, Jetpack Compose, Room. Test con JUnit, Robolectric, Roborazzi e Maestro.

### Compilare da sé

```
./gradlew assembleDebug        # APK di prova
./gradlew testDebugUnitTest    # test
```

Un APK compilato da sé è firmato con una chiave diversa: per il telefono è un'altra app e non può
aggiornare quella scaricata da qui.

## Licenza

[MIT](LICENSE).
