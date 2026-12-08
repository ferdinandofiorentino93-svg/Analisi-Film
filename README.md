# Fuori Campo — Diario cinematografico

Una web app personale in italiano per catalogare i film, prendere appunti durante la visione, sviluppare un'analisi e preparare incontri di discussione.

## Funzioni

- **Panoramica:** riepilogo dei film visti, in visione e da vedere, valutazione media e ultime schede.
- **Cineteca:** archivio con ricerca, filtri, locandina, dati del film, stato e voto.
- **Taccuino di visione:** appunti veloci con riferimento temporale e categoria. Gli appunti possono essere modificati o eliminati.
- **Laboratorio di analisi:** 16 lenti di lettura dedicate a narrazione, personaggi, punto di vista, regia, fotografia, montaggio, suono, recitazione, temi, simboli, contesto, finale e giudizio personale. I campi si salvano automaticamente mentre scrivi.
- **Officina del dibattito:** domande, ipotesi e controtesi e una scaletta per dibattito pubblico, discussione informale, circolo cinematografico o incontro didattico.
- **Approfondimento con IA:** prepara un prompt personalizzato usando scheda, appunti e analisi. Il testo viene copiato per poterlo incollare in un assistente IA esterno: l'app non invia automaticamente dati a servizi di terze parti.
- **Backup:** esportazione e importazione dell'archivio in formato JSON.
- **Installazione e uso offline:** supporto PWA con manifest, icona e service worker.

## Pubblicazione con GitHub Pages

1. Apri **Settings** del repository.
2. Vai in **Pages**.
3. In **Build and deployment**, seleziona **Deploy from a branch**.
4. Scegli il branch **main** e la cartella **/(root)**, poi salva.
5. GitHub mostrerà il link al sito nella schermata Pages quando la pubblicazione sarà completata.

Il sito usa file statici: non richiede build, database o chiavi API.

## Installazione su smartphone

Dopo la pubblicazione, apri il sito con Chrome o un browser compatibile e scegli **Aggiungi alla schermata Home** o **Installa app** dal menu.

## Dati e privacy

Film, note e analisi sono conservati nel **localStorage del browser e del dispositivo**. Non vengono inviati a un server dall'app. Perciò i dati non si sincronizzano automaticamente tra dispositivi o browser e la cancellazione dei dati del browser può eliminarli. Usa periodicamente **Esporta archivio** e conserva il file JSON in un luogo sicuro.

Le copertine vengono caricate dagli URL inseriti dall'utente. L'approfondimento con IA prepara un testo da copiare manualmente: non è un collegamento API né un servizio di analisi automatica eseguito dentro Fuori Campo.


## App Android — Fuori Campo AI

È disponibile anche il progetto Android nativo in `android-app/`: assistente cinematografico con modello linguistico LiteRT-LM eseguito sul dispositivo, ricerca online facoltativa e memoria chat locale.

- [Apri il progetto Android](android-app/)
- [Istruzioni di build e installazione](android-app/README.md)
- [Stato della build APK](https://github.com/ferdinandofiorentino93-svg/Analisi-Film/actions/workflows/build-android-apk.yml)

La prima versione usa Qwen3 0.6B, scaricato sul telefono al primo avvio. Il modello non è incluso nell'APK.
