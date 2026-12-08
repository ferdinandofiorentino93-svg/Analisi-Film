# Alfred — Android

Assistente cinematografico personale: aiuta a osservare il linguaggio dei film, conservare appunti durante la visione, sviluppare le proprie interpretazioni e imparare storia e teoria del cinema. Alfred non assegna verdetti al posto dell'utente: facilita la comprensione e il confronto.

## Funzioni della versione 0.4
- **Chat locale:** Qwen3 0.6B tramite LiteRT-LM, con cronologia locale.
- **Cineteca:** ricerca online del film prima dell'inserimento. Se è configurato un TMDB Read Access Token, Alfred recupera titolo, anno, sinossi, regia, generi, paese e locandina. Senza token usa la ricerca e le schede disponibili su Wikipedia, con i dati che la fonte rende reperibili.
- **Inserimento tra i visti:** il film viene registrato soltanto quando l'utente seleziona il risultato corretto. Il parere personale resta vuoto e viene aggiunto successivamente, a scelta dell'utente.
- **Taccuino di visione:** sezione separata per annotazioni durante la proiezione, con timecode, categoria (scena, regia, fotografia, montaggio, suono, dialogo, personaggi, tema, domanda o reazione) e testo libero. Ogni appunto è collegato al film e modificabile/eliminabile.
- **Discussione con Alfred:** usa anche le annotazioni timecode del taccuino per avviare il confronto.
- **Scuola di cinema:** 8 micro-lezioni iniziali con quiz e progressi.
- **Dove vedere un film:** provider italiani tramite TMDB quando è configurato il token, oppure collegamento alla ricerca JustWatch Italia.
- **Modalità ibrida:** ricerca online soltanto quando serve; progressi e dati personali restano sul dispositivo.

## Dispositivo target
Samsung Galaxy A35 5G (Exynos 1380). Modello Qwen3-0.6B LiteRT-LM, circa 614 MB. Compatibilità e velocità effettiva dipendono dal backend GPU/CPU e devono essere verificate sul dispositivo fisico.

## Build
Aprire la cartella `android-app` in Android Studio con JDK 17 e Android SDK 36. Da terminale eseguire `gradle assembleDebug`. L'APK sarà in `app/build/outputs/apk/debug/app-debug.apk`.

## Installazione
La versione 0.4 mantiene lo stesso identificativo dell'app Alfred 0.3 (`it.fuoricampo.alfred`) e usa la stessa chiave debug stabile configurata nella workflow GitHub Actions. Può essere installata come aggiornamento della 0.3 consegnata con la build stabile. Non disinstallare l'app per non perdere modello locale e dati.

## TMDB e ricerca
Il token TMDB è facoltativo e va inserito nelle Impostazioni. Con il token Alfred può recuperare dati strutturati e crediti del film. Senza token usa Wikipedia come fonte alternativa; alcuni campi, come regia o anno, potrebbero non essere disponibili o richiedere verifica. I dati recuperati mostrano sempre un collegamento alla fonte.

## Limiti noti
La prima versione del taccuino offre appunti testuali con timecode e categorie, non ancora trascrizione automatica o cattura di fotogrammi. Il corso contiene 8 lezioni introduttive da ampliare. La disponibilità streaming cambia nel tempo e va verificata sul servizio di destinazione. Qwen3 0.6B è un modello compatto e può produrre risposte meno approfondite di un modello cloud.
