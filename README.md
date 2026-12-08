# Fuori Campo — Diario cinematografico

Una web app personale in italiano per catalogare i film, prendere appunti durante la visione, sviluppare un'analisi e preparare una traccia di dibattito.

## Pubblicazione con GitHub Pages

1. Apri **Settings** del repository.
2. Vai in **Pages**.
3. In **Build and deployment**, imposta **Source** su **GitHub Actions**.
4. Apri la scheda **Actions** e verifica che il workflow “Publish Fuori Campo to GitHub Pages” termini correttamente.
5. Torna in **Settings → Pages**: lì comparirà l'indirizzo pubblico del sito.

Il sito usa solo file statici: non richiede build, database o chiavi API. Dopo ogni aggiornamento del repository, GitHub Pages pubblicherà la nuova versione.

## Funzioni

- **Panoramica**: riepilogo dei film visti, in visione e da vedere, valutazione media e ultime schede.
- **Cineteca**: archivio con ricerca, filtri, locandina, dati del film, stato e voto.
- **Taccuino di visione**: appunti veloci con riferimento temporale e categoria (scena, osservazione, domanda, battuta, emozione o dettaglio tecnico).
- **Analisi**: 16 lenti di lettura su narrazione, personaggi, punto di vista, regia, fotografia, montaggio, suono, interpretazioni, temi, simboli, contesto, finale e giudizio personale.
- **Officina del dibattito**: domande guida e traccia di discussione costruite a partire dagli appunti e dai campi dell'analisi.
- **Backup**: esportazione e importazione dell'archivio in formato JSON.
- **Installazione**: supporto PWA e cache della struttura dell'app per l'apertura offline.

## Dati e privacy

I dati vengono salvati nel localStorage del browser sul dispositivo in uso. Non vengono inviati a un server. Questo significa che non si sincronizzano automaticamente tra dispositivi e che la cancellazione dei dati del browser può eliminarli: usa la funzione Esporta archivio per conservare una copia periodica.

Le tracce di dibattito sono spunti guidati generati localmente dai contenuti inseriti dall'utente. Non sono un servizio di intelligenza artificiale e non sostituiscono una ricerca critica sul film.

## Uso da smartphone

Apri il sito pubblicato con Chrome o un browser compatibile e scegli Aggiungi alla schermata Home / Installa app dal menu del browser.
