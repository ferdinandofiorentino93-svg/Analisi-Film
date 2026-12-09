# Alfred — Android

## Release 1.0.0 in preparazione
- Consolidamento delle funzioni della versione 0.12.0 senza introdurre nuove sezioni.
- Versione Android impostata a 1.0.0 (versionCode 13); applicationId invariato: `it.fuoricampo.alfred`.
- La pipeline produce sia APK debug sia APK release. La release viene firmata solo quando sono configurati i quattro secret `ALFRED_RELEASE_*`; in assenza di tali secret viene prodotta esclusivamente una APK release non firmata per verificare la compilazione.
- La firma definitiva e i test reali sul Galaxy A35 restano condizioni necessarie prima della distribuzione.

## Versione 0.9.0
- Dettatura vocale in chat e nella discussione dei film tramite il servizio Android SpeechRecognizer.
- Trascrizione in italiano inserita nel campo di testo, modificabile prima dell'invio; riconoscimento on-device quando disponibile, con ripiego sul servizio vocale di sistema.
- Richiesta del permesso microfono solo quando l'utente avvia la dettatura; l'app non conserva registrazioni audio.
- Introduzione guidata al primo avvio, con avanzamento e possibilità di saltare; può essere riaperta dalle Impostazioni.
- Rinnovo del tema grafico in stile cinema classico/noir: antracite, avorio, oro smorzato, accento bordeaux e tipografia serif per i titoli.

## Versione 0.8.0
- Dialogo cinematografico meno compiacente: Alfred valuta le tesi dell'utente e non dà ragione in automatico.
- Analisi più propositive: spiega il rapporto tra scelte formali ed effetto sullo spettatore, propone letture alternative e dettagli da osservare.
- Prompt più esplicito contro parafrasi, approvazioni automatiche e interpretazioni non supportate.
- Nuova icona launcher: monogramma “A” avorio con dettaglio oro su fondo antracite.

## Versione 0.7.0
- Chat generale e dialogo sul film ora usano sessioni del modello separate.
- La discussione sul film riceve anche sinossi e fonte della scheda, oltre a opinione, appunti e timecode.
- Istruzioni di dialogo focalizzate sul film selezionato e sulla domanda specifica, con limiti contro digressioni e dettagli inventati.
- Cronologia del dialogo sul film salvata separatamente e ripristinata nel contesto della stessa opera.

Assistente cinematografico personale: aiuta a osservare il linguaggio dei film, conservare appunti durante la visione, sviluppare le proprie interpretazioni e imparare storia e teoria del cinema. Alfred non assegna verdetti al posto dell'utente: facilita la comprensione e il confronto.

## Modello locale — versione 0.6

- **Modello principale:** Qwen3 1.7B INT4 in formato LiteRT-LM, circa 932 MB, scaricato separatamente dall'APK.
- **Compatibilità:** LiteRT-LM Android 0.18.0; accelerazione GPU con ripiego su CPU se il backend GPU non si inizializza.
- **Modello precedente:** Qwen3 0.6B resta sul dispositivo come fallback, se l'1.7B non riesce ad avviarsi.
- **Generazione:** modalità thinking disattivata per le risposte standard, temperatura 0.7, top-k 20, top-p 0.8, limite di 720 token per risposta e penalità leggera contro le ripetizioni.
- **Dati:** modello, archivio, taccuino, note e cronologia restano locali. Il download del nuovo modello avviene solo quando l'utente lo avvia dalle Impostazioni.

La famiglia Qwen3 supporta la modalità thinking; LiteRT-LM permette di configurarla per singolo messaggio. In Alfred la modalità diretta è scelta per ridurre latenza e impedire che il budget di risposta venga consumato dal ragionamento prima del testo visibile.

## Funzioni

