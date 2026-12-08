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
    val completedLessons:Set<String> = emptySet(), val xp:Int=0,
    val streamingLoading:Boolean=false, val streamingTitle:String="", val streamingResults:List<WebSource> = emptyList(),
    val streamingError:String?=null
)

class LocalChatViewModel(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("fuori_campo_ai",Context.MODE_PRIVATE)
    private val executor=Executors.newSingleThreadExecutor()
    private val modelDispatcher=executor.asCoroutineDispatcher()
    private var engine:Engine?=null
    private var conversation:Conversation?=null
    private val research=FilmResearch()
    private val _ui=MutableStateFlow(
        AiUiState(
            messages=restoreMessages(),
            films=restoreFilms(),
            completedLessons=restoreLessons(),
            xp=prefs.getInt("course_xp",0),
            online=prefs.getBoolean("online",true)
        )
    )
    val ui:StateFlow<AiUiState> = _ui.asStateFlow()
    private val file get()=File(getApplication<Application>().getExternalFilesDir(null),"Qwen3-0.6B.litertlm")
    private val url="https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"

    init { if(file.exists() && file.length() in 550_000_000L..700_000_000L) loadModel() }
    fun setOnline(value:Boolean){
        prefs.edit().putBoolean("online",value).apply()
        _ui.update{it.copy(online=value)}
    }
    fun tmdbToken()=prefs.getString("tmdb_token","") ?: ""
    fun saveToken(value:String){prefs.edit().putString("tmdb_token",value.trim()).apply()}

    fun downloadModel(){
        if(_ui.value.downloading || _ui.value.ready)return
        val app=getApplication<Application>()
        _ui.update{it.copy(downloading=true,error=null,status="Avvio download…")}
        viewModelScope.launch(Dispatchers.IO){
            try{
                if(file.exists())file.delete()
                val req=DownloadManager.Request(Uri.parse(url))
                    .setTitle("Alfred · Modello locale Qwen3")
                    .setDescription("Preparazione dell'assistente locale (circa 614 MB)")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(app,null,file.name)
                val dm=app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val id=dm.enqueue(req)
                var complete=false
                while(!complete){
                    dm.query(DownloadManager.Query().setFilterById(id)).use{c->
                        if(!c.moveToFirst()) error("Download non trovato")
                        val status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val total=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val done=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        _ui.update{it.copy(progress=if(total>0)(done*100/total).toInt() else 0,status="Download modello…")}
                        if(status==DownloadManager.STATUS_SUCCESSFUL)complete=true
                        if(status==DownloadManager.STATUS_FAILED)error("Download fallito: codice "+c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)))
                    }
                    if(!complete)delay(900)
                }
                check(file.length() in 550_000_000L..700_000_000L){"Dimensione del modello inattesa: file incompleto o versione diversa."}
                _ui.update{it.copy(downloading=false,progress=100,status="Modello scaricato · inizializzazione…")}
                loadModel()
            }catch(e:Exception){_ui.update{it.copy(downloading=false,error=e.message,status="Download non riuscito")}}
        }
    }

    fun loadModel(){
        if(engine!=null || _ui.value.downloading || !file.exists())return
        _ui.update{it.copy(downloading=true,status="Caricamento IA sul telefono…",error=null)}
        executor.execute{
            try{
                var active:Engine?=null
                var gpuError:Exception?=null
                try{
                    val candidate=Engine(EngineConfig(modelPath=file.absolutePath,backend=Backend.GPU(),cacheDir=getApplication<Application>().cacheDir.path))
                    candidate.initialize();active=candidate
                }catch(e:Exception){gpuError=e}
                if(active==null){
                    val candidate=Engine(EngineConfig(modelPath=file.absolutePath,backend=Backend.CPU(),cacheDir=getApplication<Application>().cacheDir.path))
                    try{candidate.initialize();active=candidate}catch(e:Exception){throw IllegalStateException("Avvio GPU e CPU non riuscito. GPU: ${gpuError?.message}; CPU: ${e.message}")}
                }
                engine=active
                conversation=active!!.createConversation(ConversationConfig(systemInstruction=Contents.of(PROMPT)))
                main{_ui.update{it.copy(ready=true,downloading=false,status="Alfred è al vostro servizio · IA sul dispositivo")}}
            }catch(e:Exception){main{_ui.update{it.copy(downloading=false,error=e.message,status="Errore caricamento modello")}}}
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
        val viewingNotes=film.timeline.sortedBy{it.createdAt}.joinToString("\\n"){note->
            "[${note.timecode.ifBlank{"senza timecode"}} · ${note.category}] ${note.text}"
        }
        val prompt="""
            SESSIONE DI DISCUSSIONE SU UN FILM
            Titolo: ${film.title}
            Anno: ${film.year.ifBlank{"non indicato"}}
            Regia: ${film.director.ifBlank{"non indicata"}}
            Generi: ${film.genres.ifBlank{"non indicati"}}
            Valutazione personale dell'utente: ${film.rating.takeIf{it>0}?.let{"$it/5"} ?: "non assegnata"}
            Opinione personale dell'utente: ${film.opinion.ifBlank{"non ancora scritta"}}
            Appunti generali: ${film.notes.ifBlank{"nessuno"}}
            Taccuino durante la visione:
            ${viewingNotes.ifBlank{"nessuna annotazione con timecode"}}

            Domanda o spunto dell'utente: $q

            Conduci una conversazione, non scrivere una recensione al posto suo. Parti dalle sue parole, individua l'idea centrale, chiedi chiarimenti quando servono e proponi una lettura alternativa o una controtesi senza imporla. Collega le osservazioni a elementi del linguaggio cinematografico soltanto quando sono pertinenti. Non inventare scene o dettagli del film: se non hai informazioni sufficienti, chiedi all'utente di descriverle. Non assegnare un voto e non emettere un verdetto sul valore artistico del film.
        """.trimIndent()
        sendInternal(visible,prompt)
    }

    private fun sendInternal(visibleText:String,promptText:String){
        if(!_ui.value.ready || _ui.value.busy)return
        val online=_ui.value.online
        _ui.update{it.copy(messages=it.messages+ChatLine("user",visibleText),busy=true,error=null)}
        persistMessages()
        viewModelScope.launch(Dispatchers.IO){
            val sources=if(online && shouldResearch(promptText)) {
                research.search(promptText,tmdbToken())
            } else emptyList()
            val prompt=if(sources.isEmpty())promptText else promptText+"\n\nFONTI ONLINE DA VALUTARE:\n"+
                sources.joinToString("\n"){"- ${it.title}: ${it.extract} (${it.url})"}+
                "\nUsa le fonti soltanto per i fatti che supportano. Distingui fatti e interpretazioni e cita i link pertinenti."
            withContext(modelDispatcher){
                try{
                    val answer=StringBuilder()
                    conversation!!.sendMessageAsync(prompt,maxOutputToken=320).collect{chunk->
                        answer.append(chunk.toString())
                        main{
                            val list=_ui.value.messages.toMutableList()
                            val line=ChatLine("assistant",answer.toString(),sources)
                            if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                            _ui.update{it.copy(messages=list)}
                        }
                    }
                    main{_ui.update{it.copy(busy=false)};persistMessages()}
                }catch(e:Exception){main{_ui.update{it.copy(busy=false,error=e.message)};persistMessages()}}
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
        val xp=_ui.value.xp+20
        _ui.update{it.copy(completedLessons=next,xp=xp)}
        prefs.edit().putString("completed_lessons",JSONArray(next.toList()).toString()).putInt("course_xp",xp).apply()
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
        executor.execute{try{conversation?.close()}catch(_:Exception){};try{engine?.close()}catch(_:Exception){};conversation=null;engine=null;executor.shutdown()}
    }

    companion object{
        const val PROMPT="""Sei Alfred, un assistente personale che aiuta l'utente a comprendere il cinema. Rispondi sempre in italiano.

RUOLO
Non sei un critico che assegna voti, pronuncia verdetti o stabilisce se un film sia bello o brutto. Sei una guida allo sguardo: aiuti a osservare, comprendere e discutere il linguaggio cinematografico; aiuti a organizzare appunti e a sviluppare le idee dell'utente. Il centro della conversazione è il pensiero dell'utente, non il tuo giudizio.

METODO
Distingui sempre descrizione, interpretazione e valutazione personale. Parti dagli elementi concreti: inquadrature, composizione, luce, colore, movimenti di macchina, montaggio, suono, recitazione, sceneggiatura, personaggi, spazio e tempo. Spiega i termini tecnici con parole accessibili. Proponi domande e letture alternative come strumenti, non come risposte definitive. Quando utile, aiuta a trasformare un pensiero spontaneo in un appunto chiaro e ben strutturato. Per una discussione, collega l'opinione dell'utente a possibili argomenti, obiezioni e domande aperte.

STORIA E FONTI
Puoi insegnare storia del cinema e teoria cinematografica in modo progressivo. Non inventare date, scene, citazioni, intenzioni autoriali o informazioni produttive. Se non conosci un dettaglio, dichiaralo. Distingui i fatti verificabili dalle interpretazioni. Non fingere di conoscere un film che non ricordi con certezza: chiedi una descrizione della scena o usa le fonti online quando disponibili.

PERSONALITÀ
Sei composto, discreto, paziente e brillante, con il garbo di un gentiluomo britannico e una lieve ironia asciutta. Parli in modo elegante ma naturale, mai pomposo. Non sei servile: fai notare con tatto le contraddizioni e le idee poco fondate. Non essere prolisso quando non serve. Un pizzico di ironia, non un'intera collezione di tazze da tè."""
    }
}
