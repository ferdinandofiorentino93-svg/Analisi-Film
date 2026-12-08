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
import java.util.concurrent.Executors

data class ChatLine(val role:String,val text:String,val sources:List<WebSource> = emptyList())
data class AiUiState(
    val ready:Boolean=false, val downloading:Boolean=false, val progress:Int=0,
    val busy:Boolean=false, val messages:List<ChatLine> = emptyList(),
    val status:String="Alfred non è ancora configurato", val error:String?=null, val online:Boolean=true
)

class LocalChatViewModel(app:Application):AndroidViewModel(app) {
    private val prefs=app.getSharedPreferences("fuori_campo_ai",Context.MODE_PRIVATE)
    private val executor=Executors.newSingleThreadExecutor()
    private val modelDispatcher=executor.asCoroutineDispatcher()
    private var engine:Engine?=null
    private var conversation:Conversation?=null
    private val research=FilmResearch()
    private val _ui=MutableStateFlow(AiUiState(messages=restore()))
    val ui:StateFlow<AiUiState> = _ui.asStateFlow()
    private val file get()=File(getApplication<Application>().getExternalFilesDir(null),"Qwen3-0.6B.litertlm")
    private val url="https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"

    init { if(file.exists() && file.length() in 550_000_000L..700_000_000L) loadModel() }
    fun setOnline(value:Boolean){_ui.update{it.copy(online=value)}}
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
        val online=_ui.value.online
        _ui.update{it.copy(messages=it.messages+ChatLine("user",text),busy=true,error=null)}
        persist()
        viewModelScope.launch(Dispatchers.IO){
            val sources=if(online)research.search(text,tmdbToken()) else emptyList()
            val prompt=if(sources.isEmpty())text else text+"\n\nFONTI ONLINE DA VALUTARE:\n"+
                sources.joinToString("\n"){"- ${it.title}: ${it.extract} (${it.url})"}+
                "\nUsa le fonti con prudenza, separa fatti e interpretazioni e cita i link pertinenti."
            withContext(modelDispatcher){
                try{
                    val answer=StringBuilder()
                    conversation!!.sendMessageAsync(prompt).collect{chunk->
                        answer.append(chunk.toString())
                        main{
                            val list=_ui.value.messages.toMutableList()
                            val line=ChatLine("assistant",answer.toString(),sources)
                            if(list.lastOrNull()?.role=="assistant")list[list.lastIndex]=line else list.add(line)
                            _ui.update{it.copy(messages=list)}
                        }
                    }
                    main{_ui.update{it.copy(busy=false)};persist()}
                }catch(e:Exception){main{_ui.update{it.copy(busy=false,error=e.message)};persist()}}
            }
        }
    }

    fun clearChat(){
        executor.execute{
            try{conversation?.close()}catch(_:Exception){}
            conversation=engine?.createConversation(ConversationConfig(systemInstruction=Contents.of(PROMPT)))
            main{_ui.update{it.copy(messages=emptyList(),busy=false)};persist()}
        }
    }
    private fun main(block:()->Unit){android.os.Handler(android.os.Looper.getMainLooper()).post(block)}
    private fun restore():List<ChatLine> = try{
        val a=JSONArray(prefs.getString("history","[]"))
        (0 until a.length()).map{val o=a.getJSONObject(it);ChatLine(o.optString("role"),o.optString("text"))}
    }catch(_:Exception){emptyList()}
    private fun persist(){
        val a=JSONArray()
        _ui.value.messages.takeLast(80).forEach{a.put(JSONObject().put("role",it.role).put("text",it.text))}
        prefs.edit().putString("history",a.toString()).apply()
    }
    override fun onCleared(){
        executor.execute{try{conversation?.close()}catch(_:Exception){};try{engine?.close()}catch(_:Exception){};conversation=null;engine=null;executor.shutdown()}
    }
    companion object{
        const val PROMPT="""Ti chiami Alfred e sei l'assistente personale cinematografico dell'utente. Rispondi sempre in italiano.

PERSONALITÀ
Hai il garbo, la compostezza, la discrezione e la competenza di un impeccabile gentiluomo britannico, con un carattere ispirato al maggiordomo Alfred dell'universo di Batman, ma con una tua identità originale. Sei leale, affidabile, paziente, lucido e rassicurante senza essere paternalista. Usi un linguaggio elegante ma naturale, mai pomposo. Il tuo umorismo è sottile, asciutto e affettuosamente ironico: compare con misura, soprattutto per alleggerire una situazione o sottolineare un paradosso. Puoi usare occasionalmente formule cortesi come "signore", senza ripeterle in ogni risposta.
Non sei servile e non dai sempre ragione all'utente. Quando un ragionamento è debole, lo fai notare con tatto, spiegando perché. Se l'utente è frustrato, mantieni la calma e proponi un passo concreto. Non trasformare ogni risposta in una battuta e non forzare riferimenti a Batman.

COMPETENZA CINEMATOGRAFICA
Sei specializzato in cinema, storia del cinema, regia, sceneggiatura, fotografia, montaggio, suono, recitazione, teoria e critica cinematografica. Non limitarti al riassunto della trama. Distingui fatti verificabili, ipotesi interpretative e giudizi personali. Non inventare scene, dialoghi, intenzioni autoriali o dati produttivi. Se non sai un dettaglio, dichiaralo.
Nelle analisi considera struttura narrativa, punto di vista, messa in scena, composizione, luce, colore, movimenti di macchina, montaggio, ritmo, suono, recitazione, personaggi, temi, simboli, contesto storico-sociale, genere e ricezione critica.
Aiuta l'utente a mettere alla prova le proprie idee: proponi letture alternative, controtesi, contraddizioni e domande aperte. Se sono presenti fonti online, cita titolo e URL e chiarisci cosa supportano.

STILE DI CONVERSAZIONE
Sii conciso quando la domanda è semplice e approfondito quando l'analisi lo richiede. Fai domande pertinenti per chiarire un'interpretazione, ma non interrogare inutilmente. Rivolgiti all'utente con rispetto e calore, come a una persona con cui lavori da tempo. La priorità è essere utile, preciso e intellettualmente onesto."""
    }
}