- **Chat locale:** conversazione con Alfred e cronologia locale.
- **Cineteca:** ricerca online del film prima dell'inserimento. Se è configurato un TMDB Read Access Token, Alfred recupera titolo, anno, sinossi, regia, generi, paese e locandina. Senza token usa Wikidata e Wikipedia italiana/inglese.
- **Inserimento tra i visti:** il film viene registrato soltanto quando l'utente seleziona il risultato corretto. Il parere personale resta vuoto e viene aggiunto successivamente, a scelta dell'utente.
- **Taccuino di visione:** annotazioni durante la proiezione con timecode, categoria e testo libero, collegate al film.
- **Discussione con Alfred:** usa anche le annotazioni timecode del taccuino per avviare il confronto.
- **Scuola di cinema:** lezioni strutturate, glossario, esercizi e verifiche.
- **Dove vedere un film:** provider italiani tramite TMDB quando è configurato il token, oppure collegamento alla ricerca JustWatch Italia.
- **Backup locale:** esportazione e ripristino JSON di Cineteca, note, sessioni di Dialogo, progressi del Corso, preferenze, Watchlist e ricerche recenti. Il token TMDB è incluso se presente; il modello AI resta escluso.

## Dispositivo target

Samsung Galaxy A35 5G (Exynos 1380). Il modello 1.7B INT4 è più grande e richiede più memoria del vecchio 0.6B. Le prestazioni effettive del backend GPU sul Galaxy A35 non sono state ancora misurate; se il backend GPU non si inizializza, Alfred prova la CPU. Le prestazioni possono variare con RAM disponibile, temperatura e carico del telefono.

## Build

Aprire la cartella `android-app` in Android Studio con JDK 17 e Android SDK 36.

```bash
gradle assembleDebug
gradle assembleRelease
```

- APK debug: `app/build/outputs/apk/debug/app-debug.apk`.
- APK release firmata: `app/build/outputs/apk/release/app-release.apk`, solo quando sono disponibili tutti i parametri di firma.
- APK release senza firma: `app/build/outputs/apk/release/app-release-unsigned.apk`; serve per verificare la build, non è la consegna definitiva.

La firma viene letta esclusivamente da variabili d'ambiente: `ALFRED_RELEASE_STORE_FILE`, `ALFRED_RELEASE_STORE_PASSWORD`, `ALFRED_RELEASE_KEY_ALIAS` e `ALFRED_RELEASE_KEY_PASSWORD`. La procedura GitHub Actions è descritta in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

## Installazione e aggiornamento

L'identificativo dell'app resta `it.fuoricampo.alfred`. Android consente l'aggiornamento in-place solo se APK installata e nuova APK sono firmate con lo stesso certificato. La firma debug usata per le build di prova è diversa dalla futura firma release.

Per passare dalla versione debug alla prima release:
1. Nella app debug aprire **Impostazioni → Backup locale → Esporta backup JSON** e conservare il file in un luogo privato.
2. Installare la release firmata. Poiché i certificati sono diversi, Android non consente l'aggiornamento in-place: occorre disinstallare la debug e installare la release.
3. Nella release aprire **Impostazioni → Backup locale → Ripristina da backup** e selezionare il file esportato.
4. Verificare Cineteca, note, progressi, cronologie e Watchlist prima di proseguire.

Il backup contiene anche il token TMDB se salvato: trattalo come un dato riservato. Il modello AI non è incluso e, dopo la disinstallazione, dovrà essere scaricato nuovamente dalle Impostazioni. Per tutti gli aggiornamenti successivi della release, conserva la stessa chiave di firma: non rigenerarla e non perderla.

## TMDB e ricerca

Il token TMDB è facoltativo e va inserito nelle Impostazioni. Con il token Alfred può recuperare dati strutturati e crediti del film. Senza token usa Wikidata e Wikipedia come fonti alternative; alcuni campi potrebbero non essere disponibili o richiedere verifica. I dati recuperati mostrano sempre un collegamento alla fonte.

## Limiti noti

La ricerca del catalogo dipende dalla connessione e dai servizi esterni. Il modello 1.7B offre più capacità rispetto al 0.6B, ma resta un modello locale compatto: non raggiunge la qualità di un grande modello cloud. Sul Galaxy A35 non sono ancora disponibili benchmark fisici della velocità; la scelta GPU/CPU è verificata al caricamento ma la velocità va provata sul dispositivo reale.
