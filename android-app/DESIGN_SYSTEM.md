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

## Stato dell'implementazione v0.12.0

- **Home e shell:** marchio Alfred, Film del giorno, accessi rapidi e barra inferiore con sei destinazioni.
- **Archivio:** schede con locandine quando disponibili, ricerca, valutazioni e filtri derivati dai dati già salvati.
- **Taccuino:** viste aggregate Analisi, Idee, Citazioni e Lezioni; ogni nota continua a essere collegata a un film.
- **Dialogo:** hub con archivio locale di sessioni indipendenti, apertura, nuova conversazione, rinomina ed eliminazione. Le sessioni mantengono messaggi, titolo e film associato; le due cronologie precedenti (chat libera e analisi film) vengono migrate al primo avvio. Il contesto del modello viene ricostruito all'apertura usando gli ultimi scambi, mentre l'intera cronologia resta consultabile.
- **Streaming:** Home Hub, Watchlist e ricerche recenti locali; disponibilità italiane suddivise in gratuito, gratuito con pubblicità, abbonamento, noleggio e acquisto quando l'API fornisce i dati.
- **Corso:** hub organizzato in 7 percorsi e 12 lezioni fondamentali, con avanzamento per percorso, richiamo alla prossima lezione e sblocco progressivo dell'Atlante del cinema. Ogni lezione usa tre passaggi ibridi — Studio, Applica, Verifica — mantenendo testi, esempi, esercizi, quiz e progressi persistenti.
- **Tipografia:** Playfair Display e IBM Plex Sans sono i font di riferimento, ma questa build usa ancora i fallback serif/sans-serif di sistema.

### Lavori successivi

1. Distinzione esplicita Film/Serie nel modello dell'Archivio.
2. Collegamento diretto delle note del Taccuino alle lezioni del Corso, oltre alle note associate ai film.
3. Integrazione e verifica dei font Playfair Display e IBM Plex Sans.
4. Dettaglio streaming per singolo titolo e verifica aggiornata delle disponibilità presso le piattaforme.

La build Android viene verificata con GitHub Actions tramite `assembleDebug`; il completamento della compilazione non sostituisce i test visuali sul dispositivo Galaxy A35.
