# Alfred — Android

Assistente cinematografico ibrido per Android. Alfred combina un modello linguistico locale con ricerca online opzionale, memoria conversazioni locale e una personalità da gentiluomo britannico: composto, discreto, brillante e lievemente ironico.

## Dispositivo target
Samsung Galaxy A35 5G (Exynos 1380). Modello iniziale Qwen3-0.6B LiteRT-LM, circa 614 MB, contesto 4096. Compatibilità e velocità effettiva devono essere verificate sul dispositivo fisico. L'app prova GPU e ripiega su CPU.

## Funzioni nello scaffold
- Chat multi-turn con Qwen3 0.6B on-device.
- Download del modello dall'app e verifica della dimensione.
- Ricerca via Wikipedia e TMDB opzionale tramite Read Access Token.
- Modalità online attivabile/disattivabile.
- Cronologia chat locale.
- Prompt specializzato nell'analisi cinematografica e con la personalità di Alfred.
- Workflow GitHub Actions per generare APK debug.

## Build
Aprire la cartella android-app in Android Studio con JDK 17 e Android SDK 36. Da terminale eseguire gradle assembleDebug. L'APK sarà in app/build/outputs/apk/debug/app-debug.apk.

## Primo avvio
1. Installa l'APK.
2. Apri Impostazioni e scarica il modello (circa 614 MB; consigliati Wi-Fi e spazio libero aggiuntivo).
3. Attendi l'inizializzazione.
4. Disattiva la modalità online per usare soltanto il modello locale.

## TMDB
Il token è facoltativo. Creare un account TMDB e generare un API Read Access Token dalle impostazioni sviluppatore TMDB. Il token è memorizzato localmente nell'app e non va inserito nel repository.

## Limiti della prima build
Non è ancora un APK verificato su Galaxy A35: la build CI produce il file, ma la prova sul dispositivo reale resta necessaria. La ricerca usa Wikipedia e, se configurato, TMDB; non è un motore di ricerca web generale. L'archivio film strutturato, RAG documentale, import/export e gestione avanzata delle fonti sono tappe successive. Il modello 0.6B è volutamente piccolo e può essere meno accurato di un modello cloud.
