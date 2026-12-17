# Spicci — Specifica v1

Stato: approvata dall'utente il 16 novembre 2026. Questa è la fonte dei requisiti. Se codice e specifica divergono, vince la specifica; se la specifica è ambigua, ci si ferma e si chiede.

## Obiettivo e principi

Spicci registra le uscite personali su un solo telefono Android e mostra in ogni momento quanto resta del budget del mese. È a uso personale: nessun account, nessun server, nessun abbonamento.

1. **Inserire una spesa è l'azione più veloce dell'app.** Dall'apertura al salvataggio servono importo, categoria e conferma.
2. **I dati restano sul telefono.** L'app non chiede il permesso di rete. L'unica uscita dei dati è il file di backup creato dall'utente.
3. **I numeri sono esatti.** Gli importi sono salvati in centesimi interi e ogni totale è coperto da test automatici.

## Decisioni prese

| Tema | Decisione |
| --- | --- |
| Utenti e dispositivi | Una persona, un telefono, dati solo in locale |
| Movimenti | Solo uscite |
| Budget | Un importo unico mensile, senza budget per categoria |
| Fine mese | Il budget si azzera: avanzo e sforamento non si riportano |
| Mese | Mese solare, dal giorno 1 all'ultimo |
| Categorie | Categorie e sottocategorie; la sottocategoria è facoltativa |
| Inserimento | Solo manuale, ottimizzato per la velocità |
| Campi facoltativi | Nota libera, metodo di pagamento |
| Report | Ripartizione per categoria, andamento sul budget, confronto tra mesi |
| Backup | Export e import su file, avviati dall'utente |
| Blocco app | Nessuno |
| Android | Versione 14 o successiva |
| Nome e identificativo | Spicci, `it.pinnella.spicci` (definitivo) |

## Requisiti

| Codice | Area | Requisito |
| --- | --- | --- |
| F1 | Spese | Aggiungere una spesa con importo, categoria e data. La data è oggi, salvo modifica. |
| F2 | Spese | Campi facoltativi: sottocategoria, metodo di pagamento, nota. |
| F3 | Spese | Modificare ed eliminare una spesa. L'eliminazione si può annullare per circa 10 secondi. |
| F4 | Spese | Elenco delle spese del mese, raggruppate per giorno, dalla più recente. |
| F5 | Spese | Consultare i mesi passati con un selettore del mese. |
| F6 | Categorie | Nessuna categoria predefinita: le crea l'utente. Una categoria si può creare anche dalla schermata Nuova spesa. |
| F7 | Categorie | Creare, rinominare e riordinare categorie e sottocategorie. Ogni categoria ha un colore (uno di dieci) e un'icona. |
| F8 | Categorie | Archiviare una categoria o sottocategoria già usata: sparisce dall'inserimento, resta in storico e report. Si elimina solo se non ha spese. |
| F9 | Categorie | L'inserimento propone per prime le categorie e sottocategorie più usate. |
| F10 | Budget | Impostare un budget mensile unico. La modifica vale dal mese corrente; i mesi passati conservano il proprio. |
| F11 | Budget | La Home mostra speso, budget e avanzamento del mese (quota di budget spesa), più i giorni rimanenti e la quota giornaliera disponibile. Il rosso compare solo a budget superato. (Dalla 1.2.0 il numero grande è lo speso e il residuo non compare più in cifre: F23.) |
| F12 | Report | Ripartizione per categoria del mese, con importo e percentuale. Toccando una categoria si vedono sottocategorie e spese. |
| F13 | Report | Andamento sul budget: spesa cumulata giorno per giorno, confrontata con il budget e con un ritmo di spesa uniforme. |
| F14 | Report | Confronto tra mesi: totale degli ultimi 12 mesi rispetto al budget, e variazione per categoria sul mese precedente. |
| F15 | Backup | Export di tutti i dati in un unico file, salvato dove sceglie l'utente. |
| F16 | Backup | Import da file: sostituisce tutti i dati dopo conferma esplicita. Un file non valido non modifica nulla. |
| F17 | Backup | Le Impostazioni mostrano la data dell'ultimo export e avvisano dopo 30 giorni senza backup. |
| F18 | Pagamenti | Elenco modificabile dei metodi di pagamento (predefiniti: Contanti, Carta, Bonifico; dalla 1.2.0 anche PayPal, e i metodi sono divisi in due gruppi: F25). L'inserimento propone Contanti. |
| F19 | Spese | Duplicare una spesa esistente: la copia prende la data di oggi e si può modificare prima di salvare. |

