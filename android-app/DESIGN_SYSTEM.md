# Alfred v0.12.0 — Design system Android

Questo documento traduce le reference visive approvate in regole implementabili. Le schermate devono rimanere coerenti con il sistema condiviso; i moduli possono cambiare contenuto e densità, non identità.

## Identità visiva

| Token | Valore | Uso |
|---|---|---|
| Carbone | #0B0B0E | Sfondo principale |
| Bordeaux | #6B1E24 | Azione primaria e stato attivo |
| Avorio | #E8D9C3 | Titoli e testo ad alto contrasto |
| Oro | #C9A86A | Icone, bordi, indicatori ed evidenze |
| Ardesia | #3A3A3F | Superfici e fondi secondari |

## Tipografia

- Titoli ed evidenze: Playfair Display, stile serif.
- Testi, menu e controlli: IBM Plex Sans.
- La build Android corrente usa le famiglie serif e sans-serif di sistema come fallback. I file font dedicati non sono ancora inclusi nell'app.

## Layout e accessibilità

- Griglia di spaziatura: 8, 12, 16 e 24 dp.
- Area interattiva minima: 44 × 44 dp.
- Transizioni leggere: 150–250 ms.
- Testi e contenuti devono restare leggibili sul Galaxy A35 (1080 × 2340, display 6,6").
- Le schede hanno bordi sottili oro/ardesia, raggi contenuti e superfici carbone.
- Il bordeaux è riservato ad azioni primarie e stato selezionato.

## Navigazione principale

Ordine fisso delle sei destinazioni:
1. Home
2. Archivio
3. Taccuino
4. Dialogo
5. Corso
6. Streaming

La barra inferiore è condivisa e lo stato selezionato è evidenziato in bordeaux. Le schermate di dettaglio possono usare una navigazione interna, mantenendo un ritorno chiaro alla sezione di provenienza.

## Componenti condivisi presenti nel codice

- `AlfredBottomNavigation`: barra inferiore.
- `AlfredPrimaryButton` e `AlfredSecondaryButton`: azioni.
- `AlfredSearchField`: campo di ricerca.
- `AlfredContentCard`: contenitore di contenuti.
- `NoirPageHeader`: intestazione editoriale delle schermate.
- `CinemaBackdrop`: sfondo atmosferico.

## Regole per i moduli

- **Home:** marchio Alfred, Film del giorno, ripresa dell'ultima attività e accessi rapidi.
- **Archivio:** ricerca, filtri, schede di film e serie, valutazioni e dati personali.
- **Taccuino:** appunti collegati al film e al timecode; salvataggio deliberato.
- **Dialogo:** hub conversazionale, analisi di film, approfondimenti, consigli e conversazione libera.
- **Corso:** percorsi, lezioni ibride, materiali, quiz e progressi persistenti.
- **Streaming:** ricerca, disponibilità in Italia, filtri, watchlist e collegamenti agli altri moduli.

## Stato dell'implementazione

La versione 0.12.0 avvia l'allineamento della shell e della Home alle reference. Le regole relative alle sezioni interne e alle nuove esperienze di hub (Dialogo e Streaming) restano specifiche di sviluppo successive; non vanno considerate completate solo perché elencate in questo documento.
