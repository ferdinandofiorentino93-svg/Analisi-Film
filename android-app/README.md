# Alfred — Android

Assistente cinematografico personale: aiuta a osservare il linguaggio dei film, conservare appunti, sviluppare le proprie interpretazioni e imparare storia e teoria del cinema. Alfred non assegna verdetti al posto dell'utente: facilita la comprensione e il confronto.

## Funzioni della versione 0.3
- **Chat locale:** Qwen3 0.6B tramite LiteRT-LM, con cronologia locale.
- **Cineteca personale:** inserimento e modifica dei film visti, anno, regista, parere personale, appunti, data e valutazione facoltativa.
- **Discussione con Alfred:** conversazione sul film selezionato, usando il parere e gli appunti salvati per avviare il confronto.
- **Scuola di cinema:** prime 8 micro-lezioni con contenuti e quiz su linguaggio cinematografico e storia del cinema; progressi e XP salvati sul dispositivo.
- **Dove vedere un film:** ricerca dei provider italiani via TMDB quando è configurato un Read Access Token; in alternativa collegamento alla ricerca JustWatch Italia.
- **Modalità ibrida:** ricerca online limitata alle domande che richiedono dati aggiornati, per non rallentare ogni conversazione.
- **Impostazioni:** download del modello, modalità online e token TMDB facoltativo.

## Dispositivo target
Samsung Galaxy A35 5G (Exynos 1380). Modello Qwen3-0.6B LiteRT-LM, circa 614 MB. Compatibilità e velocità effettiva dipendono dal backend GPU/CPU e devono essere verificate sul dispositivo fisico.

## Build
Aprire la cartella `android-app` in Android Studio con JDK 17 e Android SDK 36. Da terminale eseguire `gradle assembleDebug`. L'APK sarà in `app/build/outputs/apk/debug/app-debug.apk`.

## Installazione della versione 0.3.0
Questa versione usa un nuovo identificativo Android (`it.fuoricampo.alfred`) per convivere con la precedente build debug, che è stata firmata con una chiave diversa. Installa Alfred 0.3 senza disinstallare la vecchia app: così i dati e il modello già presenti nella versione precedente restano intatti. La nuova app è una nuova installazione e richiede un nuovo download del modello (circa 614 MB). Le build successive riutilizzano una chiave debug conservata nella cache GitHub Actions.

## Primo avvio
1. Installa l'APK.
2. Apri Impostazioni e scarica il modello (circa 614 MB; consigliati Wi-Fi e spazio libero aggiuntivo).
3. Attendi l'inizializzazione.
4. Abilita la connessione online per le ricerche aggiornate; il modello locale continua a generare le risposte sul dispositivo.

## TMDB e streaming
Il token è facoltativo. Creare un account TMDB e generare un API Read Access Token dalle impostazioni sviluppatore TMDB. Il token è memorizzato localmente nell'app e non va inserito nel repository. Senza token Alfred apre JustWatch Italia per la ricerca aggiornata; con il token mostra i provider che TMDB segnala per l'Italia.

## Limiti noti
La prima versione del corso contiene 8 lezioni introduttive, da ampliare con nuovi moduli ed esercizi. L'elenco streaming è indicativo e può cambiare: verificare sempre il catalogo e la disponibilità sul servizio di destinazione. Qwen3 0.6B è un modello compatto e può produrre risposte meno approfondite o meno precise di un modello cloud; i tempi effettivi vanno misurati sul telefono.