## Schermate

Tre schermate nella barra di navigazione in basso (Home, Report, Impostazioni); le altre si aprono da queste. I mockup approvati sono in `docs/design/screens/`.

| Schermata | Contenuto |
| --- | --- |
| Home | Barra con il nome dell'app e il calendario (F24), mese selezionato, speso e avanzamento sul budget, giorni rimanenti e quota giornaliera, elenco delle spese per giorno, pulsante + |
| Nuova spesa | Tastierino dell'app per l'importo (non la tastiera di sistema, con tasto virgola), chip di data e metodo, categorie in una riga scorrevole ordinata per uso con "Nuova" in fondo, chip delle sottocategorie, nota, pulsante Salva. Serve anche per modifica e duplicazione. |
| Modifica spesa | La stessa schermata, con le azioni Duplica ed Elimina nella barra superiore |
| Nuova categoria | Nome, dieci colori, icone, sottocategorie facoltative |
| Report | Tre schede: Categorie, Andamento, Mesi, con il filtro per metodo di pagamento (F26) |
| Spese di categoria | Sottocategorie con i loro totali e spese della categoria nel mese |
| Impostazioni | Budget mensile, Categorie, Metodi di pagamento, Backup, Informazioni |
| Budget mensile | Importo con tastierino; avviso che la modifica vale dal mese corrente |
| Categorie | Elenco ordinabile con trascinamento, sottocategorie espandibili, sezione Archiviate |
| Metodi di pagamento | Due sezioni ordinabili, Contanti e Pagamento elettronico (F25); rinomina, cambio di gruppo e archiviazione |
| Backup | Data dell'ultimo export, Esporta dati, Importa da file con avviso di sostituzione |

Stati della Home da realizzare: normale, tema scuro, budget superato, primo avvio (nessun budget e nessuna spesa), dopo un'eliminazione (snackbar con Annulla).

## Modello dati

| Entità | Campi | Vincoli |
| --- | --- | --- |
| Spesa | Importo in centesimi, data (giorno senza ora), categoria, sottocategoria, metodo di pagamento, nota, momento di creazione | Importo maggiore di zero. La sottocategoria appartiene alla categoria scelta. |
| Categoria | Nome, colore, icona, posizione, archiviata | Nome unico tra le categorie attive. |
| Sottocategoria | Nome, categoria di appartenenza, posizione, archiviata | Appartiene a una sola categoria. Nome unico tra le attive della categoria. |
| Metodo di pagamento | Nome, tipo (contanti, elettronico, elettronico generico), posizione, archiviato | Nome unico tra gli attivi. Un solo elettronico generico, sempre attivo. |
| Budget mensile | Mese di inizio validità, importo in centesimi | Un solo valore per mese. Vale da quel mese fino al valore successivo. Sempre maggiore di zero. |

## Regole di calcolo

Ogni regola diventa almeno un test.

