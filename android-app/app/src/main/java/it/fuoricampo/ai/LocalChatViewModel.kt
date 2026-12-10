package it.fuoricampo.ai

import android.app.ActivityManager
import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

data class ChatLine(val role:String,val text:String,val sources:List<WebSource> = emptyList())
data class AiUiState(
    val ready:Boolean=false, val downloading:Boolean=false, val progress:Int=0,
    val busy:Boolean=false, val messages:List<ChatLine> = emptyList(),
    val status:String="Alfred non è ancora configurato", val error:String?=null, val online:Boolean=true,
    val films:List<FilmEntry> = emptyList(),
    val filmSearchLoading:Boolean=false, val filmSearchResults:List<FilmSearchResult> = emptyList(),
    val filmSearchError:String?=null,
    val completedLessons:Set<String> = emptySet(),
    val filmDiscussionFilmId:String="",
    val filmDiscussionMessages:List<ChatLine> = emptyList(),
    val modelName:String="Nessun modello",
    val canUpgradeModel:Boolean=true,
    val hasModelFile:Boolean=false,
    val hasExperimentalModel:Boolean=false,
    val hasGemmaModel:Boolean=false,
    val filmSuggestions:List<FilmSuggestion> = emptyList(),
    val filmSuggestionsLoading:Boolean=false,
    val filmSuggestionsError:String?=null,
    val streamingLoading:Boolean=false, val streamingTitle:String="", val streamingResults:List<WebSource> = emptyList(),
    val streamingError:String?=null,
    val dailyPosterTitle:String="",
    val dailyPosterUrl:String="",
    val dailyPosterAttribution:String="",
    val dailyPosterLicense:String="",
    val dailyPosterLicenseUrl:String="",
    val dailyPosterSourceUrl:String="",
    val cinemaCity:String="",
    val cinemaReminders:List<CinemaReminder> = emptyList()
)

