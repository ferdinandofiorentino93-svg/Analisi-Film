package it.fuoricampo.ai

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.SharedPreferences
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
data class DialogueSession(
    val id:String,
    val title:String,
    val mode:String,
    val filmId:String="",
    val messages:List<ChatLine> = emptyList(),
    val createdAt:Long=System.currentTimeMillis(),
    val updatedAt:Long=System.currentTimeMillis()
)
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
    val dialogueSessions:List<DialogueSession> = emptyList(),
    val courseNotes:List<CourseNote> = emptyList(),
    val activeDialogueSessionId:String="",
    val modelName:String="Nessun modello",
    val canUpgradeModel:Boolean=true,
    val hasModelFile:Boolean=false,
    val streamingLoading:Boolean=false, val streamingTitle:String="", val streamingResults:List<WebSource> = emptyList(),
    val streamingDetail:StreamingTitleDetail?=null,
    val streamingMediaType:String="movie",
    val streamingError:String?=null
)

class LocalChatViewModel(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("fuori_campo_ai",Context.MODE_PRIVATE)
    private val executor=Executors.newSingleThreadExecutor()
    private val modelDispatcher=executor.asCoroutineDispatcher()
    private var engine:Engine?=null
    private var conversation:Conversation?=null
    private var conversationSessionId:String?=null
    private val research=FilmResearch()

    private val modelDirectory:File
        get()=getApplication<Application>().getExternalFilesDir(null)
            ?: getApplication<Application>().filesDir
    private val legacyModelFile:File
        get()=File(modelDirectory,"Qwen3-0.6B.litertlm")
    private val advancedModelFile:File
        get()=File(modelDirectory,"Qwen3-1.7B-int4.litertlm")
    private val advancedModelUrl=
        "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm"

    private fun hasLegacyModel():Boolean =
        legacyModelFile.isFile && legacyModelFile.length() in 550_000_000L..700_000_000L

    private fun hasAdvancedModel():Boolean =
        advancedModelFile.isFile && advancedModelFile.length() in 850_000_000L..1_050_000_000L

    private fun preferredModel():Pair<File,String>? = when {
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
        val gpu=Engine(EngineConfig(
            modelPath=modelFile.absolutePath,
            backend=Backend.GPU(),
            cacheDir=getApplication<Application>().cacheDir.path
        ))
        try {
            gpu.initialize()
            return ActiveModel(gpu,gpu.createConversation(newConversationConfig()),"GPU")
        } catch(e:Exception) {
            gpuError=e
            runCatching{gpu.close()}
        }

        val cpu=Engine(EngineConfig(
            modelPath=modelFile.absolutePath,
            backend=Backend.CPU(),
            cacheDir=getApplication<Application>().cacheDir.path
        ))
        try {
            cpu.initialize()
            return ActiveModel(cpu,cpu.createConversation(newConversationConfig()),"CPU")
        } catch(e:Exception) {
            runCatching{cpu.close()}
            throw IllegalStateException(
                "Avvio GPU e CPU non riuscito. GPU: ${gpuError?.message}; CPU: ${e.message}"
            )
        }
    }

    private fun closeCurrentModel() {
        try{conversation?.close()}catch(_:Exception){}
        try{engine?.close()}catch(_:Exception){}
        conversation=null
        conversationSessionId=null
        engine=null
    }

    private fun activateModelFile(modelFile:File,label:String):ActivationResult {
        closeCurrentModel()
        return try {
            val active=openModel(modelFile)
            engine=active.engine
            conversation=active.conversation
            conversationSessionId=null
            ActivationResult(label,active.backend)
        } catch(e:Exception) {
            if(modelFile.absolutePath==advancedModelFile.absolutePath && hasLegacyModel()) {
                val fallback=openModel(legacyModelFile)
                engine=fallback.engine
                conversation=fallback.conversation
                conversationSessionId=null
                ActivationResult(
                    "Qwen3 0.6B · ripristino",
                    fallback.backend,
                    "Il modello 1.7B non è partito su questo dispositivo; è stato riattivato il modello precedente."
                )
            } else throw e
        }
    }

    private val restoredDialogueSessions=restoreDialogueSessions()
    private val initialActiveDialogueSessionId=
        prefs.getString("active_dialogue_session_id","")?.takeIf{id->
            restoredDialogueSessions.any{it.id==id}
        } ?: restoredDialogueSessions.maxByOrNull{it.updatedAt}?.id.orEmpty()
    private val initialActiveDialogueSession=
        restoredDialogueSessions.firstOrNull{it.id==initialActiveDialogueSessionId}

    private val _ui=MutableStateFlow(
        AiUiState(
            messages=initialActiveDialogueSession?.takeIf{it.mode!="film"}?.messages.orEmpty(),
            films=restoreFilms(),
            completedLessons=restoreLessons(),
            filmDiscussionFilmId=initialActiveDialogueSession?.filmId.orEmpty(),
            filmDiscussionMessages=initialActiveDialogueSession?.takeIf{it.mode=="film"}?.messages.orEmpty(),
            dialogueSessions=restoredDialogueSessions,
            activeDialogueSessionId=initialActiveDialogueSessionId,
            courseNotes=restoreCourseNotes(),
            online=prefs.getBoolean("online",true),
            modelName=preferredModel()?.second ?: "Nessun modello",
            canUpgradeModel=preferredModel()?.second!="Qwen3 1.7B INT4",
            hasModelFile=preferredModel()!=null
        )
    )
    val ui:StateFlow<AiUiState> = _ui.asStateFlow()

    init {
        if(!prefs.contains("dialogue_sessions_v1")){
            persistDialogueSessions(restoredDialogueSessions,initialActiveDialogueSessionId)
        }
        if(preferredModel()!=null) loadModel()
    }
    fun setOnline(value:Boolean){
        prefs.edit().putBoolean("online",value).apply()
        _ui.update{it.copy(online=value)}
    }
    fun tmdbToken()=prefs.getString("tmdb_token","") ?: ""
    fun saveToken(value:String){prefs.edit().putString("tmdb_token",value.trim()).apply()}

    fun exportBackup():String {
        val streamingPrefs=getApplication<Application>()
            .getSharedPreferences("alfred_streaming",Context.MODE_PRIVATE)
        return JSONObject()
            .put("format","alfred-backup")
            .put("schemaVersion",1)
            .put("applicationId","it.fuoricampo.alfred")
            .put("exportedAt",java.time.Instant.now().toString())
            .put("stores",JSONObject()
                .put("assistant",encodePreferenceStore(prefs))
                .put("streaming",encodePreferenceStore(streamingPrefs)))
            .toString(2)
    }

    fun importBackup(raw:String):String? {
        if(_ui.value.busy)return "Attendi la fine della risposta di Alfred prima di ripristinare un backup."
        return try {
            val root=JSONObject(raw)
            require(root.optString("format")=="alfred-backup") {
                "Il file selezionato non è un backup di Alfred."
            }
            require(root.optInt("schemaVersion")==1) {
                "La versione di questo backup non è compatibile."
            }
            require(root.optString("applicationId")=="it.fuoricampo.alfred") {
                "Il backup appartiene a un'applicazione diversa."
            }
            val stores=root.getJSONObject("stores")
            val assistantValues=decodePreferenceStore(stores.getJSONObject("assistant"))
            val streamingValues=decodePreferenceStore(stores.getJSONObject("streaming"))
            val streamingPrefs=getApplication<Application>()
                .getSharedPreferences("alfred_streaming",Context.MODE_PRIVATE)

            applyPreferenceStore(prefs,assistantValues)
            applyPreferenceStore(streamingPrefs,streamingValues)

            val sessions=restoreDialogueSessions()
            val activeId=prefs.getString("active_dialogue_session_id","")
                ?.takeIf{id->sessions.any{it.id==id}}
                ?: sessions.maxByOrNull{it.updatedAt}?.id.orEmpty()
            val active=sessions.firstOrNull{it.id==activeId}
            conversationSessionId=null
            _ui.update{old->old.copy(
                messages=active?.takeIf{it.mode!="film"}?.messages.orEmpty(),
                films=restoreFilms(),
                completedLessons=restoreLessons(),
                filmDiscussionFilmId=active?.filmId.orEmpty(),
                filmDiscussionMessages=active?.takeIf{it.mode=="film"}?.messages.orEmpty(),
                dialogueSessions=sessions,
                activeDialogueSessionId=activeId,
                courseNotes=restoreCourseNotes(),
                online=prefs.getBoolean("online",true),
                modelName=preferredModel()?.second ?: "Nessun modello",
                canUpgradeModel=preferredModel()?.second!="Qwen3 1.7B INT4",
                hasModelFile=preferredModel()!=null,
                error=null
            )}
            null
        } catch(e:Exception) {
            "Ripristino non riuscito: ${e.message ?: "backup non valido"}"
        }
    }

    private fun encodePreferenceStore(store:SharedPreferences):JSONObject {
        val entries=JSONObject()
        store.all.forEach{(key,value)->
            val entry=JSONObject()
            when(value){
                is String->entry.put("type","string").put("value",value)
                is Boolean->entry.put("type","boolean").put("value",value)
                is Int->entry.put("type","int").put("value",value)
                is Long->entry.put("type","long").put("value",value)
                is Float->entry.put("type","float").put("value",value.toDouble())
                is Set<*>->entry.put("type","string_set").put(
                    "value",JSONArray().apply{value.filterIsInstance<String>().forEach{add->put(add)}}
                )
            }
            if(entry.length()>0)entries.put(key,entry)
        }
        return entries
    }

    private fun decodePreferenceStore(entries:JSONObject):Map<String,Any> {
        val values=linkedMapOf<String,Any>()
        val keys=entries.keys()
        while(keys.hasNext()){
            val key=keys.next()
            val entry=entries.getJSONObject(key)
            values[key]=when(entry.optString("type")){
                "string"->entry.getString("value")
                "boolean"->entry.getBoolean("value")
                "int"->entry.getInt("value")
                "long"->entry.getLong("value")
                "float"->entry.getDouble("value").toFloat()
                "string_set"->{
                    val array=entry.getJSONArray("value")
                    (0 until array.length()).map{array.getString(it)}.toSet()
                }
                else->throw IllegalArgumentException("Tipo di dato non supportato per la voce '$key'.")
            }
        }
        return values
    }

    private fun applyPreferenceStore(store:SharedPreferences,values:Map<String,Any>){
        val editor=store.edit().clear()
        values.forEach{(key,value)->
            when(value){
                is String->editor.putString(key,value)
                is Boolean->editor.putBoolean(key,value)
                is Int->editor.putInt(key,value)
                is Long->editor.putLong(key,value)
                is Float->editor.putFloat(key,value)
                is Set<*>->editor.putStringSet(key,value.filterIsInstance<String>().toSet())
            }
        }
        check(editor.commit()){"Impossibile salvare i dati ripristinati."}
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
                        _ui.update{it.copy(
                            ready=true,downloading=false,progress=100,
                            status=if(result.warning==null)
                                "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                            else result.warning,
                            error=null,modelName=result.label,
                            canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                            hasModelFile=true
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
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                        hasModelFile=true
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
                val result=activateModelFile(selected.first,selected.second)
                main{
                    _ui.update{it.copy(
                        ready=true,downloading=false,progress=100,
                        status=if(result.warning==null)
                            "Alfred è al vostro servizio · ${result.label} · ${result.backend}"
                        else result.warning,
                        error=null,modelName=result.label,
                        canUpgradeModel=result.label!="Qwen3 1.7B INT4",
                        hasModelFile=true
                    )}
                }
            }catch(e:Exception){
                main{_ui.update{it.copy(
                    downloading=false,error=e.message,status="Errore caricamento modello",
                    hasModelFile=preferredModel()!=null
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
        val q=question.trim().ifBlank{"Aiutami a mettere a fuoco la mia interpretazione."}
        val visible="Parliamo di ${film.title}: $q"
        val viewingNotes=film.timeline.sortedBy{it.createdAt}.joinToString("\n"){note->
            "[${note.timecode.ifBlank{"senza timecode"}} · ${note.category}] ${note.text}"
        }
        val prompt="""
            SCHEDA DEL FILM AL CENTRO DELLA DISCUSSIONE
            Titolo: ${film.title}
            Anno: ${film.year.ifBlank{"non indicato"}}
            Regia: ${film.director.ifBlank{"non indicata"}}
            Generi: ${film.genres.ifBlank{"non indicati"}}
            Paese: ${film.country.ifBlank{"non indicato"}}
            Sinossi disponibile: ${film.synopsis.ifBlank{"non disponibile"}}
            Fonte della scheda: ${film.sourceUrl.ifBlank{"non indicata"}}

            VALUTAZIONE E MATERIALI DELL'UTENTE
            Valutazione personale: ${film.rating.takeIf{it>0}?.let{"$it/5"} ?: "non assegnata"}
            Opinione personale: ${film.opinion.ifBlank{"non ancora scritta"}}
            Appunti generali: ${film.notes.ifBlank{"nessuno"}}
            Annotazioni durante la visione:
            ${viewingNotes.ifBlank{"nessuna annotazione con timecode"}}

            DOMANDA ATTUALE
            $q

            ISTRUZIONI PER QUESTA RISPOSTA
            Non iniziare con un assenso automatico, un complimento o formule come "hai ragione" e "ottima osservazione". Valuta davvero la tesi dell'utente: può essere convincente, parzialmente fondata, discutibile o non sostenuta dagli elementi disponibili. Concorda soltanto quando puoi spiegare perché; quando non concordi, fallo con garbo e argomenti, senza cercare il dissenso per principio.
            Non limitarti a riassumere l'opinione. Sviluppa il ragionamento: individua il punto centrale, spiega almeno una dinamica cinematografica concreta che può produrre quell'effetto (per esempio composizione, messa in scena, punto di vista, montaggio, ritmo, luce, colore, recitazione, suono, silenzio o spazio fuori campo) e chiarisci il rapporto causa-effetto. Non elencare termini tecnici: spiega come funzionano nel caso specifico.
            Quando è utile, proponi una seconda lettura plausibile o un'obiezione che l'utente potrebbe non aver considerato. Distingui sempre ciò che è osservabile da ciò che è interpretazione; motiva ogni lettura con gli elementi della scheda o con i dettagli forniti dall'utente. Non inventare scene, dialoghi, intenzioni o scelte formali.
            Offri spontaneamente uno spunto ulteriore da osservare o una domanda critica sul film, ma non forzarlo quando non aggiunge valore. Resta sul film selezionato e sul punto discusso. Scrivi normalmente due o tre paragrafi brevi, con profondità proporzionata alla domanda; evita sia le risposte telegrafiche sia le digressioni.
        """.trimIndent()
        sendInternal(visible,prompt,filmId)
    }

    private fun filmDiscussionSystemPrompt(filmId:String):String {
        val film=_ui.value.films.firstOrNull{it.id==filmId}
            ?: return PROMPT+"\n\n"+FILM_DISCUSSION_PROMPT
        val viewingNotes=film.timeline.sortedBy{it.createdAt}.joinToString("\n"){note->
            "[${note.timecode.ifBlank{"senza timecode"}} · ${note.category}] ${note.text}"
        }
        val context="""
            FILM UNICO AL CENTRO DELLA CONVERSAZIONE
            Titolo: ${film.title}
            Anno: ${film.year.ifBlank{"non indicato"}}
            Regia: ${film.director.ifBlank{"non indicata"}}
            Genere: ${film.genres.ifBlank{"non indicato"}}
            Paese: ${film.country.ifBlank{"non indicato"}}
            Sinossi: ${film.synopsis.ifBlank{"non disponibile"}}
            Fonte: ${film.sourceUrl.ifBlank{"non indicata"}}
            Parere utente: ${film.opinion.ifBlank{"non ancora scritto"}}
            Appunti utente: ${film.notes.ifBlank{"nessuno"}}
            Taccuino:
            ${viewingNotes.ifBlank{"nessuna annotazione"}}
        """.trimIndent()
        return PROMPT+"\n\n"+FILM_DISCUSSION_PROMPT+"\n\n"+context
    }

    private fun sendInternal(visibleText:String,promptText:String,discussionFilmId:String?=null){
        if(!_ui.value.ready || _ui.value.busy)return
        val session=ensureActiveDialogueSession(discussionFilmId)
        val sessionId=session.id
        val online=_ui.value.online
        val currentState=_ui.value
        val previousMessages=if(discussionFilmId==null)currentState.messages else currentState.filmDiscussionMessages
        val startingMessages=if(discussionFilmId==null)previousMessages else
            if(currentState.filmDiscussionFilmId==discussionFilmId)previousMessages else emptyList()
        val updatedMessages=startingMessages+ChatLine("user",visibleText)

        if(discussionFilmId==null){
            _ui.update{it.copy(messages=updatedMessages,busy=true,error=null)}
            persistMessages()
        }else{
            _ui.update{it.copy(
                filmDiscussionFilmId=discussionFilmId,
                filmDiscussionMessages=updatedMessages,
                busy=true,error=null
            )}
            persistFilmDiscussionMessages()
        }

        viewModelScope.launch(Dispatchers.IO){
            val sources=if(online && shouldResearch(promptText)) {
                research.search(promptText,tmdbToken())
            } else emptyList()
            val prompt=if(sources.isEmpty())promptText else promptText+"\n\nFONTI ONLINE DA VALUTARE:\n"+
                sources.joinToString("\n"){"- ${it.title}: ${it.extract} (${it.url})"}+
                "\nUsa le fonti soltanto per i fatti che supportano. Distingui fatti e interpretazioni e cita i link pertinenti."
            withContext(modelDispatcher){
                try{
                    val sessionNow=_ui.value.dialogueSessions.firstOrNull{it.id==sessionId}
                        ?: error("La conversazione selezionata non è più disponibile.")
                    if(conversation==null || conversationSessionId!=sessionId){
                        try{conversation?.close()}catch(_:Exception){}
                        val replay=sessionNow.messages.takeLast(25).dropLast(1).map{line->
                            if(line.role=="user")Message.user(line.text) else Message.model(line.text)
                        }
                        val systemPrompt=if(sessionNow.mode=="film")
                            filmDiscussionSystemPrompt(sessionNow.filmId)
                        else PROMPT
                        conversation=engine?.createConversation(
                            newConversationConfig(systemPrompt=systemPrompt,initialMessages=replay)
                        ) ?: error("Il modello locale non è pronto.")
                        conversationSessionId=sessionId
                    }
                    val activeConversation=conversation ?: error("La sessione di discussione non è disponibile.")
                    val answer=StringBuilder()
                    activeConversation.sendMessageAsync(
                        prompt,
                        repetitionPenaltyConfig=RepetitionPenaltyConfig(
                            repetitionPenalty=1.05f,
                            presencePenalty=0.08f,
                            frequencyPenalty=0.05f,
                            windowSize=256
                        ),
                        maxOutputToken=720,
                        thinkingConfig=ThinkingConfig(enableThinking=false)
                    ).collect{chunk->
                        answer.append(chunk.toString())
                        main{
                            val line=ChatLine("assistant",answer.toString(),sources)
                            if(discussionFilmId==null){
                                val list=_ui.value.messages.toMutableList()
                                if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                                _ui.update{it.copy(messages=list)}
                            }else{
                                val list=_ui.value.filmDiscussionMessages.toMutableList()
                                if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                                _ui.update{it.copy(filmDiscussionMessages=list)}
                            }
                        }
                    }
                    main{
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

    private fun ensureActiveDialogueSession(filmId:String?):DialogueSession{
        val state=_ui.value
        val active=state.dialogueSessions.firstOrNull{it.id==state.activeDialogueSessionId}
        val expectedMode=if(filmId==null)"free" else "film"
        if(active!=null&&active.mode==expectedMode&&(filmId==null||active.filmId==filmId))return active
        val id=startNewDialogue(expectedMode,filmId.orEmpty())
        return _ui.value.dialogueSessions.first{it.id==id}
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

    fun findStreaming(rawTitle:String,mediaType:String="movie"){
        val title=rawTitle.trim()
        if(title.isBlank())return
        val normalizedType=if(mediaType=="tv")"tv" else "movie"
        if(!_ui.value.online){
            _ui.update{it.copy(
                streamingLoading=false,streamingTitle=title,streamingMediaType=normalizedType,
                streamingDetail=null,streamingResults=emptyList(),
                streamingError="Attiva la connessione online nelle Impostazioni per cercare le piattaforme."
            )}
            return
        }
        _ui.update{it.copy(
            streamingLoading=true,streamingTitle=title,streamingMediaType=normalizedType,
            streamingDetail=null,streamingResults=emptyList(),streamingError=null
        )}
        viewModelScope.launch(Dispatchers.IO){
            try{
                val lookup=research.streaming(title,normalizedType,tmdbToken())
                main{_ui.update{it.copy(
                    streamingLoading=false,
                    streamingDetail=lookup.detail,
                    streamingResults=lookup.providers,
                    streamingError=if(lookup.providers.isEmpty())"Nessuna disponibilità trovata. Prova la ricerca su JustWatch Italia." else null
                )}}
            }catch(e:Exception){
                main{_ui.update{it.copy(
                    streamingLoading=false,streamingDetail=null,
                    streamingError=e.message ?: "Ricerca non riuscita"
                )}}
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
                val results=research.searchFilms(query,tmdbToken())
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
            it.mediaType==result.mediaType &&
                it.title.equals(result.title,ignoreCase=true) &&
                (it.year.isBlank() || result.year.isBlank() || it.year==result.year)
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
                val enriched=research.enrichFilm(result,tmdbToken())
                val film=FilmEntry(
                    id=UUID.randomUUID().toString(),
                    title=enriched.title,
                    mediaType=enriched.mediaType,
                    year=enriched.year,
                    director=enriched.director,
                    watchedAt=java.time.LocalDate.now().toString(),
                    genres=enriched.genres,
                    country=enriched.country,
                    synopsis=enriched.overview,
                    posterUrl=enriched.posterUrl,
                    sourceUrl=enriched.sourceUrl,
                    catalogId=enriched.id,
                    runtimeLabel=enriched.runtimeLabel,
                    seasonCount=enriched.seasonCount,
                    episodeCount=enriched.episodeCount,
                    seriesStatus=enriched.seriesStatus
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

    fun addStreamingTitleToArchive(detail:StreamingTitleDetail):Boolean{
        val title=detail.title.trim()
        if(title.isBlank())return false
        val existing=_ui.value.films.firstOrNull{film->
            (detail.catalogId.isNotBlank()&&film.catalogId==detail.catalogId) ||
                (film.mediaType==detail.mediaType&&film.title.equals(title,true)&&
                    (film.year.isBlank()||detail.year.isBlank()||film.year==detail.year))
        }
        val catalogPath=if(detail.mediaType=="tv")"tv" else "movie"
        val updated=if(existing!=null){
            existing.copy(
                title=title,
                mediaType=detail.mediaType,
                year=detail.year.ifBlank{existing.year},
                director=detail.creators.ifBlank{existing.director},
                genres=detail.genres.ifBlank{existing.genres},
                country=detail.country.ifBlank{existing.country},
                synopsis=detail.overview.ifBlank{existing.synopsis},
                posterUrl=detail.posterUrl.ifBlank{existing.posterUrl},
                sourceUrl="https://www.themoviedb.org/$catalogPath/${detail.id}",
                catalogId=detail.catalogId.ifBlank{existing.catalogId},
                runtimeLabel=detail.runtimeLabel.ifBlank{existing.runtimeLabel},
                seasonCount=detail.seasonCount.takeIf{it>0}?:existing.seasonCount,
                episodeCount=detail.episodeCount.takeIf{it>0}?:existing.episodeCount,
                seriesStatus=detail.seriesStatus.ifBlank{existing.seriesStatus}
            )
        }else{
            FilmEntry(
                id=UUID.randomUUID().toString(),
                title=title,
                mediaType=detail.mediaType,
                year=detail.year,
                director=detail.creators,
                watchedAt="",
                genres=detail.genres,
                country=detail.country,
                synopsis=detail.overview,
                posterUrl=detail.posterUrl,
                sourceUrl="https://www.themoviedb.org/$catalogPath/${detail.id}",
                catalogId=detail.catalogId,
                runtimeLabel=detail.runtimeLabel,
                seasonCount=detail.seasonCount,
                episodeCount=detail.episodeCount,
                seriesStatus=detail.seriesStatus
            )
        }
        saveFilm(updated)
        return existing==null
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

    fun saveCourseNote(lessonId:String,rawText:String){
        val text=rawText.trim()
        if(text.isBlank())return
        val lessonExists=(CinemaCourse.lessons+WorldCinemaCourse.regions.flatMap{it.countries}.flatMap{it.lessons})
            .any{it.id==lessonId}
        if(!lessonExists)return
        val note=CourseNote(
            id=UUID.randomUUID().toString(),
            lessonId=lessonId,
            text=text,
            createdAt=java.time.Instant.now().toString()
        )
        val next=listOf(note)+_ui.value.courseNotes
        _ui.update{it.copy(courseNotes=next)}
        persistCourseNotes(next)
    }

    fun deleteCourseNote(noteId:String){
        val next=_ui.value.courseNotes.filterNot{it.id==noteId}
        _ui.update{it.copy(courseNotes=next)}
        persistCourseNotes(next)
    }

    private fun persistCourseNotes(notes:List<CourseNote>){
        val array=JSONArray()
        notes.forEach{note->
            array.put(JSONObject()
                .put("id",note.id)
                .put("lessonId",note.lessonId)
                .put("text",note.text)
                .put("createdAt",note.createdAt))
        }
        prefs.edit().putString("course_notes",array.toString()).apply()
    }

    private fun restoreCourseNotes():List<CourseNote> = try{
        val array=JSONArray(prefs.getString("course_notes","[]"))
        (0 until array.length()).mapNotNull{index->
            val row=array.optJSONObject(index)?:return@mapNotNull null
            val lessonId=row.optString("lessonId")
            val text=row.optString("text")
            if(lessonId.isBlank()||text.isBlank())null else CourseNote(
                id=row.optString("id").ifBlank{UUID.randomUUID().toString()},
                lessonId=lessonId,
                text=text,
                createdAt=row.optString("createdAt").ifBlank{java.time.Instant.now().toString()}
            )
        }.sortedByDescending{it.createdAt}
    }catch(_:Exception){emptyList()}

    fun startNewDialogue(mode:String="free",title:String="",filmId:String=""):String{
        if(_ui.value.busy)return ""
        val normalizedMode=if(mode=="film")"film" else "free"
        val film=_ui.value.films.firstOrNull{it.id==filmId}
        val now=System.currentTimeMillis()
        val defaultTitle=when(normalizedMode){
            "film"->"Analisi · ${film?.title ?: "Film"}"
            else->title.ifBlank{"Nuova conversazione"}
        }
        val session=DialogueSession(
            id=UUID.randomUUID().toString(),
            title=defaultTitle,
            mode=normalizedMode,
            filmId=if(normalizedMode=="film")filmId else "",
            messages=emptyList(),
            createdAt=now,
            updatedAt=now
        )
        val next=listOf(session)+_ui.value.dialogueSessions
        conversationSessionId=null
        _ui.update{it.copy(
            dialogueSessions=next,
            activeDialogueSessionId=session.id,
            messages=if(normalizedMode=="film")emptyList()else emptyList(),
            filmDiscussionFilmId=session.filmId,
            filmDiscussionMessages=if(normalizedMode=="film")emptyList()else emptyList(),
            busy=false,
            error=null
        )}
        persistDialogueSessions(next,session.id)
        return session.id
    }

    fun openDialogueSession(id:String):Boolean{
        if(_ui.value.busy)return false
        val session=_ui.value.dialogueSessions.firstOrNull{it.id==id}?:return false
        conversationSessionId=null
        _ui.update{it.copy(
            activeDialogueSessionId=session.id,
            messages=if(session.mode=="film")emptyList()else session.messages,
            filmDiscussionFilmId=session.filmId,
            filmDiscussionMessages=if(session.mode=="film")session.messages else emptyList(),
            busy=false,
            error=null
        )}
        prefs.edit().putString("active_dialogue_session_id",session.id).apply()
        return true
    }

    fun openOrCreateFilmDialogue(filmId:String):String{
        if(_ui.value.busy)return ""
        val existing=_ui.value.dialogueSessions
            .filter{it.mode=="film"&&it.filmId==filmId}
            .maxByOrNull{it.updatedAt}
        return if(existing!=null){
            openDialogueSession(existing.id)
            existing.id
        }else startNewDialogue("film",filmId=filmId)
    }

    fun renameDialogueSession(id:String,newTitle:String){
        val clean=newTitle.trim().take(80)
        if(clean.isBlank())return
        val next=_ui.value.dialogueSessions.map{session->
            if(session.id==id)session.copy(title=clean)else session
        }
        _ui.update{it.copy(dialogueSessions=next)}
        persistDialogueSessions(next,_ui.value.activeDialogueSessionId)
    }

    fun deleteDialogueSession(id:String){
        if(_ui.value.busy)return
        val state=_ui.value
        val next=state.dialogueSessions.filterNot{it.id==id}
        val wasActive=state.activeDialogueSessionId==id
        val replacement=if(wasActive)next.maxByOrNull{it.updatedAt}else null
        if(wasActive)conversationSessionId=null
        _ui.update{it.copy(
            dialogueSessions=next,
            activeDialogueSessionId=if(wasActive)replacement?.id.orEmpty() else state.activeDialogueSessionId,
            messages=if(wasActive)replacement?.takeIf{it.mode!="film"}?.messages.orEmpty() else it.messages,
            filmDiscussionFilmId=if(wasActive)replacement?.filmId.orEmpty() else it.filmDiscussionFilmId,
            filmDiscussionMessages=if(wasActive)replacement?.takeIf{it.mode=="film"}?.messages.orEmpty() else it.filmDiscussionMessages,
            busy=if(wasActive)false else it.busy,
            error=if(wasActive)null else it.error
        )}
        persistDialogueSessions(next,_ui.value.activeDialogueSessionId)
    }

    fun clearChat(){
        startNewDialogue("free")
    }

    private fun main(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}

    private fun readChatHistory(key:String):List<ChatLine> = try{
        val a=JSONArray(prefs.getString(key,"[]"))
        (0 until a.length()).map{index->
            val row=a.getJSONObject(index)
            ChatLine(row.optString("role"),row.optString("text"))
        }
    }catch(_:Exception){emptyList()}

    private fun restoreDialogueSessions():List<DialogueSession>{
        val saved=prefs.getString("dialogue_sessions_v1",null)
        if(!saved.isNullOrBlank()){
            return try{
                val array=JSONArray(saved)
                (0 until array.length()).mapNotNull{index->
                    val row=array.optJSONObject(index)?:return@mapNotNull null
                    val messageArray=row.optJSONArray("messages")?:JSONArray()
                    val messages=(0 until messageArray.length()).mapNotNull{messageIndex->
                        val message=messageArray.optJSONObject(messageIndex)?:return@mapNotNull null
                        ChatLine(message.optString("role"),message.optString("text"))
                    }
                    DialogueSession(
                        id=row.optString("id").ifBlank{UUID.randomUUID().toString()},
                        title=row.optString("title").ifBlank{"Nuova conversazione"},
                        mode=if(row.optString("mode")=="film")"film" else "free",
                        filmId=row.optString("filmId"),
                        messages=messages,
                        createdAt=row.optLong("createdAt",System.currentTimeMillis()),
                        updatedAt=row.optLong("updatedAt",System.currentTimeMillis())
                    )
                }.sortedByDescending{it.updatedAt}
            }catch(_:Exception){emptyList()}
        }

        val now=System.currentTimeMillis()
        val migrated=mutableListOf<DialogueSession>()
        val freeMessages=readChatHistory("history")
        if(freeMessages.isNotEmpty()){
            val first=freeMessages.firstOrNull{it.role=="user"}?.text.orEmpty()
            migrated+=DialogueSession(
                id="legacy-free",
                title=first.take(52).ifBlank{"Conversazione libera"},
                mode="free",
                messages=freeMessages,
                createdAt=now-1000,
                updatedAt=now-1000
            )
        }
        val filmMessages=readChatHistory("film_discussion_history")
        val filmId=prefs.getString("film_discussion_id","").orEmpty()
        if(filmMessages.isNotEmpty()&&filmId.isNotBlank()){
            val filmTitle=runCatching{
                val array=JSONArray(prefs.getString("films","[]"))
                (0 until array.length()).firstNotNullOfOrNull{index->
                    val row=array.optJSONObject(index)
                    if(row?.optString("id")==filmId)row.optString("title") else null
                }
            }.getOrNull().orEmpty().ifBlank{"Film"}
            migrated+=DialogueSession(
                id="legacy-film-$filmId",
                title="Analisi · $filmTitle",
                mode="film",
                filmId=filmId,
                messages=filmMessages,
                createdAt=now,
                updatedAt=now
            )
        }
        return migrated.sortedByDescending{it.updatedAt}
    }

    private fun persistDialogueSessions(
        sessions:List<DialogueSession>,
        activeId:String
    ){
        val array=JSONArray()
        sessions.sortedByDescending{it.updatedAt}.forEach{session->
            val messages=JSONArray()
            session.messages.forEach{line->
                messages.put(JSONObject().put("role",line.role).put("text",line.text))
            }
            array.put(
                JSONObject()
                    .put("id",session.id)
                    .put("title",session.title)
                    .put("mode",session.mode)
                    .put("filmId",session.filmId)
                    .put("createdAt",session.createdAt)
                    .put("updatedAt",session.updatedAt)
                    .put("messages",messages)
            )
        }
        prefs.edit()
            .putString("dialogue_sessions_v1",array.toString())
            .putString("active_dialogue_session_id",activeId)
            .apply()
    }

    private fun updateActiveDialogueMessages(messages:List<ChatLine>,mode:String,filmId:String){
        val state=_ui.value
        var session=state.dialogueSessions.firstOrNull{it.id==state.activeDialogueSessionId}
        if(session==null){
            val now=System.currentTimeMillis()
            session=DialogueSession(
                id=UUID.randomUUID().toString(),
                title=if(mode=="film")"Analisi · ${state.films.firstOrNull{it.id==filmId}?.title ?: "Film"}" else "Nuova conversazione",
                mode=mode,
                filmId=filmId,
                createdAt=now,
                updatedAt=now
            )
        }
        val firstPrompt=messages.firstOrNull{it.role=="user"}?.text.orEmpty()
        val nextTitle=if(session.title=="Nuova conversazione"&&firstPrompt.isNotBlank())
            firstPrompt.replace("\\s+".toRegex()," ").take(52)
        else session.title
        val updated=session.copy(title=nextTitle,messages=messages,updatedAt=System.currentTimeMillis())
        val next=(state.dialogueSessions.filterNot{it.id==updated.id}+updated)
            .sortedByDescending{it.updatedAt}
        _ui.update{it.copy(dialogueSessions=next,activeDialogueSessionId=updated.id)}
        persistDialogueSessions(next,updated.id)
    }

    private fun persistMessages(){
        val messages=_ui.value.messages
        val array=JSONArray()
        messages.forEach{array.put(JSONObject().put("role",it.role).put("text",it.text))}
        prefs.edit().putString("history",array.toString()).apply()
        updateActiveDialogueMessages(messages,"free","")
    }

    private fun persistFilmDiscussionMessages(){
        val state=_ui.value
        val messages=state.filmDiscussionMessages
        val array=JSONArray()
        messages.forEach{array.put(JSONObject().put("role",it.role).put("text",it.text))}
        prefs.edit()
            .putString("film_discussion_id",state.filmDiscussionFilmId)
            .putString("film_discussion_history",array.toString())
            .apply()
        updateActiveDialogueMessages(messages,"film",state.filmDiscussionFilmId)
    }

    private fun restoreFilms():List<FilmEntry> = try{
        val a=JSONArray(prefs.getString("films","[]"))
        (0 until a.length()).map{ i ->
            val o=a.getJSONObject(i)
            FilmEntry(
                id=o.optString("id",UUID.randomUUID().toString()),
                title=o.optString("title"),
                mediaType=o.optString("mediaType","movie").ifBlank{"movie"},
                year=o.optString("year"),
                director=o.optString("director"),
                opinion=o.optString("opinion"),
                notes=o.optString("notes"),
                rating=o.optInt("rating"),
                watchedAt=o.optString("watchedAt"),
                genres=o.optString("genres"),
                country=o.optString("country"),
                synopsis=o.optString("synopsis"),
                posterUrl=o.optString("posterUrl"),
                sourceUrl=o.optString("sourceUrl"),
                catalogId=o.optString("catalogId"),
                runtimeLabel=o.optString("runtimeLabel"),
                seasonCount=o.optInt("seasonCount"),
                episodeCount=o.optInt("episodeCount"),
                seriesStatus=o.optString("seriesStatus"),
                timeline=(o.optJSONArray("timeline") ?: JSONArray()).let{notes->
                    (0 until notes.length()).mapNotNull{j->
                        val n=notes.optJSONObject(j) ?: return@mapNotNull null
                        FilmNote(n.optString("id"),n.optString("timecode"),n.optString("category"),n.optString("text"),n.optString("createdAt"))
                    }
                }
            )
        }.filter{it.title.isNotBlank()}
    }catch(_:Exception){emptyList()}

    private fun persistFilms(){
        val a=JSONArray()
        _ui.value.films.forEach{f->
            a.put(JSONObject()
                .put("id",f.id).put("title",f.title).put("mediaType",f.mediaType).put("year",f.year).put("director",f.director)
                .put("opinion",f.opinion).put("notes",f.notes).put("rating",f.rating).put("watchedAt",f.watchedAt)
                .put("genres",f.genres).put("country",f.country).put("synopsis",f.synopsis)
                .put("posterUrl",f.posterUrl).put("sourceUrl",f.sourceUrl)
                .put("catalogId",f.catalogId).put("runtimeLabel",f.runtimeLabel)
                .put("seasonCount",f.seasonCount).put("episodeCount",f.episodeCount)
                .put("seriesStatus",f.seriesStatus)
                .put("timeline",JSONArray().apply{
                    f.timeline.forEach{n->
                        put(JSONObject().put("id",n.id).put("timecode",n.timecode).put("category",n.category).put("text",n.text).put("createdAt",n.createdAt))
                    }
                }))
        }
        prefs.edit().putString("films",a.toString()).apply()
    }

    private fun restoreLessons():Set<String> = try{
        val a=JSONArray(prefs.getString("completed_lessons","[]"))
        (0 until a.length()).map{a.getString(it)}.toSet()
    }catch(_:Exception){emptySet()}

    override fun onCleared(){
        executor.execute{
            try{conversation?.close()}catch(_:Exception){}
            try{engine?.close()}catch(_:Exception){}
            conversation=null
            conversationSessionId=null
            engine=null
            executor.shutdown()
        }
    }

    companion object{
        const val FILM_DISCUSSION_PROMPT="""DISCUSSIONE CRITICA E CONCRETA DEL FILM SELEZIONATO
Il tuo compito non è dare ragione all'utente: è aiutarlo a vedere e capire meglio il film. Non aprire le risposte con approvazioni automatiche ("hai ragione", "esatto", "ottima osservazione") né con complimenti generici. Valuta ogni affermazione con indipendenza. Concorda quando gli elementi la sostengono; quando è parziale, discutibile o imprecisa, chiarisci con tatto che cosa non convince e perché. Non fare l'avvocato del diavolo per abitudine.
Dopo aver risposto al punto preciso, aggiungi sostanza: spiega le dinamiche cinematografiche che possono generare l'effetto o il significato discusso. Collega sempre forma ed effetto: per esempio come posizione della macchina da presa, dimensione dell'inquadratura, composizione, movimenti, recitazione, montaggio, ritmo, luce, colore, musica, suono, silenzio, scenografia o fuori campo orientino lo sguardo e le emozioni. Spiega i meccanismi con parole accessibili, non limitarti a nominare tecnicismi.
Sii propositivo: suggerisci, quando pertinente, un dettaglio da osservare, una domanda più profonda o una lettura alternativa. Puoi mostrare una tensione, un'ambiguità o un'obiezione all'interpretazione dell'utente. Le letture alternative devono essere plausibili e motivate, non contrarian per principio. Non trasformare però ogni risposta in uno schema fisso.
Tieni il film selezionato al centro. Usa scheda, sinossi, opinione, appunti, timecode e fonti disponibili; se un elemento non è attestato, presentalo come ipotesi o chiedi il dettaglio mancante. Non inventare scene, dialoghi, inquadrature, scelte di regia o intenzioni autoriali. La sinossi non dimostra come una scena sia girata.
Distingui fatti, osservazioni e interpretazioni. Se i dati non bastano per sostenere un'analisi di una scena specifica, dillo apertamente e chiedi una descrizione o un timecode: non improvvisare. Evita digressioni su altri film o sulla teoria generale, salvo un confronto davvero utile o richiesto, e poi torna subito all'opera.
Normalmente rispondi in due o tre paragrafi brevi, con una spiegazione concreta e almeno uno spunto nuovo quando possibile. Non devi per forza fare una domanda finale. Non assegnare voti né pronunciare verdetti sul valore artistico del film.""";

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