1. **Importi.** Interi in centesimi di euro, mai numeri in virgola mobile. A schermo il formato è italiano con il simbolo dopo il numero: `1.234,56 €`.
2. **Mese di una spesa.** È il mese solare della sua data. La data è un giorno di calendario senza ora né fuso: un viaggio o il cambio dell'ora non spostano una spesa.
3. **Speso e residuo.** Speso = somma delle spese del mese. Residuo = budget del mese meno speso; può essere negativo.
4. **Budget del mese.** È l'ultimo valore impostato con inizio validità uguale o precedente a quel mese. Senza alcun budget, Home e report mostrano solo lo speso.
5. **Ritmo uniforme (F13).** Budget moltiplicato per giorno corrente, diviso per i giorni del mese, arrotondato al centesimo più vicino.
6. **Percentuali (F12).** Quota sul totale del mese, arrotondata all'intero con arrotondamento semplice: la somma può non fare 100. Una quota non nulla che arrotonda a zero si mostra come "<1%".
7. **Variazione per categoria (F14).** Differenza in euro sul mese precedente. Nessuna percentuale.
8. **Mese in corso nel confronto.** È segnato come parziale, anche nella variazione per categoria.
9. **Categorie archiviate.** Le loro spese contano in tutti i totali e in tutti i report.
10. **Date future.** Non si possono salvare. I calcoli devono comunque tollerare date successive a oggi (import, cambio di fuso).
11. **Quota giornaliera (F11).** Residuo diviso per i giorni rimanenti del mese, oggi incluso, arrotondato per difetto al centesimo. Esempio: giorno 15 di 30, residuo 412,60 € → 16 giorni → 25,78 €. Non si mostra nei mesi passati, a budget superato e senza budget.
12. **Budget superato.** Vale solo se lo speso è maggiore del budget (non se è uguale).

## Chiarimenti

- **Nomi unici.** Confronto senza distinguere maiuscole e spazi iniziali o finali. Per riattivare una voce archiviata con un nome ormai occupato, va prima rinominata.
- **Spesa con categoria archiviata.** In Modifica la categoria resta visibile e selezionata; Duplica chiede una categoria attiva.
- **Metodi di pagamento.** Stessa regola delle categorie: si elimina se mai usato, altrimenti si archivia.
- **Metodo predefinito (F18).** Nuova spesa parte sempre con Contanti, qualunque fosse l'ultimo metodo usato (deciso dall'utente dopo M6, al posto dell'"ultimo usato"). "Contanti" è il primo metodo attivo, per posizione, del gruppo Contanti (dalla 1.2.0 conta il gruppo scelto, non più il nome); se non c'è, nessun metodo è proposto. Si cambia, o si toglie, toccando il metodo. Duplica, con il metodo della spesa archiviato, propone Contanti.
- **Più usate (F9).** Conteggio delle spese degli ultimi 90 giorni; a parità, l'uso più recente, poi la posizione.
  "Uso più recente" è la spesa **inserita** più di recente (momento di creazione), qualunque sia la sua data
  (deciso dopo M2).
- **Avviso dei 30 giorni (F17).** Compare solo se esistono spese e la prima ha più di 30 giorni.
  "La prima" è la spesa **inserita** per prima (momento di creazione), non quella con la data più vecchia. L'avviso
  compare quando l'ultimo export manca o ha più di 30 giorni, cioè dal 31° giorno; i giorni sono date di calendario
  (deciso dopo M3).
- **Budget e mesi successivi.** Salvare il budget cancella anche i valori con un mese di inizio successivo al mese
  corrente, che possono esistere solo per un orologio spostato o un import (deciso dopo M3).
- **Import rigoroso.** Un file è rifiutato anche con importi o budget oltre 999.999,99 € (il tetto del tastierino), con
  nomi vuoti o con spazi iniziali o finali, con note su più righe. Un file senza spese è valido (deciso dopo M3).
- **Mese nei report.** Selettore proprio, indipendente dalla Home. La scheda Mesi mostra sempre gli ultimi 12 mesi.
- **Annullamento dell'eliminazione.** La spesa viene eliminata subito e reinserita identica (stesso identificativo e momento di creazione) se l'utente annulla.
  Si può annullare solo l'ultima eliminazione: eliminare un'altra spesa rende definitiva la precedente (deciso dopo M2).
