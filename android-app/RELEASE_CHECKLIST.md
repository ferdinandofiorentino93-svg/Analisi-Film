# Alfred 1.0.0 — checklist di release

Questo documento distingue la build tecnica dalla release pronta per l'installazione e la distribuzione.

## Identità della release

- Version name: `1.0.0`
- Version code: `13`
- Application ID: `it.fuoricampo.alfred`
- Min SDK: 26
- Target SDK: 35
- Compilazione: JDK 17, Android SDK 36, Gradle 8.13
- Il modello Qwen3 1.7B INT4 (circa 932 MB) viene scaricato separatamente dall'app.

## Firma privata

La chiave di firma è una credenziale di lungo periodo. Non inserirla nel repository, nei commit, negli issue o negli artefatti pubblici. Conservare il file keystore e le password in almeno due luoghi sicuri e separati.

Generare il keystore su un computer fidato con JDK 17 o successivo:

```bash
keytool -genkeypair -v \
  -keystore alfred-release.jks \
  -alias alfred-release \
  -keyalg RSA -keysize 4096 -validity 10000
```

Conservare il keystore originale. Per configurare GitHub Actions, codificarlo in Base64 senza modificarlo:

- Linux: `base64 -w 0 alfred-release.jks`
- macOS: `base64 < alfred-release.jks | tr -d '\n'`
- PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("alfred-release.jks"))`

Nel repository GitHub aprire **Settings → Secrets and variables → Actions** e creare questi repository secrets:

| Secret | Valore |
|---|---|
| `ALFRED_RELEASE_KEYSTORE_BASE64` | Contenuto Base64 del file keystore |
| `ALFRED_RELEASE_STORE_PASSWORD` | Password del keystore |
| `ALFRED_RELEASE_KEY_ALIAS` | `alfred-release` |
| `ALFRED_RELEASE_KEY_PASSWORD` | Password della chiave |

Non condividere i valori dei secret in chat o nei file del progetto. La pipeline fallisce se è presente solo una parte dei quattro secret; se sono tutti assenti, compila una release non firmata solo come controllo tecnico.

Dopo la configurazione, avviare manualmente **Actions → Build Alfred Android APK → Run workflow**. La pipeline deve indicare che la firma è configurata e completare la verifica di `apksigner`. L'artefatto firmato si chiama `Alfred-1.0.0-release-apk`.

## Compatibilità degli aggiornamenti e dati personali

Android installa un aggiornamento sopra un'app esistente solo quando la nuova APK usa lo stesso certificato di firma. La APK debug di test e la APK release firmata con una nuova chiave hanno certificati differenti: non tentare un aggiornamento in-place.

Alfred include **Impostazioni → Backup locale** con esportazione e ripristino JSON. Il backup contiene i due archivi SharedPreferences dell'app: Cineteca, note, sessioni di Dialogo, progressi del Corso, preferenze, Watchlist e ricerche recenti. Include anche il token TMDB se salvato; il file va conservato in modo privato. Il modello AI non è incluso.

Prima della prima installazione release su un dispositivo che contiene già dati Alfred:
- esportare il backup dalla versione attualmente installata e verificare che il file JSON sia stato creato;
- conservare il file al di fuori dell'app, in un luogo sicuro;
- per il passaggio debug → release, disinstallare la debug solo dopo l'esportazione, installare la release firmata e ripristinare il JSON;
- verificare conteggio e contenuto della Cineteca, note, sessioni, lezioni completate e Watchlist;
- installare una seconda build con la stessa chiave release e verificare l'aggiornamento in-place senza perdita dei dati.

Il modello locale non è incluso nell'APK e, dopo la disinstallazione della debug, dovrà essere scaricato nuovamente.

## Verifica funzionale sul Galaxy A35

Eseguire i test sul dispositivo reale, con una installazione pulita e una verifica di aggiornamento. Annotare esito e anomalie prima di dichiarare la release pronta.

- [ ] Avvio iniziale, introduzione e navigazione fra le sei sezioni.
- [ ] Cineteca: ricerca film e serie, inserimento, modifica, eliminazione e persistenza dopo riavvio.
- [ ] Collegamento Cineteca ↔ Streaming: apertura con tipo Film/Serie corretto e aggiornamento dei metadati senza perdere voto o note.
- [ ] Taccuino: creazione, modifica/lettura ed eliminazione di note; collegamento a film e timecode.
- [ ] Corso: avanzamento, verifica e persistenza delle lezioni completate; note riapribili dal Taccuino.
- [ ] Dialogo: nuova sessione, ripresa, rinomina, eliminazione e persistenza delle conversazioni.
- [ ] Modello locale: download, caricamento GPU e ripiego CPU quando necessario; invio e ricezione di più messaggi.
- [ ] Dettatura: richiesta del permesso al momento dell'uso, trascrizione e annullamento.
- [ ] Impostazioni: preferenza online/offline e token TMDB salvati sul dispositivo.
- [ ] Backup locale: esportazione JSON, verifica del file e ripristino su installazione release, controllando Cineteca, note, Dialogo, Corso e Watchlist.
- [ ] Streaming: gestione di rete assente, ricerca vuota, dati provider non disponibili e collegamenti JustWatch.
- [ ] Layout con caratteri di sistema ingranditi, tastiera aperta, rotazione supportata e scrolling delle schermate lunghe.
- [ ] Chiusura forzata e riapertura dell'app senza perdita di dati.

## Criteri per dichiarare Alfred 1.0.0 pronta

- build `assembleDebug` e `assembleRelease` riuscite;
- release firmata e verificata con `apksigner`;
- test funzionali sul Galaxy A35 completati;
- migrazione dei dati dalla build di prova verificata, quando applicabile;
- keystore di release conservato in modo sicuro e sottoposto a backup;
- APK finale e checksum conservati insieme alle note della release.

Una build riuscita da GitHub Actions, da sola, non dimostra che l'app sia stata testata sul dispositivo né che la release sia pronta per la distribuzione.
