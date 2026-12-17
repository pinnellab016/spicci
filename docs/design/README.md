# Spicci — Design

Quanto resta questo mese, a colpo d'occhio.

Spicci è un'app Android personale per registrare le uscite e tenere d'occhio un budget mensile unico. Questo sistema fissa colori, testi, spazi e forme usati da mockup e codice. La fonte dei requisiti è la specifica v1 dell'app.

## Principi

1. **Il numero prima di tutto.** In ogni schermata l'importo più importante è l'elemento più grande e più scuro. Il colore non deve mai competere con lui.
2. **Superfici neutre, colore con un compito.** Gli sfondi sono quasi bianchi (o quasi neri). Il blu indica avanzamento e selezione, il turchese l'azione di aggiungere, il rosso solo un problema.
3. **Inserire è più veloce che leggere.** I bersagli di tocco sono alti almeno 48px e l'azione principale è sempre raggiungibile col pollice.

## Colore

Lo schema è Material 3, generato dal blu Google (`#4285F4`) con la variante tonale standard, in tema chiaro e scuro. I nomi dei token coincidono con i ruoli di `ColorScheme` in Jetpack Compose (`primary` → `primary`, `surface-container-high` → `surfaceContainerHigh`).

| Dove | Token |
| --- | --- |
| Sfondo delle schermate | `surface` |
| Testo principale e importi | `on-surface` |
| Testo secondario, etichette | `on-surface-variant` |
| Scheda del budget nella Home | `surface-container-high` |
| Barra di avanzamento | `primary` su `secondary-container` |
| Barra di navigazione | `surface-container`, voce attiva su `secondary-container` |
| Pulsante + | `accent` con icona `on-accent` |
| Avviso di budget superato, errori | `error-container` con testo `on-error-container` |
| Divisori | `outline-variant` |

Regole:

- `accent` è il turchese vivo scelto per l'app. Si usa per il pulsante + e per la serie evidenziata nei grafici. Non si usa per testo su sfondo chiaro: il contrasto è insufficiente.
- `error` e `error-container` indicano solo stati (sforamento, validazione). Non si usano come decorazione né come colore di categoria.
- Lo sforamento del budget non è segnalato dal solo colore: è sempre accompagnato da testo e icona.

### Colori delle categorie

Ogni categoria creata dall'utente prende uno dei dieci colori `category-*` (lampone, mattone, ambra, oliva, verde, petrolio, azzurro, blu, indaco, prugna). Il colore riempie il cerchio dell'icona e identifica la categoria nei grafici; l'icona sopra usa `on-category`. Tutti e dieci hanno la stessa luminosità, quindi nei grafici ogni serie porta anche un'etichetta di testo.

## Tipografia

Un solo carattere: Roboto, quello di sistema su Android. Gli importi usano il peso 500 e le cifre non cambiano larghezza tra una riga e l'altra.

- `amount-display` per lo speso nella Home e l'importo in Nuova spesa.
- `title-large` per il titolo della barra superiore.
- `title-medium` e `body-medium` per titolo e sottotitolo di una riga.
- `label-medium` per intestazioni di gruppo, avvisi e barra di navigazione.

Gli importi si scrivono nel formato italiano con il simbolo dopo il numero: `1.234,56 €`. Le date abbreviate sono minuscole: `dom 15 nov`.

## Spazi e forme

La griglia è a passi di 4px. Il margine laterale delle schermate è `space-4`; tra gruppi di contenuto c'è `space-4`, tra sezioni `space-6`.

Le forme sono morbide: `radius-lg` per la scheda del budget, `radius-md` per pulsante + e gruppi di righe, `radius-full` per icone di categoria e chip, `radius-sm` per avvisi e barre.

## Icone

Icone a contorno, tratto 2px, estremità arrotondate, su griglia 24px. Nell'app si usano le Material Symbols in stile Outlined. Un'icona senza testo ha sempre un'etichetta per i lettori di schermo.

## Testi

L'interfaccia è in italiano e dà del tu. Frasi brevi, niente punti esclamativi. I pulsanti sono verbi ("Salva", "Esporta"); i messaggi di errore dicono cosa fare, non solo cosa è andato storto.

## Come usare questa cartella

- `tokens.json`: tutti i valori. Ogni colore ha il valore per il tema chiaro e per quello scuro. I nomi coincidono con i ruoli di `ColorScheme` di Compose; `accent`, `on-accent`, `category-*` e `on-category` sono colori estesi dell'app.
- `screens/`: i 20 mockup approvati, uno per file HTML (quelli toccati dalla 1.2.0 aggiornati il 16/12/2026). Si aprono nel browser (`screens/index.html`). Lo schermo è 390×844 px e 1 px corrisponde a 1 dp. Colori, misure, raggi e testi si leggono negli stili in linea.
- I mockup mostrano dati di esempio. Categorie e spese sono inventate: l'app parte senza categorie.
- Nei mockup le icone sono disegni semplificati. Nell'app si usano icone Material in stile Outlined, copiate come vector drawable.
- Il tema scuro è disegnato solo per la Home (`home-scuro.html`): le altre schermate lo ricavano dagli stessi token.
