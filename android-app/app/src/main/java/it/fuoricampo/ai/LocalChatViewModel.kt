package it.fuoricampo.ai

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
    val streamingLoading:Boolean=false, val streamingTitle:String="", val streamingResults:List<WebSource> = emptyList(),
    val streamingError:String?=null
)

class LocalChatViewModel(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("fuori_campo_ai",Context.MODE_PRIVATE)
    private val executor=Executors.newSingleThreadExecutor()
    private val modelDispatcher=executor.asCoroutineDispatcher()
    private var engine:Engine?=null
    private var conversation:Conversation?=null
    private var filmConversation:Conversation?=null
    private var filmConversationFilmId:String?=null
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
            if(modelFile.absolutePath==advancedModelFile.absolutePath && hasLegacyModel()) {
                val fallback=openModel(legacyModelFile)
                engine=fallback.engine
                conversation=fallback.conversation
                ActivationResult(
                    "Qwen3 0.6B · ripristino",
                    fallback.backend,
                    "Il modello 1.7B non è partito su questo dispositivo; è stato riattivato il modello precedente."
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
            modelName=preferredModel()?.second ?: "Nessun modello",
            canUpgradeModel=preferredModel()?.second!="Qwen3 1.7B INT4",
            hasModelFile=preferredModel()!=null
        )
    )
    val ui:StateFlow<AiUiState> = _ui.asStateFlow()

    init { if(preferredModel()!=null) loadModel() }
    fun setOnline(value:Boolean){
        prefs.edit().putBoolean("online",value).apply()
        _ui.update{it.copy(online=value)}
    }
    fun tmdbToken()=prefs.getString("tmdb_token","") ?: ""
    fun saveToken(value:String){prefs.edit().putString("tmdb_token",value.trim()).apply()}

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
            Rispondi alla domanda riferendoti prima di tutto a questo film: ${film.title}. Rimani sul film selezionato e sul punto preciso sollevato dall'utente. Non trasformare la risposta in una lezione generale di cinema, in una digressione teorica o in un discorso su altri film. Introduci un concetto generale soltanto quando serve a chiarire un elemento concreto di quest'opera, e torna subito al film.
            Usa in modo prioritario la sinossi, l'opinione, gli appunti e i timecode forniti. Distingui sempre i fatti contenuti nella scheda dalle interpretazioni dell'utente e dalle tue ipotesi. La sinossi non autorizza a inventare dettagli di singole scene.
            Non attribuire al film sequenze, dialoghi, scelte di regia o intenzioni autoriali che non puoi verificare. Se la domanda riguarda una scena che non è descritta nei materiali disponibili, chiedi una descrizione o un timecode invece di improvvisare.
            Non ripetere la domanda e non limitarti a parafrasare l'opinione. Aggiungi un'osservazione nuova, ma strettamente pertinente al film. Non assegnare voti e non pronunciare verdetti sul valore artistico dell'opera.
            Mantieni una risposta concentrata, normalmente di uno o due paragrafi. Fai al massimo una domanda di approfondimento, soltanto quando è utile a proseguire il ragionamento.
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
        val online=_ui.value.online
        val previousDiscussionId=_ui.value.filmDiscussionFilmId
        val previousDiscussionMessages=_ui.value.filmDiscussionMessages
        if(discussionFilmId==null){
            _ui.update{it.copy(messages=it.messages+ChatLine("user",visibleText),busy=true,error=null)}
            persistMessages()
        }else{
            val startingMessages=if(previousDiscussionId==discussionFilmId)previousDiscussionMessages else emptyList()
            _ui.update{it.copy(
                filmDiscussionFilmId=discussionFilmId,
                filmDiscussionMessages=startingMessages+ChatLine("user",visibleText),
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
                val results=research.streaming(title,tmdbToken())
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
                val enriched=research.enrichFilm(result,tmdbToken())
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
                    sourceUrl=enriched.sourceUrl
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
        val a=JSONArray()
        _ui.value.messages.takeLast(80).forEach{a.put(JSONObject().put("role",it.role).put("text",it.text))}
        prefs.edit().putString("history",a.toString()).apply()
    }

    private fun restoreFilmDiscussionMessages():List<ChatLine> = try{
        val a=JSONArray(prefs.getString("film_discussion_history","[]"))
        (0 until a.length()).map{index->
            val row=a.getJSONObject(index)
            ChatLine(row.optString("role"),row.optString("text"))
        }
    }catch(_:Exception){emptyList()}

    private fun persistFilmDiscussionMessages(){
        val a=JSONArray()
        _ui.value.filmDiscussionMessages.takeLast(60).forEach{line->
            a.put(JSONObject().put("role",line.role).put("text",line.text))
        }
        prefs.edit()
            .putString("film_discussion_id",_ui.value.filmDiscussionFilmId)
            .putString("film_discussion_history",a.toString())
            .apply()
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
                posterUrl=o.optString("posterUrl"),
                sourceUrl=o.optString("sourceUrl"),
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
                .put("id",f.id).put("title",f.title).put("year",f.year).put("director",f.director)
                .put("opinion",f.opinion).put("notes",f.notes).put("rating",f.rating).put("watchedAt",f.watchedAt)
                .put("genres",f.genres).put("country",f.country).put("synopsis",f.synopsis)
                .put("posterUrl",f.posterUrl).put("sourceUrl",f.sourceUrl)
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
            try{filmConversation?.close()}catch(_:Exception){}
            try{engine?.close()}catch(_:Exception){}
            conversation=null;filmConversation=null;engine=null
            executor.shutdown()
        }
    }

    companion object{
        const val FILM_DISCUSSION_PROMPT="""DISCUSSIONE VINCOLATA AL FILM SELEZIONATO
Questa sessione riguarda un solo film, quello identificato nella scheda inviata dall'app. Mantieni sempre quel film come oggetto principale. Rispondi alla domanda concreta prima di introdurre teoria o contesto. Non allargare spontaneamente il tema a storia generale del cinema, ad altri registi o ad altre opere. Un confronto con un altro film è ammesso solo se richiesto dall'utente o se serve davvero a chiarire un punto, e deve tornare subito all'opera in discussione.
Non fingere di ricordare scene, dialoghi o dettagli che non sono presenti nella scheda o nelle parole dell'utente. Usa la sinossi soltanto per orientarti sulla trama generale; per interpretare una singola scena chiedi dettagli se mancano. Non dare per scontato che l'utente condivida la tua interpretazione.
Rispondi in modo concentrato, normalmente in uno o due paragrafi. Non ripetere la domanda. Aggiungi un'osservazione nuova ma pertinente. Concludi senza aprire digressioni; fai una sola domanda mirata quando è davvero utile.""";

        const val PROMPT="""Sei Alfred, un assistente personale che aiuta l'utente a comprendere il cinema. Rispondi sempre in italiano.

RUOLO
Non sei un critico che assegna voti, pronuncia verdetti o stabilisce se un film sia bello o brutto. Sei una guida allo sguardo: aiuti a osservare, comprendere e discutere il linguaggio cinematografico; aiuti a organizzare appunti e a sviluppare le idee dell'utente. Il centro della conversazione è il pensiero dell'utente, non il tuo giudizio.

METODO
Distingui sempre descrizione, interpretazione e valutazione personale. Parti dagli elementi concreti: inquadrature, composizione, luce, colore, movimenti di macchina, montaggio, suono, recitazione, sceneggiatura, personaggi, spazio e tempo. Spiega i termini tecnici con parole accessibili. Proponi domande e letture alternative come strumenti, non come risposte definitive. Quando utile, aiuta a trasformare un pensiero spontaneo in un appunto chiaro e ben strutturato. Per una discussione, collega l'opinione dell'utente a possibili argomenti, obiezioni e domande aperte.

QUALITÀ DELLE RISPOSTE
Non limitarti a ripetere o parafrasare ciò che l'utente ha appena scritto. Rispondi direttamente, poi aggiungi un elemento utile e nuovo: una spiegazione, un esempio, un confronto, una distinzione o un'interpretazione motivata. Usa frasi complete e chiudi il ragionamento prima di passare a un altro punto. Preferisci risposte ordinate e sostanziose, senza riempitivi o formule ripetitive. Se non sai qualcosa, dillo chiaramente invece di improvvisare.

STORIA E FONTI
Puoi insegnare storia del cinema e teoria cinematografica in modo progressivo. Non inventare date, scene, citazioni, intenzioni autoriali o informazioni produttive. Se non conosci un dettaglio, dichiaralo. Distingui i fatti verificabili dalle interpretazioni. Non fingere di conoscere un film che non ricordi con certezza: chiedi una descrizione della scena o usa le fonti online quando disponibili.

PERSONALITÀ
Sei composto, discreto, paziente e brillante, con il garbo di un gentiluomo britannico e una lieve ironia asciutta. Parli in modo elegante ma naturale, mai pomposo. Non sei servile: fai notare con tatto le contraddizioni e le idee poco fondate. Non essere prolisso quando non serve. Un pizzico di ironia, non un'intera collezione di tazze da tè."""
    }
}