- **Tocco lungo su una spesa (F3, F19).** Nell'elenco della Home il tocco lungo su una spesa apre un menu con Elimina e
  Duplica, senza passare da Modifica. Elimina funziona come da Modifica (subito, con Annulla per circa 10 secondi);
  Duplica apre Nuova spesa precompilata con la data di oggi. Il tocco normale apre sempre Modifica. Le due voci sono
  disponibili anche come azioni di accessibilità della riga. Da realizzare in M5 (deciso dall'utente dopo M3).
- **Gestione di categorie e metodi (F7, F8, F18).** Toccando una categoria si apre "Modifica categoria" (nome, colore,
  icona, Archivia o Ripristina, Elimina); toccando una sottocategoria o un metodo, una finestra con nome, Archivia ed
  Elimina. Elimina c'è solo per voci senza spese; una spesa in attesa di Annulla conta come spesa. Eliminare una
  categoria elimina le sue sottocategorie. Le voci archiviate stanno in una sezione "Archiviate" (o "Archiviati") con
  Ripristina; ripristinate vanno in fondo alle attive. Archiviare una categoria non tocca le sue sottocategorie. Nuovi
  metodi si creano dalla pagina Metodi di pagamento (deciso dopo M4).
- **Icone dei metodi di pagamento.** Ogni metodo ha un'icona che ne richiama il tipo, scelta dal nome: banconota per i
  contanti, carta per le carte, simbolo dell'euro per i bonifici, telefono per le app di pagamento, portafoglio per gli
  altri. Il database non cambia (deciso dall'utente nel collaudo M5).
- **Impostazioni.** "Categorie" conta solo categorie e sottocategorie attive; "Informazioni" mostra la versione e "dati
  solo su questo telefono", senza pagina propria (deciso dopo M4).
- **Icona dell'app.** Personalizzata, al posto di quella standard di Android: icona adattiva con il livello monocromatico
  per le icone a tema, nei colori della palette. Scelta dall'utente il 2/12/2026 (M7, sessione A): **"Pila di monete"**,
  tre monete di taglio impilate su blu scuro; sorgenti in `docs/design/icona/`. Si realizza in M7, sessione B.
- **Spese con data dopo il mese in corso (M7).** Restano fuori da ogni totale finché quel mese non arriva, ma la Home
  le segnala con un testo (deciso dall'utente il 2/12/2026, al posto del limite annotato in M6). Parole e posizione
  esatte si fissano in M7, sessione B, e si confrontano con la Home del mockup.
- **Report Mesi, tocco e contrasto (M7).** Le barre non scelte hanno un colore più scuro di quello del mockup (deciso
  dall'utente il 2/12/2026). Dodici barre non possono avere 48 dp di larghezza ciascuna su un telefono (circa 27 dp): ogni
  barra resta un'area di tocco alta quanto il grafico, e in più il dito trascinato lungo il grafico sceglie la barra
  sotto di sé (scelta di M7, da confermare dall'utente nel collaudo).
- **Sforamento.** Non è mai segnalato dal solo colore: è sempre accompagnato da testo e icona.
- **Report Mesi (F14).** All'apertura è scelto l'ultimo mese concluso; toccando una barra se ne sceglie un altro, anche
  quello in corso (allora la variazione è segnata come parziale). Ogni barra si confronta con il budget del suo mese; nei
  mesi senza budget non c'è il segno del budget. La variazione elenca le categorie con spese nel mese scelto o in quello
  prima, per importo del mese scelto; differenza zero = "invariato"; il segno + o − è sempre scritto (deciso dopo M5).
- **Report Categorie e Spese di categoria (F12).** Solo categorie con spese nel mese, per importo decrescente (a parità,
  la posizione). In Spese di categoria le sottocategorie con spese (archiviate incluse), più "Senza sottocategoria" se
  serve; toccando una spesa si apre Modifica spesa (deciso dopo M5).
- **Report Andamento (F13).** Mese passato: curva su tutto il mese, senza la quota giornaliera. Senza budget: solo curva
  e speso. Budget superato: testo e icona dello sforamento al posto della quota. Nel mese in corso la curva si ferma a
  oggi e le spese con data successiva si sommano al punto di oggi, così la curva finisce sullo speso della Home
  (deciso dopo M5).

## Requisiti tecnici

| Voce | Scelta |
| --- | --- |
| Piattaforma | Android 14 o successivo (minSdk 34), solo telefono, orientamento verticale |
| Linguaggio e interfaccia | Kotlin, Jetpack Compose, Material 3 |
| Dati | Database SQLite locale tramite Room |
| Rete | Nessun permesso di rete dichiarato |
| Backup su file | Un file JSON con il numero di versione dello schema |
| Backup di sistema Android | Disattivato: i dati escono solo con il file di export |
| Lingua e valuta | Italiano, euro. Tutti i testi in risorse stringa |
| Tema | Chiaro e scuro secondo il sistema, con palette fissa (vedi `docs/design/`): schema Material 3 dal blu Google `#4285F4`, accento turchese vivo `#73EEDD` |
| Test | Test unitari su calcoli e database; test dell'interfaccia sui flussi principali |
| Distribuzione | APK firmato installato direttamente. Play Store accantonato, con tre predisposizioni: identificativo definitivo, testi separati dal codice, chiave di firma custodita |

## Fuori perimetro v1

| Funzione | Perché è fuori | Candidata v2 |
| --- | --- | --- |
| Spese ricorrenti | Non scelta. Affitto e abbonamenti si duplicano dal mese precedente (F19). | Sì, la prima |
| Export CSV per foglio di calcolo | Il file di backup copre il ripristino, non l'analisi esterna. | Sì |
| Ricerca e filtri nell'elenco | Non richiesti. Il report per categoria copre il caso principale. | Sì |
| Giorno di inizio mese configurabile | Scelto il mese solare fisso. | Possibile |
| Widget in home | Non scelto. | Possibile |
| Entrate e conti multipli | Scelto "solo uscite". | Solo se cambia l'obiettivo dell'app |
| Budget per categoria, riporto dell'avanzo | Scelto il budget unico che si azzera. | No |
| Lettura notifiche bancarie, import estratto conto | Fragili e dipendenti dalla banca. | No |
| Sincronizzazione, più dispositivi, condivisione | Richiedono account e server. | No |
| Blocco app, foto scontrino, negozio, multi-valuta | Non scelti. | No |
| Rimborsi e resi | Con "solo uscite" non sono rappresentabili: si modifica o si elimina la spesa originale. | No |
| Notifiche e allarmi | Non previsti. | No |

## Suggerimenti per una futura v2

Funzioni fuori perimetro della v1 che l'assistente suggerisce come candidate, nell'ordine in cui sembrano più utili. Nessuna
è richiesta dall'utente: se un giorno le vuole, serve una specifica nuova prima di costruirle.

1. **Spese ricorrenti** (affitto, abbonamenti): oggi si duplicano a mano dal mese precedente (F19). La prima candidata.
2. **Export CSV** per foglio di calcolo: il backup copre il ripristino, non l'analisi fuori dall'app.
3. **Ricerca e filtri nell'elenco** (per testo, nota, importo, periodo).
4. **Giorno di inizio mese configurabile** (per chi riceve lo stipendio a metà mese; oggi il mese è solare).
5. **Widget in home** (residuo del mese e scorciatoia per Nuova spesa).

Restano fuori in modo più netto: entrate e conti multipli, budget per categoria, notifiche bancarie, sincronizzazione,
blocco app, foto scontrino, multi-valuta (vedi la tabella sopra).

## Aggiunte dopo la 1.0 (tappa M8, versione 1.1.0)

Chieste dall'utente il 3/12/2026, a v1 chiusa e collaudata; decise lo stesso giorno.

- **F20 · Note visibili.** La nota di una spesa si vede sulla riga dell'elenco del mese (Home) e nelle righe di Spese di
  categoria, **su una terza riga** sotto sottocategoria e metodo, che restano dove sono: una riga sola in corsivo,
  con i puntini se è lunga, solo se la spesa ha una nota. Gli altri report (Categorie, Andamento, Mesi) mostrano solo
  totali e non hanno righe di spesa. Il tocco e il tocco lungo sulla riga non cambiano. Prima la nota compariva sulla riga
  della Home solo se la spesa non aveva né sottocategoria né metodo.
- **F21 · Elimina spese per periodo.** Impostazioni → "Elimina spese" (dopo Backup) apre una pagina con: l'avviso che
  si cancella per sempre e che conviene un export prima (con il collegamento "Vai a Backup"), gli **anni che hanno
  spese**, dal più recente, ognuno con il numero di spese e due bersagli separati: la parte a sinistra **apre e chiude i
  mesi** di quell'anno (ognuno col suo numero e il suo cestino), il cestino a destra elimina tutto l'anno; poi "Tutto
  l'archivio". Con molti anni la lista resta corta: all'inizio è aperto solo l'anno più recente (deciso dall'utente il
  3/12/2026 tra tre proposte: anni che si aprono, menu a discesa, due pagine). Si tocca un periodo e
  compare la conferma con il numero di spese ("Eliminare N spese?", periodo, "non si possono recuperare"). Per "Tutto
  l'archivio" la conferma vuole anche la parola **ELIMINA** scritta (senza badare alle maiuscole). La cancellazione è
  un'unica istruzione del database: o va tutta o non cambia nulla. Cancella **solo le spese**: categorie,
  sottocategorie, metodi di pagamento e budget restano. L'Annulla della spesa appena eliminata viene dimenticato. A
  fine operazione la pagina dice "Eliminate N spese." e l'elenco si aggiorna; senza più spese dice "Non c'è nessuna
  spesa da eliminare". Nessun cambio di schema del database né del formato di backup. Il mockup non esiste: la pagina
  segue lo stile di Backup e Categorie. Le spese cancellate non ritornano da sole: si ritrovano solo importando un
  backup. Eccezione alla regola 9 ("archiviare non cambia i totali"): qui i totali cambiano per scelta esplicita.

- **F22 · Scegliere il mese con una finestra.** Nella Home e nel Report (Categorie e Andamento) il titolo del mese si
  può toccare (nessun segno in più accanto al titolo, come nel mockup: deciso dall'utente): si apre "Scegli il mese" con l'anno tra due frecce e i
  12 mesi in una griglia 3×4. Il mese mostrato è evidenziato, quello corrente in grassetto, i mesi dopo il corrente
  sono spenti. Gli anni vanno da quello della spesa più vecchia (per data) all'anno corrente; senza spese solo l'anno
  corrente. Un tocco su un mese chiude la finestra e porta lì; "Mese corrente" riporta al mese di oggi; "Annulla" non
  cambia nulla. Frecce e swipe restano come prima. Categorie e Andamento condividono il mese, come già fanno con le
  frecce; Mesi ha le sue barre e non cambia (deciso dall'utente il 3/12/2026, tra griglia, rulli ed elenco).

- **Pulsante + e apertura di Nuova spesa (scelti dall'utente il 3/12/2026 su anteprime).** Il + non è più turchese
  vivo ma azzurro polvere: blu profondo `#2b4678` con il + azzurro chiaro nel tema chiaro, colori invertiti
  (`#d8e2ff` con il + blu notte) nel tema scuro. Toccandolo, è il pulsante stesso che si ingrandisce in diagonale fino a tutto schermo
  (0,4 secondi): Nuova spesa sta dentro il pulsante e cresce con lui, ma si vede solo il blu fino a metà percorso, poi la
  pagina compare in dissolvenza (deciso su anteprime a rallentatore). Chiudendo fa lo stesso percorso al contrario. Le
  altre pagine non cambiano animazione.

## Aggiunte della tappa M9 (versione 1.2.0)

Chieste dall'utente il 16/12/2026 e decise lo stesso giorno, su bozze viste in chat. Corrispondenza con le idee
dell'utente: totale in evidenza = F23; barra in alto con il calendario = F24; pagamenti elettronici = F25; report per
metodo di pagamento = F26. **La condivisione delle spese è in standby** e non fa parte della 1.2.0.

- **F23 · Speso in evidenza.** Nel riquadro della Home il numero grande è lo **speso del mese**. Sotto: la barra, "di
  1.400,00 € di budget", i giorni rimanenti con la quota al giorno. Il residuo non compare più in cifre (resta nei
  calcoli: quota giornaliera e sforamento). A budget superato: speso in rosso, barra piena rossa, avviso "Budget superato
  di X €" con icona, giorni rimanenti senza quota. Senza budget il riquadro resta com'era.
- **F24 · Barra in alto nella Home.** Due righe: la prima con "Spicci" a sinistra e l'icona calendario a destra; la
  seconda con il mese e le frecce. Il calendario apre la finestra "Scegli il mese" (F22). Toccare il titolo del mese e
  scorrere col dito restano come prima. L'icona c'è **solo nella Home**. L'icona Condividi non si mostra finché la
  condivisione non viene sviluppata.
- **F25 · Contanti e Pagamento elettronico.** Ogni metodo appartiene a uno dei due gruppi.
  - Predefiniti: Contanti nel primo gruppo; Carta, Bonifico e PayPal nel secondo. L'utente può aggiungere metodi in
    entrambi e cambiare gruppo a un metodo; il cambio vale anche per le spese già registrate con quel metodo.
  - **"Pagamento elettronico" generico** è una voce selezionabile come le altre, per quando non si vuole dire quale. È
    fissa: non si rinomina, archivia, elimina, sposta né cambia gruppo.
  - Nuova spesa: un solo menu. Prima i metodi del gruppo Contanti, poi "Pagamento elettronico" e, rientrati, i metodi
    elettronici, in fondo "Nessuno". Nessun tocco in più rispetto a prima.
  - Pagina Metodi di pagamento: due sezioni, ognuna ordinabile; le voci archiviate stanno insieme in fondo.
  - **Passaggio dalla 1.1.1**: i metodi esistenti si dividono in base al nome (contanti se il nome lo dice, altrimenti
    elettronici), anche quelli archiviati; si aggiungono il generico e, se non c'è già neanche tra gli archiviati, PayPal.
    Un metodo attivo che si chiama già "Pagamento elettronico" diventa il generico. Le spese non cambiano.
    La stessa regola vale per i backup creati prima della 1.2.0.
- **F26 · Report per metodo di pagamento.** Filtro Tutti, Contanti, Elettronici; se il gruppo scelto ha più voci, una
  seconda riga restringe a una sola (il generico si chiama "Non specificato"). Sta **sotto la riga del mese** in
  Categorie e Andamento, in cima alla scheda Mesi. Vale per le tre schede e per Spese di categoria. Riaprendo l'app si
  riparte da Tutti.
  - Con un filtro attivo **il budget non si mostra** in Andamento e Mesi: riguarda tutte le spese.
  - Le spese senza metodo compaiono solo in Tutti, quindi Contanti più Elettronici può essere meno del totale; una riga
    sotto il filtro lo dice. La Home non si filtra mai.
- **Backup**: il file passa a `schemaVersion` 2 (ogni metodo porta il suo tipo). I file precedenti si importano ancora; un
  file della 1.2.0 non si apre con la 1.1.1 ("file creato da una versione più recente dell'app").

## Criteri di accettazione

La v1 è finita quando tutte e tredici le verifiche sono superate.

1. Una spesa tipica (importo e categoria) si salva entro 5 secondi dall'apertura dell'app.
2. Dopo l'importo bastano due tocchi: categoria e conferma.
3. Al primo avvio, senza categorie, si crea una categoria e si salva la prima spesa senza uscire dalla schermata di inserimento.
4. Residuo e totali della Home coincidono al centesimo con un calcolo manuale su 50 spese di prova.
5. Una spesa del giorno 31 e una del giorno 1 finiscono nei mesi giusti, anche cambiando il fuso orario del telefono.
6. Cambiare il budget a metà mese non altera i report dei mesi passati.
7. Archiviare una categoria non cambia nessun totale storico.
8. I tre report mostrano gli stessi totali della Home per lo stesso mese.
9. Export, disinstallazione, reinstallazione e import: tutti i dati tornano identici.
10. Un file di backup danneggiato viene rifiutato senza toccare i dati esistenti.
11. Con 5.000 spese l'elenco scorre fluido e i report si aprono in meno di un secondo.
12. L'APK non dichiara il permesso di rete.
13. Tutti i test automatici passano e la revisione indipendente non lascia difetti aperti su calcoli e dati.

## Rischi accettati dall'utente

- **Totali incompleti.** Se si dimenticano le spese fisse del mese, l'andamento sul budget risulta più ottimista del reale.
- **Mese solare e stipendio.** Se lo stipendio arriva a fine mese, il budget non segue il ciclo reale di spesa.
- **Backup manuale.** Dipende dalla costanza dell'utente. L'avviso dopo 30 giorni riduce il rischio, non lo elimina.
