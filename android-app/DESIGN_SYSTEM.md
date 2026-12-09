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
- **Archivio:** ricerca, filtri separati Film/Serie, schede con tipo esplicito e metadati specifici delle serie (creatori, stagioni, episodi e stato, quando disponibili), valutazioni e dati personali. Ogni scheda può aprire direttamente la ricerca Streaming del relativo titolo.
- **Taccuino:** appunti di analisi collegati a film/serie e timecode, più appunti di Corso collegati all'ID stabile della lezione.
- **Dialogo:** hub conversazionale, analisi di film, approfondimenti, consigli e conversazione libera.
- **Corso:** percorsi, lezioni ibride, materiali, quiz, progressi persistenti e salvataggio di appunti personali direttamente nella lezione.
- **Streaming:** ricerca separata Film/Serie, scheda TMDB (locandina, anno, sinossi, generi, valutazione, regia/creatori, paese e durata quando disponibili), metadati delle serie e provider italiani con filtri gratuito/pubblicità/abbonamento/noleggio/acquisto. I titoli possono essere aggiunti o aggiornati direttamente nella Cineteca; il collegamento inverso apre la ricerca con il tipo corretto.

## Stato dell'implementazione v0.12.0

- **Home e shell:** marchio Alfred con Playfair Display, Film del giorno con recupero della locandina reale (TMDB quando configurato, ripiego sulle immagini di pagina Wikipedia), accessi rapidi con testo meno compresso e barra inferiore con sei destinazioni che rispetta l'area di navigazione Android. Il fallback grafico resta visibile quando una fonte non restituisce immagini o il dispositivo è offline.
- **Archivio:** schede con locandine quando disponibili, ricerca e filtri Film/Serie distinti; il tipo è persistito e le vecchie schede vengono interpretate come film. Le Serie mostrano creatori, stagioni, episodi e stato quando TMDB li fornisce; i metadati restano intatti quando si modificano voto, opinione o data. Cambiando identità del titolo vengono rimossi i riferimenti TMDB non più validi.
- **Taccuino:** viste aggregate Analisi, Idee, Citazioni e Lezioni. Le note del Corso mantengono l'ID della lezione e consentono di riaprirla direttamente; le note film restano collegate alla Cineteca.
- **Dialogo:** hub con archivio locale di sessioni indipendenti, apertura, nuova conversazione, rinomina ed eliminazione. Le sessioni mantengono messaggi, titolo e film associato; le due cronologie precedenti (chat libera e analisi film) vengono migrate al primo avvio. Il contesto del modello viene ricostruito all'apertura usando gli ultimi scambi, mentre l'intera cronologia resta consultabile.
- **Streaming:** Home Hub, Watchlist e ricerche recenti locali; selettore Film/Serie, scheda TMDB per singolo titolo, metadati delle Serie (creatori, stagioni, episodi e stato) e disponibilità italiane suddivise in gratuito, con pubblicità, abbonamento, noleggio e acquisto quando l'API fornisce i dati. Il dettaglio può essere aggiunto o aggiornato in Cineteca senza modificare valutazioni e note; dalla Cineteca si può avviare la ricerca Streaming del titolo corretto. JustWatch resta disponibile per la verifica finale di catalogo e variazioni.
- **Corso:** hub organizzato in 7 percorsi e 12 lezioni fondamentali, con avanzamento per percorso, richiamo alla prossima lezione e sblocco progressivo dell'Atlante del cinema. Ogni lezione usa tre passaggi ibridi — Studio, Applica, Verifica — e permette di salvare appunti personali nel Taccuino con collegamento diretto alla lezione.
- **Tipografia:** Playfair Display e IBM Plex Sans variabili sono inclusi nell'app e applicati al tema; le relative licenze OFL sono distribuite con le risorse.

### Lavori successivi

1. Verifica funzionale e visiva sul Galaxy A35, soprattutto impaginazione delle schede, resa dei font e usabilità dei collegamenti fra Archivio, Taccuino, Corso e Streaming.
2. Rifiniture basate sul test sul dispositivo e sui dati reali restituiti da TMDB per le Serie TV.

La build Android viene verificata con GitHub Actions tramite `assembleDebug`; il completamento della compilazione non sostituisce i test visuali sul dispositivo Galaxy A35.
