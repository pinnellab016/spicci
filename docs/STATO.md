# Spicci — Stato dei lavori

Aggiornato il 17 novembre 2026, fine sessione M0.

## Dove siamo

**Tappa M0 (Scheletro): completata e collaudata dall'utente il 17/11/2026 ("Tutto ok" su tutte le prove,
comprese le due copie del keystore).** Prossima tappa: M1 (Inserimento). Si parte solo con il via dell'utente.

L'APK release firmato (`versionCode 1`, `versionName 0.1.0`) è installato sul telefono virtuale
`Medium_Phone_API_37.0`. L'app mostra tre schede vuote (Home, Report, Impostazioni) e segue il tema chiaro e scuro.

Verifiche di uscita M0 (piano, sezione 7):

| Verifica | Esito |
| --- | --- |
| CI verde | Sì, GitHub Actions run 43990019058 (commit `9fbaefe`) |
| APK firmato sul telefono | Sì, sul telefono virtuale (l'utente ha scelto il virtuale al posto dell'USB) |
| Controllo permessi attivo | Sì, `checkReleaseManifestPermissions` in locale e in CI; provato anche che fallisce con un permesso aggiunto |
| Test DAO verde in locale e in CI | Sì, `PaymentMethodDaoTest` su Windows e su Linux (CI) |

## Versioni fissate

Riconfermate il 17/11/2026 su Google Maven, Maven Central e note di rilascio di AGP. Sono tutte in `gradle/libs.versions.toml`, tranne Gradle, che sta nel wrapper.

| Voce | Versione |
| --- | --- |
| Android Gradle Plugin (Kotlin integrato) | 9.5.1 |
| Gradle (wrapper) | 9.6.0, predefinita per AGP 9.5; lint segnala la 9.9.1, lasciata apposta |
| Kotlin | 2.4.21 (verificato con `buildEnvironment`: AGP porta 2.2.10, la versione effettiva sale a 2.4.21) |
| KSP | 2.3.14 (da KSP 2.3 la versione non dipende più da Kotlin) |
| Compose BOM | 2026.09.00 |
| Room 3 | 3.0.3 (plugin Gradle `androidx.room3`, blocco `room3 { }`) |
| SQLite bundled (e `-jvm` per i test) | 2.7.1 |
| Navigation 3 | 1.2.1 |
| Lifecycle | 2.11.0 (solo `runtime-compose` per ora) |
| Activity Compose | 1.13.0 |
| Core KTX | 1.19.1 |
| kotlinx.serialization | 1.13.0 (solo `core`, per le chiavi di Navigation 3) |
| JUnit / Robolectric / androidx.test core / coroutines-test | 4.13.2 / 4.18 / 1.7.0 / 1.11.0 |
| SDK | minSdk 34, compileSdk 37, targetSdk 37, Build Tools 36.0.0 |
| JDK | Java di Android Studio (JBR 25.0.4) in locale; Temurin 17 in CI; bytecode 17 |
| Azioni GitHub | checkout v7, setup-java v6, gradle/actions/setup-gradle v6, upload-artifact v7 |

Rilevate ma non ancora usate (da aggiungere quando servono, versioni del 17/11/2026): DataStore 1.3.0,
kotlinx.serialization-json 1.13.0, Reorderable 3.1.0, Turbine 1.2.1, Roborazzi 1.79.0,
`lifecycle-viewmodel-navigation3` 2.11.0.

## Ambiente del PC