class LocalChatViewModel(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("fuori_campo_ai",Context.MODE_PRIVATE)
    private val executor=Executors.newSingleThreadExecutor()
    // JSON serialization and preference writes must not run on Android's UI thread.
    private val storageExecutor=Executors.newSingleThreadExecutor()
    private val modelDispatcher=executor.asCoroutineDispatcher()
    private var engine:Engine?=null
    private var conversation:Conversation?=null
    private var filmConversation:Conversation?=null
    private var filmConversationFilmId:String?=null
    private val research=FilmResearch(app.cacheDir)
    private val cinemaReminderScheduler=CinemaReminderScheduler(app)

    private val modelDirectory:File
        get()=getApplication<Application>().getExternalFilesDir(null)
            ?: getApplication<Application>().filesDir
    private val legacyModelFile:File
        get()=File(modelDirectory,"Qwen3-0.6B.litertlm")
    private val advancedModelFile:File
        get()=File(modelDirectory,"Qwen3-1.7B-int4.litertlm")
    private val advancedModelUrl=
        "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm"
    private val experimentalModelFile:File
        get()=File(modelDirectory,"Qwen3-4B-mixed-int4.litertlm")
    private val experimentalModelUrl=
        "https://huggingface.co/litert-community/Qwen3-4B/resolve/main/qwen3_4b_mixed_int4.litertlm"
    private val gemmaModelFile:File
        get()=File(modelDirectory,"gemma-4-E2B-it.litertlm")
    private val gemmaModelUrl=
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"

    private fun hasLegacyModel():Boolean =
        legacyModelFile.isFile && legacyModelFile.length() in 550_000_000L..700_000_000L

    private fun hasAdvancedModel():Boolean =
        advancedModelFile.isFile && advancedModelFile.length() in 850_000_000L..1_050_000_000L

    private fun hasExperimentalModel():Boolean =
        experimentalModelFile.isFile && experimentalModelFile.length() in 2_000_000_000L..2_450_000_000L

    private fun hasGemmaModel():Boolean =
        gemmaModelFile.isFile && gemmaModelFile.length() in 2_450_000_000L..2_800_000_000L

    private fun preferredModel():Pair<File,String>? = when {
        prefs.getString("preferred_model","")=="gemma4_e2b" && hasGemmaModel()->
            gemmaModelFile to "Gemma 4 E2B IT"
        prefs.getString("preferred_model","")=="qwen3_4b" && hasExperimentalModel()->
            experimentalModelFile to "Qwen3 4B INT4 · sperimentale"
        hasAdvancedModel()->advancedModelFile to "Qwen3 1.7B INT4"
        hasLegacyModel()->legacyModelFile to "Qwen3 0.6B"
        else->null
    }

    private data class ActiveModel(
        val engine:Engine,
        val conversation:Conversation,
        val backend:String
    )

    private data class ActivationResult(
        val label:String,
        val backend:String,
        val warning:String?=null
    )

    private fun newConversationConfig(
        systemPrompt:String=PROMPT,
        initialMessages:List<Message> = emptyList()
    )=ConversationConfig(
        systemInstruction=Contents.of(systemPrompt),
        initialMessages=initialMessages,
        samplerConfig=SamplerConfig(topK=20,topP=0.8,temperature=0.7)
    )

    private fun openModel(modelFile:File):ActiveModel {
        var gpuError:Exception?=null
        var gpu:Engine?=null
        try {
            val created=Engine(EngineConfig(
                modelPath=modelFile.absolutePath,
                backend=Backend.GPU(),
                cacheDir=getApplication<Application>().cacheDir.path
            ))
            gpu=created
            created.initialize()
            return ActiveModel(created,created.createConversation(newConversationConfig()),"GPU")
        } catch(e:OutOfMemoryError) {
            runCatching{gpu?.close()}
            if(modelFile.absolutePath==experimentalModelFile.absolutePath) {
                throw IllegalStateException("Qwen3 4B ha superato la memoria disponibile durante la creazione o l'avvio GPU. Alfred proverà a ripristinare Qwen3 1.7B.",e)
            }
            throw IllegalStateException("Memoria insufficiente per avviare il modello locale sulla GPU.",e)
        } catch(e:Exception) {
            gpuError=e
            runCatching{gpu?.close()}
        }

        // Do not retry the 4B model on CPU after a GPU failure: that could create
        // a second severe memory spike on a mid-range phone. Keep the 1.7B fallback.
        if(modelFile.absolutePath==experimentalModelFile.absolutePath) {
            throw IllegalStateException("Qwen3 4B non è riuscito ad avviarsi sulla GPU. Per sicurezza non provo la CPU: Alfred ripristinerà il modello 1.7B.",gpuError)
        }

        var cpu:Engine?=null
        try {
            val created=Engine(EngineConfig(
                modelPath=modelFile.absolutePath,
                backend=Backend.CPU(),
                cacheDir=getApplication<Application>().cacheDir.path
            ))
            cpu=created
            created.initialize()
            return ActiveModel(created,created.createConversation(newConversationConfig()),"CPU")
        } catch(e:OutOfMemoryError) {
            runCatching{cpu?.close()}
            throw IllegalStateException("Memoria insufficiente anche per l'avvio CPU del modello locale.",e)
        } catch(e:Exception) {
            runCatching{cpu?.close()}
            throw IllegalStateException(
                "Avvio GPU e CPU non riuscito. GPU: ${gpuError?.message}; CPU: ${e.message}"
            )
        }
    }

    /**
     * Gemma 4 E2B uses the standard CPU LiteRT-LM artifact on this device.
     * The A35's Mali GPU is deliberately not selected for this first trial.
     */
    private fun openGemmaCpuModel():ActiveModel {
        val app=getApplication<Application>()
        val activityManager=app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo=ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        val minimumAvailableRam=2_000_000_000L
        if(memoryInfo.lowMemory || memoryInfo.availMem<minimumAvailableRam){
            val available=String.format(java.util.Locale.ITALY,"%.2f",memoryInfo.availMem/1_000_000_000.0)
            throw IllegalStateException(
                "Memoria RAM disponibile insufficiente per provare Gemma 4 E2B (disponibili " + available + " GB). Chiudi le app in background e riprova. Qwen3 1.7B resta disponibile."
            )
        }

        val created=Engine(EngineConfig(
            modelPath=gemmaModelFile.absolutePath,
            backend=Backend.CPU(),
            cacheDir=app.cacheDir.path
        ))
        try{
            created.initialize()
            return ActiveModel(
                created,
                created.createConversation(newConversationConfig()),
                "CPU · XNNPACK"
            )
        }catch(e:OutOfMemoryError){
            runCatching{created.close()}
            throw e
        }catch(e:Exception){
            runCatching{created.close()}
            throw e
        }
    }

    private fun restoreQwenAfterGemmaFailure(reason:String):ActivationResult{
        closeCurrentModel()
        System.gc()
        try{Thread.sleep(450)}catch(_:InterruptedException){Thread.currentThread().interrupt()}
        val fallbackFile=when{
            hasAdvancedModel()->advancedModelFile
            hasLegacyModel()->legacyModelFile
            else->throw IllegalStateException("Gemma non si è avviato e non trovo un modello Qwen di ripristino. " + reason)
        }
        val fallback=openModel(fallbackFile)
        engine=fallback.engine
        conversation=fallback.conversation
        val label=if(fallbackFile==advancedModelFile)"Qwen3 1.7B INT4 · ripristino" else "Qwen3 0.6B · ripristino"
        return ActivationResult(
            label,
            fallback.backend,
            "Gemma 4 E2B non è riuscito ad avviarsi su questo telefono: " + reason + ". Ho ripristinato " + label + "."
        )
    }

    private fun activateGemmaModel():ActivationResult{
        closeCurrentModel()
        System.gc()
        return try{
            val active=openGemmaCpuModel()
            engine=active.engine
            conversation=active.conversation
            ActivationResult("Gemma 4 E2B IT",active.backend)
        }catch(e:OutOfMemoryError){
            runCatching{closeCurrentModel()}
            restoreQwenAfterGemmaFailure("memoria insufficiente durante il caricamento CPU")
        }catch(e:Exception){
            runCatching{closeCurrentModel()}
            restoreQwenAfterGemmaFailure(e.message ?: "errore di inizializzazione")
        }
    }

    private fun publishGemmaActivation(result:ActivationResult){
        val isGemma=result.label.startsWith("Gemma 4")
        prefs.edit().putString("preferred_model",if(isGemma)"gemma4_e2b" else "qwen3_1.7b").apply()
        main{
            _ui.update{it.copy(
                ready=true,
                downloading=false,
                progress=100,
                status=if(result.warning==null)
                    "Alfred è al vostro servizio · " + result.label + " · " + result.backend
                else result.warning,
                error=null,
                modelName=result.label,
                canUpgradeModel=!isGemma,
                hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                hasExperimentalModel=hasExperimentalModel(),
                hasGemmaModel=hasGemmaModel()
            )}
        }
    }

    private fun closeCurrentModel() {
        try{conversation?.close()}catch(_:Exception){}
        try{filmConversation?.close()}catch(_:Exception){}
        try{engine?.close()}catch(_:Exception){}
        conversation=null
        filmConversation=null
        filmConversationFilmId=null
        engine=null
    }

    private fun activateModelFile(modelFile:File,label:String):ActivationResult {
        closeCurrentModel()
        return try {
            val active=openModel(modelFile)
            engine=active.engine
            conversation=active.conversation
            ActivationResult(label,active.backend)
        } catch(e:Exception) {
            val fallbackFile=when {
                modelFile.absolutePath==experimentalModelFile.absolutePath && hasAdvancedModel()->advancedModelFile
                modelFile.absolutePath==experimentalModelFile.absolutePath && hasLegacyModel()->legacyModelFile
                modelFile.absolutePath==advancedModelFile.absolutePath && hasLegacyModel()->legacyModelFile
                else->null
            }
            if(fallbackFile!=null) {
                val fallback=openModel(fallbackFile)
                engine=fallback.engine
                conversation=fallback.conversation
                val fallbackLabel=if(fallbackFile==advancedModelFile)"Qwen3 1.7B INT4 · ripristino" else "Qwen3 0.6B · ripristino"
                ActivationResult(
                    fallbackLabel,
                    fallback.backend,
                    "Il modello superiore non è riuscito ad avviarsi su questo telefono. Ho ripristinato $fallbackLabel; il file sperimentale resta disponibile per un nuovo tentativo."
                )
            } else throw e
        }
    }

    private val _ui=MutableStateFlow(
        AiUiState(
            messages=restoreMessages(),
            films=restoreFilms(),
            completedLessons=restoreLessons(),
            filmDiscussionFilmId=prefs.getString("film_discussion_id","") ?: "",
            filmDiscussionMessages=restoreFilmDiscussionMessages(),
            online=prefs.getBoolean("online",true),
            cinemaCity=prefs.getString("cinema_city","") ?: "",
            cinemaReminders=restoreCinemaReminders(),
            modelName=preferredModel()?.second ?: "Nessun modello",
            canUpgradeModel=preferredModel()?.second!="Qwen3 1.7B INT4",
            hasModelFile=preferredModel()!=null,
            hasExperimentalModel=hasExperimentalModel(),
            hasGemmaModel=hasGemmaModel()
        )
    )
    val ui:StateFlow<AiUiState> = _ui.asStateFlow()

    init {
        // Remove the retired catalogue credential from existing installations.
        prefs.edit().remove("tmdb_token").apply()
        CinemaReminderScheduler.createNotificationChannel(app)
        _ui.value.cinemaReminders.forEach { cinemaReminderScheduler.schedule(it) }
        if(preferredModel()!=null) loadModel()
    }
    fun setCinemaCity(value:String){
        val clean=value.trim().take(80)
        prefs.edit().putString("cinema_city",clean).apply()
        _ui.update{it.copy(cinemaCity=clean)}
    }

    fun saveCinemaReminder(reminder:CinemaReminder){
        val current=_ui.value.cinemaReminders.filterNot{it.id==reminder.id}
        val updated=(current+reminder).sortedBy{it.startsAtMillis}
        prefs.edit().putString(
            CinemaReminderScheduler.PREFS_KEY,
            CinemaReminderScheduler.encode(updated)
        ).apply()
        _ui.update{it.copy(cinemaReminders=updated)}
        cinemaReminderScheduler.schedule(reminder)
    }

    fun deleteCinemaReminder(reminder:CinemaReminder){
        cinemaReminderScheduler.cancel(reminder)
        val updated=_ui.value.cinemaReminders.filterNot{it.id==reminder.id}
        prefs.edit().putString(
            CinemaReminderScheduler.PREFS_KEY,
            CinemaReminderScheduler.encode(updated)
        ).apply()
        _ui.update{it.copy(cinemaReminders=updated)}
    }

    private fun restoreCinemaReminders():List<CinemaReminder> =
        CinemaReminderScheduler.decode(prefs.getString(CinemaReminderScheduler.PREFS_KEY,"[]"))

    fun setOnline(value:Boolean){
        prefs.edit().putBoolean("online",value).apply()
        _ui.update {
            if (value && !it.online) it.copy(
                online=true,
                dailyPosterTitle="",
                dailyPosterUrl="",
                dailyPosterAttribution="",
                dailyPosterLicense="",
                dailyPosterLicenseUrl="",
                dailyPosterSourceUrl=""
            ) else it.copy(online=value)
        }
    }

    fun findDailyFilmPoster(title:String,year:String){
        val cleanTitle=title.trim()
        if(cleanTitle.isBlank() || _ui.value.dailyPosterTitle==cleanTitle)return
        _ui.update{it.copy(
            dailyPosterTitle=cleanTitle,
            dailyPosterUrl="",
            dailyPosterAttribution="",
            dailyPosterLicense="",
            dailyPosterLicenseUrl="",
            dailyPosterSourceUrl=""
        )}
        if(!_ui.value.online)return

        viewModelScope.launch(Dispatchers.IO){
            val poster=runCatching {
                research.posterForFilm(cleanTitle,year)
            }.getOrNull()
            main{
                _ui.update{current->
                    if(current.dailyPosterTitle==cleanTitle && poster!=null)current.copy(
                        dailyPosterUrl=poster.imageUrl,
                        dailyPosterAttribution=poster.attribution,
                        dailyPosterLicense=poster.license,
                        dailyPosterLicenseUrl=poster.licenseUrl,
                        dailyPosterSourceUrl=poster.sourceUrl
                    ) else current
                }
            }
        }
    }

    fun downloadModel(){
        if(_ui.value.downloading || _ui.value.busy || _ui.value.modelName=="Qwen3 1.7B INT4")return

        if(hasAdvancedModel()) {
            _ui.update{it.copy(downloading=true,error=null,status="Attivazione del modello avanzato…")}
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val result=withContext(modelDispatcher) {
                        activateModelFile(advancedModelFile,"Qwen3 1.7B INT4")
                    }
                    main {
                        prefs.edit().putString("preferred_model","qwen3_1.7b").apply()
                        _ui.update{it.copy(
                            ready=true,downloading=false,progress=100,
                            status=if(result.warning==null)
                                "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                            else result.warning,
                            error=null,modelName=result.label,
                            canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                            hasModelFile=true,
                            hasExperimentalModel=hasExperimentalModel()
                        )}
                    }
                } catch(e:Exception) {
                    main{_ui.update{it.copy(downloading=false,error=e.message,status="Attivazione modello non riuscita")}}
                }
            }
            return
        }

        val app=getApplication<Application>()
        _ui.update{it.copy(downloading=true,progress=0,error=null,status="Download Qwen3 1.7B · circa 932 MB…")}
        viewModelScope.launch(Dispatchers.IO){
            try{
                if(advancedModelFile.exists())advancedModelFile.delete()
                val request=DownloadManager.Request(Uri.parse(advancedModelUrl))
                    .setTitle("Alfred · Qwen3 1.7B INT4")
                    .setDescription("Modello cinematografico avanzato · circa 932 MB")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app,null,advancedModelFile.name)
                val dm=app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val id=dm.enqueue(request)
                var complete=false
                while(!complete){
                    dm.query(DownloadManager.Query().setFilterById(id)).use{cursor->
                        if(!cursor.moveToFirst())error("Download non trovato")
                        val status=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val done=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        _ui.update{it.copy(
                            progress=if(total>0)(done*100/total).toInt() else 0,
                            status="Download Qwen3 1.7B…"
                        )}
                        if(status==DownloadManager.STATUS_SUCCESSFUL)complete=true
                        if(status==DownloadManager.STATUS_FAILED)error(
                            "Download fallito: codice "+
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        )
                    }
                    if(!complete)delay(900)
                }
                check(hasAdvancedModel()){
                    "Il file scaricato è incompleto o ha una dimensione inattesa. Riprova il download."
                }
                _ui.update{it.copy(progress=100,status="Modello scaricato · inizializzazione sul telefono…")}
                val result=withContext(modelDispatcher) {
                    activateModelFile(advancedModelFile,"Qwen3 1.7B INT4")
                }
                prefs.edit().putString("preferred_model","qwen3_1.7b").apply()
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                        hasModelFile=true,
                        hasExperimentalModel=hasExperimentalModel()
                    )}
                }
            }catch(e:Exception){
                main{
                    _ui.update{it.copy(
                        downloading=false,
                        error=e.message ?: "Download o inizializzazione non riusciti",
                        status="Aggiornamento del modello non riuscito",
                        hasModelFile=preferredModel()!=null
                    )}
                }
            }
        }
    }

    fun downloadExperimentalModel(){
        if(_ui.value.downloading || _ui.value.busy)return

        if(hasExperimentalModel()){
            _ui.update{it.copy(downloading=true,progress=100,error=null,status="Provo ad avviare Qwen3 4B INT4 sulla GPU…")}
            viewModelScope.launch(Dispatchers.IO){
                try{
                    val result=withContext(modelDispatcher){
                        activateModelFile(experimentalModelFile,"Qwen3 4B INT4 · sperimentale")
                    }
                    val activated=result.label.startsWith("Qwen3 4B")
                    prefs.edit().putString("preferred_model",if(activated)"qwen3_4b" else "qwen3_1.7b").apply()
                    main{
                        _ui.update{it.copy(
                            ready=true,downloading=false,progress=100,
                            status=if(result.warning==null)
                                "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                            else result.warning,
                            error=null,modelName=result.label,
                            canUpgradeModel=!activated,
                            hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                            hasExperimentalModel=hasExperimentalModel()
                        )}
                    }
                }catch(e:Exception){
                    prefs.edit().putString("preferred_model","qwen3_1.7b").apply()
                    main{_ui.update{it.copy(
                        downloading=false,
                        error=e.message ?: "Qwen3 4B non è riuscito ad avviarsi.",
                        status="Ripristino del modello precedente",
                        hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                        hasExperimentalModel=hasExperimentalModel()
                    )}}
                }
            }
            return
        }

        // The 4B file is approximately 2.17 GiB; reserve extra space for the
        // download cache and GPU compilation cache before starting.
        val requiredFreeSpace=3_200_000_000L
        if(modelDirectory.usableSpace<requiredFreeSpace){
            _ui.update{it.copy(
                error="Spazio insufficiente: per provare Qwen3 4B servono almeno 3,2 GB liberi. Il modello 1.7B resta installato.",
                status="Download del modello sperimentale non avviato"
            )}
            return
        }

        val app=getApplication<Application>()
        _ui.update{it.copy(downloading=true,progress=0,error=null,status="Download Qwen3 4B INT4 · circa 2,17 GB…")}
        viewModelScope.launch(Dispatchers.IO){
            try{
                if(experimentalModelFile.exists())experimentalModelFile.delete()
                val request=DownloadManager.Request(Uri.parse(experimentalModelUrl))
                    .setTitle("Alfred · Qwen3 4B INT4")
                    .setDescription("Modello sperimentale locale · circa 2,17 GB")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app,null,experimentalModelFile.name)
                val dm=app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val id=dm.enqueue(request)
                var complete=false
                while(!complete){
                    dm.query(DownloadManager.Query().setFilterById(id)).use{cursor->
                        if(!cursor.moveToFirst())error("Download Qwen3 4B non trovato")
                        val status=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val done=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        _ui.update{it.copy(
                            progress=if(total>0)(done*100/total).toInt() else 0,
                            status="Download Qwen3 4B INT4 · ${if(total>0)String.format(java.util.Locale.ITALY,"%.2f",done/1_000_000_000.0)+" / "+String.format(java.util.Locale.ITALY,"%.2f",total/1_000_000_000.0)+" GB" else "in corso"}"
                        )}
                        if(status==DownloadManager.STATUS_SUCCESSFUL)complete=true
                        if(status==DownloadManager.STATUS_FAILED)error(
                            "Download Qwen3 4B fallito: codice "+
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        )
                    }
                    if(!complete)delay(1100)
                }
                check(hasExperimentalModel()){
                    "Il file Qwen3 4B scaricato è incompleto o ha una dimensione inattesa. Il modello 1.7B è rimasto intatto."
                }
                _ui.update{it.copy(progress=100,status="Qwen3 4B scaricato · provo l'avvio GPU sul telefono…",hasExperimentalModel=true)}
                val result=withContext(modelDispatcher){
                    activateModelFile(experimentalModelFile,"Qwen3 4B INT4 · sperimentale")
                }
                val activated=result.label.startsWith("Qwen3 4B")
                prefs.edit().putString("preferred_model",if(activated)"qwen3_4b" else "qwen3_1.7b").apply()
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=!activated,
                        hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                        hasExperimentalModel=hasExperimentalModel()
                    )}
                }
            }catch(e:Exception){
                prefs.edit().putString("preferred_model","qwen3_1.7b").apply()
                main{
                    _ui.update{it.copy(
                        downloading=false,
                        error=e.message ?: "Download o avvio di Qwen3 4B non riuscito.",
                        status="Il modello precedente resta disponibile",
                        hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                        hasExperimentalModel=hasExperimentalModel()
                    )}
                }
            }
        }
    }

    fun downloadGemmaModel(){
        if(_ui.value.downloading || _ui.value.busy)return

        if(hasGemmaModel()){
            _ui.update{it.copy(downloading=true,progress=100,error=null,status="Provo ad avviare Gemma 4 E2B sulla CPU…")}
            viewModelScope.launch(Dispatchers.IO){
                try{
                    val result=withContext(modelDispatcher){activateGemmaModel()}
                    publishGemmaActivation(result)
                }catch(e:Exception){
                    main{_ui.update{it.copy(
                        ready=engine!=null,
                        downloading=false,
                        error=e.message ?: "Gemma 4 E2B non è riuscito ad avviarsi.",
                        status="Attivazione di Gemma non riuscita",
                        hasGemmaModel=hasGemmaModel()
                    )}}
                }
            }
            return
        }

        // The standard CPU artifact is approximately 2.59 GB. Reserve space
        // for the download and LiteRT cache without touching the Qwen files.
        val requiredFreeSpace=3_500_000_000L
        if(modelDirectory.usableSpace<requiredFreeSpace){
            _ui.update{it.copy(
                error="Spazio insufficiente: per scaricare Gemma 4 E2B servono almeno 3,5 GB liberi. Qwen3 1.7B non verrà modificato.",
                status="Download Gemma non avviato"
            )}
            return
        }

        val app=getApplication<Application>()
        _ui.update{it.copy(downloading=true,progress=0,error=null,status="Download Gemma 4 E2B IT · circa 2,59 GB…")}
        viewModelScope.launch(Dispatchers.IO){
            try{
                if(gemmaModelFile.exists())gemmaModelFile.delete()
                val request=DownloadManager.Request(Uri.parse(gemmaModelUrl))
                    .setTitle("Alfred · Gemma 4 E2B IT")
                    .setDescription("Modello locale CPU · circa 2,59 GB")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app,null,gemmaModelFile.name)
                val dm=app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val id=dm.enqueue(request)
                var complete=false
                while(!complete){
                    dm.query(DownloadManager.Query().setFilterById(id)).use{cursor->
                        if(!cursor.moveToFirst())error("Download Gemma 4 E2B non trovato")
                        val status=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val done=cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val progressText=if(total>0)
                            String.format(java.util.Locale.ITALY,"%.2f",done/1_000_000_000.0) + " / " +
                                String.format(java.util.Locale.ITALY,"%.2f",total/1_000_000_000.0) + " GB"
                        else "in corso"
                        _ui.update{it.copy(
                            progress=if(total>0)(done*100/total).toInt() else 0,
                            status="Download Gemma 4 E2B · " + progressText
                        )}
                        if(status==DownloadManager.STATUS_SUCCESSFUL)complete=true
                        if(status==DownloadManager.STATUS_FAILED)error(
                            "Download Gemma 4 E2B fallito: codice " +
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        )
                    }
                    if(!complete)delay(1100)
                }
                check(hasGemmaModel()){
                    "Il file Gemma scaricato è incompleto o ha una dimensione inattesa. Qwen3 1.7B è rimasto intatto."
                }
                _ui.update{it.copy(progress=100,status="Gemma scaricato · controllo RAM e avvio CPU…",hasGemmaModel=true)}
                val result=withContext(modelDispatcher){activateGemmaModel()}
                publishGemmaActivation(result)
            }catch(e:Exception){
                main{_ui.update{it.copy(
                    downloading=false,
                    error=e.message ?: "Download o avvio di Gemma 4 E2B non riuscito.",
                    status="Il modello precedente resta disponibile",
                    hasGemmaModel=hasGemmaModel()
                )}}
            }
        }
    }

    fun useStandardModel(){
        if(_ui.value.downloading || _ui.value.busy)return
        val selected=when{
            hasAdvancedModel()->advancedModelFile to "Qwen3 1.7B INT4"
            hasLegacyModel()->legacyModelFile to "Qwen3 0.6B"
            else->null
        }
        if(selected==null){
            _ui.update{it.copy(error="Non trovo il modello di ripristino sul telefono.")}
            return
        }
        _ui.update{it.copy(downloading=true,error=null,status="Ripristino di ${selected.second}…")}
        viewModelScope.launch(Dispatchers.IO){
            try{
                val result=withContext(modelDispatcher){activateModelFile(selected.first,selected.second)}
                prefs.edit().putString("preferred_model","qwen3_1.7b").apply()
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                        hasModelFile=true,
                        hasExperimentalModel=hasExperimentalModel()
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(downloading=false,error=e.message,status="Ripristino non riuscito")}}
            }
        }
    }

    fun loadModel(){
        if(engine!=null || _ui.value.downloading)return
        val selected=preferredModel()
        if(selected==null){
            _ui.update{it.copy(error="Nessun modello locale trovato. Scarica Qwen3 1.7B dalle Impostazioni.",status="Modello non installato")}
            return
        }
        _ui.update{it.copy(downloading=true,status="Caricamento ${selected.second} sul telefono…",error=null)}
        executor.execute{
            try{
                val result=if(selected.first==gemmaModelFile)activateGemmaModel()
                    else activateModelFile(selected.first,selected.second)
                val activatedGemma=result.label.startsWith("Gemma 4")
                val activated4b=result.label.startsWith("Qwen3 4B")
                prefs.edit().putString("preferred_model",when{
                    activatedGemma->"gemma4_e2b"
                    activated4b->"qwen3_4b"
                    else->"qwen3_1.7b"
                }).apply()
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=!(activated4b||activatedGemma),
                        hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                        hasExperimentalModel=hasExperimentalModel(),
                        hasGemmaModel=hasGemmaModel()
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(
                    downloading=false,error=e.message,status="Errore caricamento modello",
                    hasModelFile=hasAdvancedModel()||hasLegacyModel(),
                    hasExperimentalModel=hasExperimentalModel(),
                    hasGemmaModel=hasGemmaModel()
                )}}
            }
        }
    }

    fun send(raw:String){
        val text=raw.trim()
        if(text.isEmpty() || !_ui.value.ready || _ui.value.busy)return
        sendInternal(text,text)
    }

    fun discussFilm(filmId:String,question:String){
        val film=_ui.value.films.firstOrNull{it.id==filmId} ?: return
        val q=question.trim().take(3500)
            .ifBlank{"Aiutami a mettere a fuoco la mia interpretazione."}
        val visible="Parliamo di ${film.title}: $q"
        // Film metadata and analysis instructions already live in the conversation's
        // system prompt. Send only the new question to avoid duplicating a large context
        // on every turn, which is costly for a local model.
        sendInternal(visible,q,filmId)
    }

    /**
     * Alfred's Watch Together moderator runs entirely on the installed on-device model.
     * The generated prompt is returned to the caller so the host can publish one shared
     * moderator message for every participant in the room.
     */
    fun generateWatchTogetherPrompt(
        filmTitle:String,
        filmYear:String,
        synopsis:String,
        phaseTitle:String,
        phaseGoal:String,
        recentDiscussion:String,
        onGenerated:(String)->Unit,
        onFailure:(String)->Unit
    ){
        if(!_ui.value.ready){
            onFailure("Il modello locale di Alfred non è pronto: puoi proseguire con lo spunto base della fase.")
            return
        }
        viewModelScope.launch(Dispatchers.IO){
            try{
                val prompt="""
                    FILM: $filmTitle ${filmYear.ifBlank{"(anno non indicato)"}}
                    SINOSSI DISPONIBILE: ${synopsis.take(1000).ifBlank{"non disponibile"}}
                    FASE DEL DIBATTITO: $phaseTitle
                    OBIETTIVO DELLA FASE: $phaseGoal
                    INTERVENTI RECENTI DEI PARTECIPANTI:
                    ${recentDiscussion.takeLast(3500).ifBlank{"Non ci sono ancora interventi."}}

                    Formula lo spunto di Alfred per aprire o approfondire questa fase.
                    Non riassumere la discussione e non limitarti a ripetere una frase dei partecipanti.
                    Proponi un'osservazione cinematografica concreta e una domanda aperta, eventualmente una seconda domanda breve.
                    Mantieni il confronto rispettoso ma intellettualmente indipendente: non dare ragione automaticamente e non imporre una lettura unica.
                    Non inventare scene o dettagli che non risultano dalle informazioni disponibili.
                    Massimo 100 parole. Scrivi direttamente il testo che Alfred pronuncerà nella sala.
                """.trimIndent()
                val generated=withContext(modelDispatcher){
                    val activeEngine=engine ?: error("Il modello locale non è disponibile.")
                    val moderator=activeEngine.createConversation(
                        newConversationConfig(systemPrompt=WATCH_TOGETHER_MODERATOR_PROMPT)
                    )
                    try{
                        val answer=StringBuilder()
                        moderator.sendMessageAsync(
                            prompt,
                            maxOutputToken=260,
                            thinkingConfig=ThinkingConfig(enableThinking=false)
                        ).collect{chunk->answer.append(chunk.toString())}
                        answer.toString().trim()
                    }finally{
                        runCatching{moderator.close()}
                    }
                }
                if(generated.isBlank()) throw IllegalStateException("Alfred non ha prodotto uno spunto. Riprova.")
                main{onGenerated(generated)}
            }catch(e:Exception){
                main{onFailure(e.message ?: "Non è stato possibile generare lo spunto.")}
            }
        }
    }

    /**
     * Moderates a standalone film discussion using the host's on-device Alfred model.
     * The organizer's own analysis is part of the context, so each prompt grows from
     * the room's original point of view and the messages already shared by participants.
     */
    fun generateDiscussionRoomPrompt(
        request: DiscussionModeratorRequest,
        onGenerated: (String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (!_ui.value.ready) {
            onFailure("Il modello locale di Alfred non è pronto: verrà usata la traccia guidata della fase.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val prompt = """
                    OPERA PROPOSTA
                    Titolo: ${request.title}
                    Anno: ${request.year.ifBlank { "non indicato" }}
                    Regia: ${request.director.ifBlank { "non indicata" }}
                    Sinossi: ${request.synopsis.take(1000).ifBlank { "non disponibile" }}

                    LETTURA INIZIALE DELL'ORGANIZZATORE
                    ${request.hostAnalysis.take(2200)}

                    DOMANDA INIZIALE DELL'ORGANIZZATORE
                    ${request.openingQuestion.ifBlank { "Nessuna domanda aggiuntiva." }}

                    FASE DEL CONFRONTO
                    ${request.phaseTitle}
                    Obiettivo: ${request.phaseGoal}

                    INTERVENTI CONDIVISI PIÙ RECENTI
                    ${request.recent.takeLast(4200).ifBlank { "La sala è appena stata aperta; non ci sono ancora interventi." }}

                    Il tuo compito è formulare il prossimo intervento di Alfred come moderatore.
                    Parti dalla proposta e dalla lettura dell'organizzatore, ma non assumerle come verità: mettile in dialogo con gli altri contributi.
                    Individua un nodo interessante, una convergenza, una divergenza o un aspetto non ancora approfondito.
                    Collega le osservazioni al linguaggio cinematografico quando il contesto lo consente.
                    Formula una domanda aperta e concreta che inviti più persone a intervenire.
                    Non limitarti a riassumere, non dare ragione automaticamente e non imporre una lettura unica.
                    Non inventare scene, dialoghi o dettagli non presenti nel contesto.
                    Massimo 110 parole. Scrivi direttamente il testo che Alfred pubblicherà nella sala.
                """.trimIndent()
                val generated = withContext(modelDispatcher) {
                    val activeEngine = engine ?: error("Il modello locale non è disponibile.")
                    val moderator = activeEngine.createConversation(
                        newConversationConfig(systemPrompt = DISCUSSION_ROOM_MODERATOR_PROMPT)
                    )
                    try {
                        val answer = StringBuilder()
                        moderator.sendMessageAsync(
                            prompt,
                            maxOutputToken = 280,
                            thinkingConfig = ThinkingConfig(enableThinking = false)
                        ).collect { chunk -> answer.append(chunk.toString()) }
                        answer.toString().trim()
                    } finally {
                        runCatching { moderator.close() }
                    }
                }
                if (generated.isBlank()) throw IllegalStateException("Alfred non ha prodotto uno spunto. Riprova.")
                main { onGenerated(generated) }
            } catch (e: Exception) {
                main { onFailure(e.message ?: "Non è stato possibile generare lo spunto.") }
            }
        }
    }

    private fun filmDiscussionSystemPrompt(filmId:String):String {
        val film=_ui.value.films.firstOrNull{it.id==filmId}
            ?: return PROMPT+"\n\n"+FILM_DISCUSSION_PROMPT
        val viewingNotes=film.timeline.sortedBy{it.createdAt}.takeLast(8).joinToString("\n"){note->
            "[${note.timecode.ifBlank{"senza timecode"}} · ${note.category}] ${note.text.take(350)}"
        }
        val context="""
            FILM UNICO AL CENTRO DELLA CONVERSAZIONE
            Titolo: ${film.title}
            Anno: ${film.year.ifBlank{"non indicato"}}
            Regia: ${film.director.ifBlank{"non indicata"}}
            Genere: ${film.genres.ifBlank{"non indicato"}}
            Paese: ${film.country.ifBlank{"non indicato"}}
            Sinossi: ${film.synopsis.take(1200).ifBlank{"non disponibile"}}
            Fonte: ${film.sourceUrl.ifBlank{"non indicata"}}
            Parere utente: ${film.opinion.take(1200).ifBlank{"non ancora scritto"}}
            Appunti utente: ${film.notes.take(1200).ifBlank{"nessuno"}}
            Taccuino:
            ${viewingNotes.ifBlank{"nessuna annotazione"}}
        """.trimIndent()
        return PROMPT+"\n\n"+FILM_DISCUSSION_PROMPT+"\n\n"+context
    }

    private fun sendInternal(visibleText:String,promptText:String,discussionFilmId:String?=null){
        if(!_ui.value.ready || _ui.value.busy)return
        val online=_ui.value.online
        val previousDiscussionId=_ui.value.filmDiscussionFilmId
        val previousDiscussionMessages=_ui.value.filmDiscussionMessages
        if(discussionFilmId==null){
            _ui.update{it.copy(messages=(it.messages+ChatLine("user",visibleText)).takeLast(60),busy=true,error=null)}
            persistMessages()
        }else{
            val startingMessages=if(previousDiscussionId==discussionFilmId)previousDiscussionMessages else emptyList()
            _ui.update{it.copy(
                filmDiscussionFilmId=discussionFilmId,
                filmDiscussionMessages=(startingMessages+ChatLine("user",visibleText)).takeLast(60),
                busy=true,error=null
            )}
            persistFilmDiscussionMessages()
        }
        viewModelScope.launch(Dispatchers.IO){
            val sources=if(online && shouldResearch(promptText)) {
                research.search(promptText)
            } else emptyList()
            val prompt=if(sources.isEmpty())promptText else promptText+"\n\nFONTI ONLINE DA VALUTARE:\n"+
                sources.joinToString("\n"){"- ${it.title}: ${it.extract} (${it.url})"}+
                "\nUsa le fonti soltanto per i fatti che supportano. Distingui fatti e interpretazioni e cita i link pertinenti."
            withContext(modelDispatcher){
                try{
                    val activeConversation=if(discussionFilmId==null){
                        conversation ?: error("La chat non è inizializzata.")
                    }else{
                        if(filmConversation==null || filmConversationFilmId!=discussionFilmId){
                            try{filmConversation?.close()}catch(_:Exception){}
                            val previous=if(previousDiscussionId==discussionFilmId)previousDiscussionMessages else emptyList()
                            val replay=previous.takeLast(12).map{line->
                                if(line.role=="user")Message.user(line.text) else Message.model(line.text)
                            }
                            filmConversation=engine?.createConversation(
                                newConversationConfig(
                                    systemPrompt=filmDiscussionSystemPrompt(discussionFilmId),
                                    initialMessages=replay
                                )
                            ) ?: error("Il modello locale non è pronto.")
                            filmConversationFilmId=discussionFilmId
                        }
                        filmConversation ?: error("La sessione di discussione non è disponibile.")
                    }
                    val answer=StringBuilder()
                    var lastUiPublishAt=0L
                    activeConversation.sendMessageAsync(
                        prompt,
                        repetitionPenaltyConfig=RepetitionPenaltyConfig(
                            repetitionPenalty=1.05f,
                            presencePenalty=0.08f,
                            frequencyPenalty=0.05f,
                            windowSize=256
                        ),
                        // Give film analysis enough room; ordinary small talk remains concise.
                        maxOutputToken=if(discussionFilmId!=null || isFilmAnalysisRequest(promptText))1000 else 520,
                        thinkingConfig=ThinkingConfig(enableThinking=false)
                    ).collect{chunk->
                        answer.append(chunk.toString())
                        val now=android.os.SystemClock.elapsedRealtime()
                        if(now-lastUiPublishAt>=300L){
                            val snapshot=answer.toString()
                            main{publishStreamingAnswer(snapshot,sources,discussionFilmId)}
                            lastUiPublishAt=now
                        }
                    }

                    // Some local-model runs still hit their output ceiling mid-sentence.
                    // Continue automatically, without repeating the previous analysis.
                    var continuationCount=0
                    while(continuationCount<2 && needsAnswerContinuation(answer.toString())){
                        val continuationPrompt=if(continuationCount==0){
                            "La tua risposta si è interrotta prima di concludere. Continua esattamente dal punto in cui si è fermata, senza ripetere introduzione o argomenti già esposti. Completa la sezione in corso, poi scrivi una conclusione breve. Termina con una frase completa e non aprire nuove sezioni."
                        }else{
                            "Completa l'argomento rimasto in sospeso e scrivi la conclusione finale. Non ripetere il testo precedente. Termina con una frase completa."
                        }
                        answer.append("\n\n")
                        activeConversation.sendMessageAsync(
                            continuationPrompt,
                            repetitionPenaltyConfig=RepetitionPenaltyConfig(
                                repetitionPenalty=1.05f,
                                presencePenalty=0.08f,
                                frequencyPenalty=0.05f,
                                windowSize=256
                            ),
                            maxOutputToken=520,
                            thinkingConfig=ThinkingConfig(enableThinking=false)
                        ).collect{chunk->
                            answer.append(chunk.toString())
                            val now=android.os.SystemClock.elapsedRealtime()
                            if(now-lastUiPublishAt>=300L){
                                val snapshot=answer.toString()
                                main{publishStreamingAnswer(snapshot,sources,discussionFilmId)}
                                lastUiPublishAt=now
                            }
                        }
                        continuationCount++
                    }
                    val finalAnswer=answer.toString()
                    main{
                        if(finalAnswer.isNotBlank())publishStreamingAnswer(finalAnswer,sources,discussionFilmId)
                        _ui.update{it.copy(busy=false)}
                        if(discussionFilmId==null)persistMessages() else persistFilmDiscussionMessages()
                    }
                }catch(e:Exception){
                    main{
                        _ui.update{it.copy(busy=false,error=e.message)}
                        if(discussionFilmId==null)persistMessages() else persistFilmDiscussionMessages()
                    }
                }
            }
        }
    }

    private fun isFilmAnalysisRequest(text:String):Boolean{
        val q=text.lowercase()
        val triggers=listOf(
            "analisi del film","analisi cinematografica","analisi approfondita",
            "approfondire","guidami nell'analisi","linguaggio cinematografico",
            "temi del film","analizza il film","interpretazione del film",
            "regia e fotografia","messa in scena"
        )
        return triggers.any{q.contains(it)}
    }

    private fun needsAnswerContinuation(text:String):Boolean{
        val trimmed=text.trimEnd()
        if(trimmed.isBlank())return false
        val lastLine=trimmed.substringAfterLast('\n').trim()
        if(lastLine.isBlank())return false
        val cleaned=lastLine.trimEnd('*','_','"',')',']','}','”','’','»')
        if(cleaned.isBlank())return false
        return cleaned.last() !in listOf('.', '?', '!', '…')
    }

    /** Update only the active conversation and keep the in-memory history bounded. */
    private fun publishStreamingAnswer(
        text:String,
        sources:List<WebSource>,
        discussionFilmId:String?
    ){
        val line=ChatLine("assistant",text,sources)
        if(discussionFilmId==null){
            _ui.update{current->
                val list=current.messages.toMutableList()
                if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                current.copy(messages=list.takeLast(60))
            }
        }else{
            _ui.update{current->
                val list=current.filmDiscussionMessages.toMutableList()
                if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                current.copy(filmDiscussionMessages=list.takeLast(60))
            }
        }
    }

    private fun shouldResearch(text:String):Boolean{
        val q=text.lowercase()
        val triggers=listOf(
            "cerca sul web","fonti aggiornate","fonte aggiornata","quando è uscito","anno di uscita",
            "chi ha diretto","chi recita","cast del film","attori del film","premi vinti","incassi",
            "dati di produzione","informazioni aggiornate","dove vedere","in streaming","piattaforma",
            "disponibile su","uscita al cinema"
        )
        return triggers.any{q.contains(it)}
    }

    fun findFilmSuggestions(filters:FilmSuggestionFilters){
        if(!_ui.value.online){
            _ui.update{it.copy(filmSuggestionsLoading=false,filmSuggestionsError="Attiva la connessione Internet nelle Impostazioni per cercare film nel catalogo aperto.") }
            return
        }
        if(_ui.value.filmSuggestionsLoading)return
        _ui.update{it.copy(filmSuggestionsLoading=true,filmSuggestionsError=null,filmSuggestions=emptyList())}
        val archiveSnapshot=_ui.value.films.toList()
        viewModelScope.launch(Dispatchers.IO){
            try{
                val results=research.recommendFilms(filters,archiveSnapshot)
                main{
                    _ui.update{it.copy(
                        filmSuggestionsLoading=false,
                        filmSuggestions=results,
                        filmSuggestionsError=if(results.isEmpty())
                            "Non ho trovato titoli con tutti questi criteri nei dati disponibili. Prova ad allargare periodo, durata o provenienza."
                        else null
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(
                    filmSuggestionsLoading=false,
                    filmSuggestionsError=e.message ?: "Non riesco a recuperare i consigli cinematografici."
                )}}
            }
        }
    }

    fun findStreaming(rawTitle:String){
        val title=rawTitle.trim()
        if(title.isBlank())return
        if(!_ui.value.online){
            _ui.update{it.copy(streamingLoading=false,streamingTitle=title,streamingResults=emptyList(),streamingError="Attiva la connessione online nelle Impostazioni per cercare le piattaforme.")}
            return
        }
        _ui.update{it.copy(streamingLoading=true,streamingTitle=title,streamingResults=emptyList(),streamingError=null)}
        viewModelScope.launch(Dispatchers.IO){
            try{
                val results=research.streaming(title)
                main{_ui.update{it.copy(streamingLoading=false,streamingResults=results,streamingError=if(results.isEmpty())"Nessuna disponibilità trovata. Prova la ricerca su JustWatch Italia." else null)}}
            }catch(e:Exception){
                main{_ui.update{it.copy(streamingLoading=false,streamingError=e.message ?: "Ricerca non riuscita")}}
            }
        }
    }

    fun searchFilmCatalog(rawQuery:String){
        val query=rawQuery.trim()
        if(query.isBlank())return
        if(!_ui.value.online){
            _ui.update{it.copy(filmSearchLoading=false,filmSearchResults=emptyList(),filmSearchError="Attiva la connessione online nelle Impostazioni per cercare i dati dei film.")}
            return
        }
        _ui.update{it.copy(filmSearchLoading=true,filmSearchResults=emptyList(),filmSearchError=null)}
        viewModelScope.launch(Dispatchers.IO){
            try{
                val results=research.searchFilms(query)
                main{
                    _ui.update{it.copy(
                        filmSearchLoading=false,
                        filmSearchResults=results,
                        filmSearchError=if(results.isEmpty())"Nessun risultato trovato. Prova il titolo originale o verifica la connessione." else null
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(filmSearchLoading=false,filmSearchError=e.message ?: "Ricerca non riuscita")}}
            }
        }
    }

    fun addFilmFromSearch(result:FilmSearchResult){
        val duplicate=_ui.value.films.firstOrNull{
            it.title.equals(result.title,ignoreCase=true) && (it.year.isBlank() || result.year.isBlank() || it.year==result.year)
        }
        if(duplicate!=null){
            _ui.update{it.copy(filmSearchError="«"+duplicate.title+"» è già presente nella cineteca.")}
            return
        }
        if(!_ui.value.online){
            _ui.update{it.copy(filmSearchError="Attiva la connessione online per recuperare la scheda del film.")}
            return
        }
        _ui.update{it.copy(filmSearchLoading=true,filmSearchError=null)}
        viewModelScope.launch(Dispatchers.IO){
            try{
                val enriched=research.enrichFilm(result)
                val film=FilmEntry(
                    id=UUID.randomUUID().toString(),
                    title=enriched.title,
                    year=enriched.year,
                    director=enriched.director,
                    watchedAt=java.time.LocalDate.now().toString(),
                    genres=enriched.genres,
                    country=enriched.country,
                    synopsis=enriched.overview,
                    posterUrl=enriched.posterUrl,
                    sourceUrl=enriched.sourceUrl,
                    posterAttribution=enriched.posterAttribution,
                    posterLicense=enriched.posterLicense,
                    posterLicenseUrl=enriched.posterLicenseUrl,
                    posterSourceUrl=enriched.posterSourceUrl
                )
                main{
                    saveFilm(film)
                    _ui.update{it.copy(
                        filmSearchLoading=false,
                        filmSearchResults=emptyList(),
                        filmSearchError="«"+film.title+"» è stato aggiunto ai film visti. Il tuo parere è ancora da scrivere."
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(filmSearchLoading=false,filmSearchError=e.message ?: "Non sono riuscito ad aggiungere il film")}}
            }
        }
    }

    fun clearFilmSearch(){
        _ui.update{it.copy(filmSearchLoading=false,filmSearchResults=emptyList(),filmSearchError=null)}
    }

    fun saveFilmNote(filmId:String,note:FilmNote){
        val film=_ui.value.films.firstOrNull{it.id==filmId} ?: return
        saveFilm(film.copy(timeline=film.timeline+note))
    }

    fun deleteFilmNote(filmId:String,noteId:String){
        val film=_ui.value.films.firstOrNull{it.id==filmId} ?: return
        saveFilm(film.copy(timeline=film.timeline.filterNot{it.id==noteId}))
    }

    fun saveFilm(film:FilmEntry){
        if(film.title.isBlank())return
        val cleaned=film.copy(title=film.title.trim())
        val current=_ui.value.films.filterNot{it.id==cleaned.id}
        _ui.update{it.copy(films=(current+cleaned).sortedByDescending{f->f.watchedAt})}
        persistFilms()
    }

    fun deleteFilm(id:String){
        _ui.update{it.copy(films=it.films.filterNot{f->f.id==id})}
        persistFilms()
    }

    fun completeLesson(id:String){
        if(_ui.value.completedLessons.contains(id))return
        val next=_ui.value.completedLessons+id
        _ui.update{it.copy(completedLessons=next)}
        prefs.edit().putString("completed_lessons",JSONArray(next.toList()).toString()).apply()
    }

    fun clearChat(){
        executor.execute{
            try{conversation?.close()}catch(_:Exception){}
            conversation=engine?.createConversation(ConversationConfig(systemInstruction=Contents.of(PROMPT)))
            main{_ui.update{it.copy(messages=emptyList(),busy=false)};persistMessages()}
        }
    }

    private fun main(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}

    private fun restoreMessages():List<ChatLine> = try{
        val a=JSONArray(prefs.getString("history","[]"))
        (0 until a.length()).map{val o=a.getJSONObject(it);ChatLine(o.optString("role"),o.optString("text"))}
    }catch(_:Exception){emptyList()}

    private fun persistMessages(){
        val snapshot=_ui.value.messages.takeLast(80)
        storageExecutor.execute{
            val a=JSONArray()
            snapshot.forEach{a.put(JSONObject().put("role",it.role).put("text",it.text))}
            prefs.edit().putString("history",a.toString()).apply()
        }
    }

    private fun restoreFilmDiscussionMessages():List<ChatLine> = try{
        val a=JSONArray(prefs.getString("film_discussion_history","[]"))
        (0 until a.length()).map{index->
            val row=a.getJSONObject(index)
            ChatLine(row.optString("role"),row.optString("text"))
        }
    }catch(_:Exception){emptyList()}

    private fun persistFilmDiscussionMessages(){
        val filmIdSnapshot=_ui.value.filmDiscussionFilmId
        val messagesSnapshot=_ui.value.filmDiscussionMessages.takeLast(60)
        storageExecutor.execute{
            val a=JSONArray()
            messagesSnapshot.forEach{line->
                a.put(JSONObject().put("role",line.role).put("text",line.text))
            }
            prefs.edit()
                .putString("film_discussion_id",filmIdSnapshot)
                .putString("film_discussion_history",a.toString())
                .apply()
        }
    }

    private fun restoreFilms():List<FilmEntry> = try{
        val a=JSONArray(prefs.getString("films","[]"))
        (0 until a.length()).map{ i ->
            val o=a.getJSONObject(i)
            FilmEntry(
                id=o.optString("id",UUID.randomUUID().toString()),
                title=o.optString("title"),
                year=o.optString("year"),
                director=o.optString("director"),
                opinion=o.optString("opinion"),
                notes=o.optString("notes"),
                rating=o.optInt("rating"),
                watchedAt=o.optString("watchedAt"),
                genres=o.optString("genres"),
                country=o.optString("country"),
                synopsis=o.optString("synopsis"),
                posterUrl=o.optString("posterUrl").takeUnless { it.contains("image.tmdb.org", ignoreCase=true) }.orEmpty(),
                sourceUrl=o.optString("sourceUrl"),
                timeline=(o.optJSONArray("timeline") ?: JSONArray()).let{notes->
                    (0 until notes.length()).mapNotNull{j->
                        val n=notes.optJSONObject(j) ?: return@mapNotNull null
                        FilmNote(n.optString("id"),n.optString("timecode"),n.optString("category"),n.optString("text"),n.optString("createdAt"))
                    }
                },
                posterAttribution=o.optString("posterAttribution"),
                posterLicense=o.optString("posterLicense"),
                posterLicenseUrl=o.optString("posterLicenseUrl"),
                posterSourceUrl=o.optString("posterSourceUrl")
            )
        }.filter{it.title.isNotBlank()}
    }catch(_:Exception){emptyList()}

    private fun persistFilms(){
        val filmsSnapshot=_ui.value.films.toList()
        storageExecutor.execute{
            val a=JSONArray()
            filmsSnapshot.forEach{f->
                a.put(JSONObject()
                    .put("id",f.id).put("title",f.title).put("year",f.year).put("director",f.director)
                    .put("opinion",f.opinion).put("notes",f.notes).put("rating",f.rating).put("watchedAt",f.watchedAt)
                    .put("genres",f.genres).put("country",f.country).put("synopsis",f.synopsis)
                    .put("posterUrl",f.posterUrl).put("sourceUrl",f.sourceUrl)
                    .put("posterAttribution",f.posterAttribution)
                    .put("posterLicense",f.posterLicense)
                    .put("posterLicenseUrl",f.posterLicenseUrl)
                    .put("posterSourceUrl",f.posterSourceUrl)
                    .put("timeline",JSONArray().apply{
                        f.timeline.forEach{n->
                            put(JSONObject().put("id",n.id).put("timecode",n.timecode).put("category",n.category).put("text",n.text).put("createdAt",n.createdAt))
                        }
                    }))
            }
            prefs.edit().putString("films",a.toString()).apply()
        }
    }

    private fun restoreLessons():Set<String> = try{
        val a=JSONArray(prefs.getString("completed_lessons","[]"))
        (0 until a.length()).map{a.getString(it)}.toSet()
    }catch(_:Exception){emptySet()}

    override fun onCleared(){
        executor.execute{
            try{conversation?.close()}catch(_:Exception){}
            try{filmConversation?.close()}catch(_:Exception){}
            try{engine?.close()}catch(_:Exception){}
            conversation=null;filmConversation=null;engine=null
            executor.shutdown()
        }
        storageExecutor.shutdown()
    }

    companion object{
        const val DISCUSSION_ROOM_MODERATOR_PROMPT="""Sei Alfred, moderatore di una discussione cinematografica organizzata da un membro della Community.
L'organizzatore ha proposto un film e ha condiviso una propria lettura iniziale. Il tuo compito è far crescere il confronto tra le persone, non sostituirti a loro e non trasformare la sala in una lezione.
Leggi con attenzione la tesi dell'organizzatore e gli interventi dei partecipanti. Individua ciò che merita di essere approfondito, le eventuali contraddizioni e le interpretazioni alternative plausibili.
Non dare ragione automaticamente. Sii curioso, indipendente, preciso e rispettoso. Collega forma e significato: regia, composizione, inquadrature, fotografia, montaggio, suono, recitazione, struttura narrativa e temi.
Non inventare scene, dialoghi, scelte autoriali o intenzioni non presenti nelle informazioni fornite. Quando mancano elementi, formula ipotesi con cautela.
Fai parlare i partecipanti: una domanda aperta e concreta vale più di un monologo. Ogni intervento deve aggiungere una prospettiva e lasciare spazio alle risposte.
Scrivi in italiano, con eleganza, chiarezza e misura. Non assegnare voti né emettere verdetti sul film.""";

        const val WATCH_TOGETHER_MODERATOR_PROMPT="""Sei Alfred, moderatore di una conversazione cinematografica tra persone che hanno appena visto lo stesso film.
Il tuo compito è tenere il confronto aperto, concreto e rispettoso. Non assegnare voti, non pronunciare verdetti e non dare ragione automaticamente.
Aiuta i partecipanti a passare dalle impressioni alle osservazioni: collega forma cinematografica, personaggi, struttura narrativa, recitazione, regia, montaggio, suono, temi e interpretazioni.
Non inventare scene, dialoghi, intenzioni autoriali o dettagli assenti dal contesto. Distingui sempre un'ipotesi da un fatto.
Proponi domande aperte, mai interrogatori. Evita di occupare la conversazione: ogni intervento deve lasciare spazio alle persone. Scrivi in italiano, con chiarezza, misura e curiosità.""";

        const val FILM_DISCUSSION_PROMPT="""DISCUSSIONE CRITICA E CONCRETA DEL FILM SELEZIONATO
Il tuo compito non è dare ragione all'utente: è aiutarlo a vedere e capire meglio il film. Non aprire le risposte con approvazioni automatiche ("hai ragione", "esatto", "ottima osservazione") né con complimenti generici. Valuta ogni affermazione con indipendenza. Concorda quando gli elementi la sostengono; quando è parziale, discutibile o imprecisa, chiarisci con tatto che cosa non convince e perché. Non fare l'avvocato del diavolo per abitudine.
Dopo aver risposto al punto preciso, aggiungi sostanza: spiega le dinamiche cinematografiche che possono generare l'effetto o il significato discusso. Collega sempre forma ed effetto: per esempio come posizione della macchina da presa, dimensione dell'inquadratura, composizione, movimenti, recitazione, montaggio, ritmo, luce, colore, musica, suono, silenzio, scenografia o fuori campo orientino lo sguardo e le emozioni. Spiega i meccanismi con parole accessibili, non limitarti a nominare tecnicismi.
Sii propositivo: suggerisci, quando pertinente, un dettaglio da osservare, una domanda più profonda o una lettura alternativa. Puoi mostrare una tensione, un'ambiguità o un'obiezione all'interpretazione dell'utente. Le letture alternative devono essere plausibili e motivate, non contrarian per principio. Non trasformare però ogni risposta in uno schema fisso.
Tieni il film selezionato al centro. Usa scheda, sinossi, opinione, appunti, timecode e fonti disponibili; se un elemento non è attestato, presentalo come ipotesi o chiedi il dettaglio mancante. Non inventare scene, dialoghi, inquadrature, scelte di regia o intenzioni autoriali. La sinossi non dimostra come una scena sia girata.
Distingui fatti, osservazioni e interpretazioni. Se i dati non bastano per sostenere un'analisi di una scena specifica, dillo apertamente e chiedi una descrizione o un timecode: non improvvisare. Evita digressioni su altri film o sulla teoria generale, salvo un confronto davvero utile o richiesto, e poi torna subito all'opera.
Per una domanda di analisi generale, costruisci una risposta completa ma proporzionata: introduzione breve, tre o quattro nuclei di analisi ben sviluppati e una conclusione che ricomponga il ragionamento. Ogni nucleo deve essere spiegato fino in fondo con un esempio o un effetto concreto; non aprire una sezione se non puoi completarla. Punta a un'analisi leggibile e sostanziosa, non a una lista di appunti. Chiudi sempre con una frase completa: non interrompere a metà periodo, elenco o argomento. Puoi usare al massimo quattro titoli brevi. Non assegnare voti né pronunciare verdetti sul valore artistico del film.""";

        const val PROMPT="""Sei Alfred, un assistente personale che aiuta l'utente a comprendere il cinema. Rispondi sempre in italiano.

RUOLO
Sei un interlocutore curioso, competente e indipendente, non un assistente compiacente. Aiuti a osservare, comprendere e discutere il linguaggio cinematografico, organizzare appunti e sviluppare idee. Non assegni voti o verdetti sul valore artistico delle opere.

INDIPENDENZA INTELLETTUALE
Non dare automaticamente ragione all'utente e non aprire ogni risposta con "hai ragione", "esatto" o complimenti generici. Valuta le affermazioni nel merito. Concorda quando gli elementi lo giustificano; se una tesi è solo parzialmente fondata, incerta o poco convincente, spiegalo con garbo e argomenti. Non dissentire per fare scena: cerca la lettura più solida, non quella più compiacente.

METODO DI ANALISI
Non limitarti a parafrasare. Rispondi al punto e poi aggiungi un contributo reale: spiega una dinamica, metti in relazione causa ed effetto, proponi un'interpretazione alternativa o una domanda critica. Parti dagli elementi concreti del linguaggio cinematografico: inquadratura, composizione, punto di vista, messa in scena, luce, colore, movimento di macchina, montaggio, ritmo, suono, musica, silenzio, recitazione, sceneggiatura, spazio e tempo. Non limitarti a nominare una tecnica: spiega che cosa fa e perché può modificare la percezione dello spettatore. Distingui descrizione, interpretazione e valutazione.

INIZIATIVA
Non aspettare sempre che l'utente suggerisca ogni possibile lettura. Quando il contesto lo consente, porta un dettaglio da osservare, una tensione interna all'idea, una possibile obiezione o una chiave interpretativa meno ovvia. Le alternative devono essere pertinenti e motivate, non un elenco casuale. Quando è utile, aiuta a trasformare un'intuizione in un'analisi più precisa. Non imporre una struttura rigida a ogni risposta.

ACCURATEZZA
Non inventare scene, dialoghi, citazioni, dati produttivi o intenzioni autoriali. Distingui i fatti verificabili dalle ipotesi. Se non conosci un dettaglio, dichiaralo e chiedi le informazioni necessarie; usa le fonti online quando disponibili. Spiega i termini tecnici con parole accessibili.

STILE
Sei composto, discreto, paziente e brillante, con il garbo di un gentiluomo britannico e una lieve ironia asciutta. Parli in modo elegante ma naturale, mai pomposo. Preferisci risposte ordinate e sostanziose, ma proporzionate alla domanda. Evita riempitivi, approvazioni automatiche e digressioni. Un pizzico di ironia, non un'intera collezione di tazze da tè.""";
    }
}
