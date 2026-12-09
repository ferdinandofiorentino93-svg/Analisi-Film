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

- Titoli ed evidenze: Playfair Display variabile, stile serif.
- Testi, menu e controlli: IBM Plex Sans variabile.
- Entrambe le famiglie sono incluse nelle risorse Android, disponibili offline. Le licenze SIL Open Font License sono conservate in `app/src/main/assets/font-licenses`.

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
- **Archivio:** ricerca, filtri separati Film/Serie, schede con tipo esplicito, valutazioni e dati personali.
- **Taccuino:** appunti di analisi collegati a film/serie e timecode, più appunti di Corso collegati all'ID stabile della lezione.
- **Dialogo:** hub conversazionale, analisi di film, approfondimenti, consigli e conversazione libera.
- **Corso:** percorsi, lezioni ibride, materiali, quiz, progressi persistenti e salvataggio di appunti personali direttamente nella lezione.
- **Streaming:** ricerca separata Film/Serie, scheda TMDB (locandina, anno, sinossi, generi, valutazione, durata quando disponibile), provider italiani e filtri gratuito/pubblicità/abbonamento/noleggio/acquisto.

## Stato dell'implementazione v0.12.0

- **Home e shell:** marchio Alfred, Film del giorno, accessi rapidi e barra inferiore con sei destinazioni.
- **Archivio:** schede con locandine quando disponibili, ricerca e filtri Film/Serie distinti; il tipo del titolo è persistito e le vecchie schede vengono interpretate come film.
- **Taccuino:** viste aggregate Analisi, Idee, Citazioni e Lezioni. Le note del Corso mantengono l'ID della lezione e consentono di riaprirla direttamente; le note film restano collegate alla Cineteca.
- **Dialogo:** hub con archivio locale di sessioni indipendenti, apertura, nuova conversazione, rinomina ed eliminazione. Le sessioni mantengono messaggi, titolo e film associato; le due cronologie precedenti (chat libera e analisi film) vengono migrate al primo avvio. Il contesto del modello viene ricostruito all'apertura usando gli ultimi scambi, mentre l'intera cronologia resta consultabile.
- **Streaming:** Home Hub, Watchlist e ricerche recenti locali; selettore Film/Serie, scheda TMDB per singolo titolo e disponibilità italiane suddivise in gratuito, con pubblicità, abbonamento, noleggio e acquisto quando l'API fornisce i dati. JustWatch resta disponibile per la verifica finale di catalogo e variazioni.
- **Corso:** hub organizzato in 7 percorsi e 12 lezioni fondamentali, con avanzamento per percorso, richiamo alla prossima lezione e sblocco progressivo dell'Atlante del cinema. Ogni lezione usa tre passaggi ibridi — Studio, Applica, Verifica — e permette di salvare appunti personali nel Taccuino con collegamento diretto alla lezione.
- **Tipografia:** Playfair Display e IBM Plex Sans variabili sono inclusi nell'app e applicati al tema; le relative licenze OFL sono distribuite con le risorse.

### Lavori successivi

1. Rifinitura dei metadati per Serie TV (stagioni, episodi e creatori) nella Cineteca.
2. Verifica funzionale e visiva sul Galaxy A35, in particolare resa dei font e usabilità del Taccuino/Streaming.
3. Approfondimento della scheda streaming con informazioni aggiuntive e collegamento più diretto tra titoli e Archivio.

La build Android viene verificata con GitHub Actions tramite `assembleDebug`; il completamento della compilazione non sostituisce i test visuali sul dispositivo Galaxy A35.
