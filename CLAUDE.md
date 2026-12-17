# Spicci

App Android personale per registrare le uscite e mostrare quanto si è speso del budget mensile.
Un utente, un telefono, nessun server. L'utente non è uno sviluppatore: decide e collauda l'APK.

Leggere all'inizio di ogni sessione, e solo questi:
- `docs/STATO.md` — a che punto siamo (corto: una pagina).
- Le istruzioni della sessione in `docs/sessioni/M<n>.md`, che dicono quali parti degli altri documenti servono.

Leggere solo le parti che servono, cercandole con `grep` invece di aprire i file interi:
- `docs/SPEC.md` — requisiti (fonte di verità).
- `docs/PIANO-TECNICO.md` — stack, struttura, database, test, milestone.
- `docs/design/` — colori e misure (`tokens.json`, `README.md`) e i mockup approvati (`screens/`).
- `docs/NOTE-TECNICHE.md` — solo quando si scrivono test, flussi Maestro o screenshot.
- `docs/storia/` — solo se serve un dettaglio di una tappa passata.

## Principi non negoziabili
1. Inserire una spesa è l'azione più veloce dell'app.
2. Nessun permesso di rete. L'unica uscita dei dati è il file di backup.
3. Importi sempre in centesimi interi (Long). Mai Double o Float per il denaro.

## Come si lavora
- Una tappa alla volta (M0…M7). A fine tappa: fermarsi, consegnare l'APK, aspettare il collaudo.
- Se la specifica è ambigua o contraddittoria: fermarsi e chiedere, non interpretare.
- Chiedere conferma prima di installare qualunque cosa sul PC.
- Ogni sessione parte senza memoria: tutto ciò che serve alla prossima va scritto in `docs/STATO.md`,
  che resta di una pagina. I dettagli della tappa (verifiche, revisione, confronto con i mockup, collaudo)
  vanno in `docs/storia/M<n>.md`.
- Una tappa si svolge in 2–3 sessioni corte (vedi le istruzioni della tappa), non in una sola.
- Parlare all'utente in italiano, senza gergo: cosa è stato fatto, cosa deve provare, cosa non va.

## Consumo di token
Ogni passo rielabora tutta la conversazione: più la sessione è lunga e rumorosa, più costa.
- Comandi lunghi (Gradle, test, Maestro, adb logcat) con l'output su file; nella conversazione solo esito ed errori.
  Esempio: `./gradlew testDebugUnitTest --console=plain -q > build/log-test.txt 2>&1; echo "exit $?"`,
  poi in caso di errore `grep -n -E "FAILED|error:|Exception" build/log-test.txt | head -30`.
- Durante il lavoro eseguire solo i test toccati (`--tests "it.pinnella.spicci.domain.*"`); la suite completa,
  Maestro e Roborazzi una volta sola, nella sessione di verifica finale.
- Aprire uno screenshot solo per le schermate cambiate e solo quando serve confrontarle con il mockup.
- Leggere i file per parti (`grep`, intervalli di righe), non interi, quando basta una sezione.
- Resoconti brevi: niente tabelle lunghe in `docs/STATO.md`, i dettagli vanno in `docs/storia/`.
- Se la sessione si allunga molto, fermarsi a un punto stabile, aggiornare `docs/STATO.md` e proseguire in una sessione nuova.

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
- A fine tappa: flussi Maestro verdi sull'APK release, `versionCode` incrementato, `bash scripts/controlli.sh <commit di inizio tappa>`
  senza problemi bloccanti, `docs/STATO.md` riscritto corto, `docs/storia/M<n>.md` con i dettagli.

## Cosa non fare
- Non aggiungere dipendenze senza motivarlo; mai librerie che richiedono INTERNET.
- Non usare migrazioni distruttive. Non cambiare applicationId né chiave di firma.
- Non mettere keystore o password nel repository, né chiedere la password all'utente. Il repository è pubblico:
  nemmeno i percorsi di chiave e credenziali, che stanno in `CLAUDE.local.md` (solo sul PC, ignorato da git).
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
Provati in M0 su questo PC (Windows, PowerShell, dalla radice del repository).

Ambiente: le variabili utente `ANDROID_HOME`, `JAVA_HOME` (Java di Android Studio) e
`GRADLE_USER_HOME` sono impostate. Una shell aperta prima di M0 non le vede:
in quel caso ricaricarle con
`foreach ($v in "ANDROID_HOME","JAVA_HOME","GRADLE_USER_HOME") { Set-Item "env:$v" ([Environment]::GetEnvironmentVariable($v,"User")) }`.

```
.\gradlew.bat testDebugUnitTest                  # test JVM (Robolectric incluso)
.\gradlew.bat lintDebug                          # lint, HardcodedText come errore
.\gradlew.bat assembleDebug                      # APK debug (it.pinnella.spicci.debug), solo per prove
.\gradlew.bat assembleRelease                    # APK release firmato -> app\build\outputs\apk\release\app-release.apk
.\gradlew.bat checkReleaseManifestPermissions    # fallisce se compare un permesso non ammesso
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug assembleRelease checkReleaseManifestPermissions   # come la CI
```

- Firma: le righe `SPICCI_*` stanno nel `gradle.properties` personale (fuori dal repository,
  scritte dall'utente). Non leggere né stampare quel file. Senza quelle righe il release esce non firmato.
- Verifica firma: `& "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk`
  (impronta SHA-256 attesa in `docs/STATO.md`).
- Telefono virtuale: `& "$env:ANDROID_HOME\emulator\emulator.exe" -avd Medium_Phone_API_37.0 -no-snapshot-load`
  in background, poi attendere con
  `adb wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 2; done'`.
  `android emulator start` rinuncia dopo 300 s: con poca RAM libera l'avvio può superarli.
- Installazione: `adb install -r app\build\outputs\apk\release\app-release.apk`.
- Documentazione ufficiale: `android --no-metrics docs search "..."` e `android --no-metrics docs fetch kb://...`.
- CI: `gh run list --limit 3`, `gh run watch <id> --exit-status`.
- Maestro (provato in M1, con il telefono virtuale acceso e l'APK release installato): `maestro test .maestro/`.
  Statistiche disattivate con la variabile utente `MAESTRO_CLI_NO_ANALYTICS=1`. Screenshot di errore e quelli
  di `takeScreenshot` finiscono in `%USERPROFILE%\.maestro\tests\<data>\`.
  Compose espone la selezione all'accessibilità come `checked`: nei flussi usare `checked: true`, non `selected`.
- Tema del telefono virtuale: `adb shell cmd uimode night yes` / `no`.
- Roborazzi (provato in M3): `.\gradlew.bat recordRoborazziDebug` scrive i PNG in `app\build\outputs\roborazzi\`.
  In alternativa `.\gradlew.bat testDebugUnitTest "-Proborazzi.test.record=true"`: in PowerShell il parametro va
  tra virgolette. Senza, i test girano ma non salvano immagini.
- Maestro: per le schede in basso usare gli id `tab_home`, `tab_report`, `tab_settings` (`tapOn: "Home"` può toccare
  il tasto Home di Android).
- Maestro `09_backup` (provato in M4) usa il selettore di file di Google: prima svuotare i backup vecchi con
  `adb shell rm /sdcard/Download/spicci-backup-*`. In Git Bash i comandi `adb shell` con percorsi vogliono
  `MSYS_NO_PATHCONV=1`, altrimenti `/sdcard/...` diventa un percorso di Windows.