- Windows 11, RAM 15,2 GB (sotto i 16 GB consigliati per l'emulatore), disco C: con circa 20 GB liberi.
- Android Studio 2026.2.2; SDK in `%LOCALAPPDATA%\Android\Sdk` con platform 37, Build Tools 36.0.0 e Platform-Tools.
- Variabili utente: `ANDROID_HOME`, `JAVA_HOME` (JBR di Android Studio), `GRADLE_USER_HOME=D:\gradle-home`.
  Nel PATH: platform-tools, emulator, `C:\maestro\bin` e GitHub CLI.
- Android CLI 1.1 (winget), inizializzato con `android init`. Usare sempre `--no-metrics`.
- Maestro 2.12.1 in `C:\maestro` (non ancora usato).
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
| SDK incompleto all'inizio (setup di Android Studio interrotto) | Android Studio lo ha completato da solo |
| `android emulator start` rinuncia dopo 300 s con poca RAM libera | Avvio diretto con `emulator.exe -no-snapshot-load` (74 s a freddo) |
| GitHub CLI: installer MSI fallito due volte (errore 1603, poi file bloccato) | Terzo tentativo: zip portatile ufficiale con impronta verificata |
| Icone Material: `?attr/colorControlNormal` inesistente senza AppCompat | Rimosso l'attributo `tint`: il colore lo dà Compose |
| Plugin Room 3: la guida KMP mostra il blocco `room { }` | Il plugin registra l'estensione `room3` (letto nel bytecode del plugin) |
| Room 3 + Robolectric su Windows, tentativo 1: `UnsatisfiedLinkError: no sqliteJni` (la variante Android del driver non ha la libreria per Windows) | Tentativo 2, primo ripiego del piano: `testImplementation` di `sqlite-bundled-jvm`. Passa |
| Su Windows, la copia di `sqlite-bundled-jvm` trasformata da Gradle non contiene la libreria Linux | Il jar originale la contiene; in CI (Linux) il test passa |
| Prima creazione del keystore non riuscita (probabile sintassi cmd/PowerShell) | Comando ridato in entrambe le forme; seconda volta riuscita |

## Scostamenti dal piano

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
  `surfaceVariant`=`surfaceContainerHighest`, `surfaceTint`=`primary`. Gli `inverse*` restano quelli predefiniti di Material.
  Lo snackbar (M2) va colorato dal mockup `home-spesa-eliminata.html`: sfondo `#1A1B20`, testo `#F9F9FF`, azione `#69E5D5`.
- **Icona dell'app:** è ancora quella standard di Android, mancando un'icona nei documenti di design.
- **R8 spento** fino a M7, come da tabella milestone. Nei comandi chiave del piano `assembleRelease` è indicato "con R8".
- **`versionName`:** schema scelto `0.<tappa+1>.0` (M0 = 0.1.0, M1 = 0.2.0…, M7 = 1.0.0).
- **`android init`** ha installato la skill `android-cli` anche nelle cartelle di altri assistenti
  (`.gemini`, `.codex`, `.cursor`, …) dell'utente. Effetto collaterale innocuo, segnalato.

## Cose da sapere per M1

- **Schema completo ancora alla versione 1.** L'APK consegnato contiene `AppDatabase`, ma nessun codice lo apre:
  sul telefono non esiste alcun file di database. In M1 si può riscrivere lo schema completo come versione 1
  e rigenerare `app/schemas/.../1.json`. Dalla prima build che apre il database in poi valgono le migrazioni.
- La tabella `payment_method` di M0 segue già lo schema del piano. Il seed (Contanti, Carta, Bonifico) va aggiunto in M1/M2.
- Per i ViewModel per schermata servirà `lifecycle-viewmodel-navigation3` (decoratori delle entry di Navigation 3).
  Leggere prima la documentazione con `android docs`.
- Per Maestro servirà `testTagsAsResourceId = true` sulla radice Compose.
- `AppContainer` e `SpicciApp` non esistono ancora: nascono in M1 con il primo repository.
- La CI segnala che `ubuntu-latest` passa a Ubuntu 26: nessuna azione richiesta per ora.

## Domande aperte all'utente

- Disattivare le statistiche anonime di Maestro (`MAESTRO_CLI_NO_ANALYTICS`)? Chiesto più volte, ancora senza risposta.
  Non lanciare Maestro prima della risposta.
- Accanto al keystore c'è un file `spiccipswd`, mai aperto dall'agente. Consigliato di non tenere la password accanto
  alla chiave: decide l'utente.

## Cosa deve provare l'utente (collaudo M0)

Sul telefono virtuale, già acceso con l'app installata:

1. Nel cassetto delle app c'è **Spicci** (senza "(debug)"). Aprila.
2. Si vede la scheda **Home** con una frase e la barra in basso: Home, Report, Impostazioni. Home è evidenziata.
3. Tocca **Report** e poi **Impostazioni**: la voce evidenziata cambia e cambia la frase.
4. Da Report o Impostazioni premi **Indietro**: torni alla Home. Dalla Home, Indietro chiude l'app.
5. Cambia il tema del telefono in **scuro** (Impostazioni di Android → Display → Tema scuro, oppure dalla tendina rapida):
   l'app diventa scura, con il testo leggibile.
6. Impostazioni di Android → App → Spicci → Autorizzazioni: **nessuna autorizzazione** richiesta.
7. Conferma di aver fatto **due copie** di `spicci-release.jks` in posti diversi.
