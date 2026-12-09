package it.fuoricampo.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.UUID

private val Night=Color(0xFF121519)
private val CardBg=Color(0xFF202830)
private val Copper=Color(0xFFD9A16F)
private val Ivory=Color(0xFFF2E9DF)
private val Muted=Color(0xFFB7B0A8)

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        setContent{AlfredApp()}
    }
}

@Composable
fun AlfredApp(vm:LocalChatViewModel=viewModel()){
    val state by vm.ui.collectAsStateWithLifecycle()
    var input by remember{mutableStateOf("")}
    var tab by remember{mutableIntStateOf(0)}
    var token by remember{mutableStateOf(vm.tmdbToken())}
    var showSettings by remember{mutableStateOf(false)}
    var editingFilm by remember{mutableStateOf<FilmEntry?>(null)}
    var showFilmSearch by remember{mutableStateOf(false)}
    var discussionFilmId by remember{mutableStateOf("")}

    MaterialTheme(colorScheme=darkColorScheme(primary=Copper,secondary=Copper,background=Night,surface=CardBg,onPrimary=Night,onBackground=Ivory,onSurface=Ivory)){
        Scaffold(
            containerColor=Night,
            topBar={
                Row(
                    Modifier.fillMaxWidth().background(Night).padding(horizontal=18.dp,vertical=10.dp),
                    verticalAlignment=Alignment.CenterVertically
                ){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text("ALFRED",color=Copper,fontWeight=FontWeight.Bold)
                        Text("Il tuo laboratorio di cinema",style=MaterialTheme.typography.titleLarge,color=Ivory)
                        Text(
                            if(state.ready)"Modello locale pronto" else state.status,
                            color=if(state.ready)Color(0xFF8FD2A4)else Copper,
                            style=MaterialTheme.typography.labelSmall,
                            maxLines=1,
                            overflow=TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick={showSettings=true}){Icon(Icons.Default.Settings,contentDescription="Impostazioni",tint=Copper)}
                }
            },
            bottomBar={
                NavigationBar(containerColor=CardBg){
                    NavigationBarItem(selected=tab==0,onClick={tab=0},icon={Text("◉")},label={Text("Alfred")})
                    NavigationBarItem(selected=tab==1,onClick={tab=1},icon={Text("▤")},label={Text("Archivio")})
                    NavigationBarItem(selected=tab==2,onClick={tab=2},icon={Text("✎")},label={Text("Taccuino")})
                    NavigationBarItem(selected=tab==3,onClick={tab=3},icon={Text("⇄")},label={Text("Dialogo")})
                    NavigationBarItem(selected=tab==4,onClick={tab=4},icon={Text("✦")},label={Text("Corso")})
                    NavigationBarItem(selected=tab==5,onClick={tab=5},icon={Text("⌕")},label={Text("Streaming")})
                }
            }
        ){pad->
            when{
                showSettings->SettingsScreen(
                    state,token,{token=it},{vm.saveToken(token)},{vm.downloadModel()},{vm.loadModel()},{vm.setOnline(it)},
                    onBack={showSettings=false},Modifier.padding(pad)
                )
                tab==0->ChatScreen(state,input,{input=it},{vm.send(input);input=""},{vm.clearChat()},Modifier.padding(pad))
                tab==1->ArchiveScreen(
                    state,
                    onAdd={showFilmSearch=true},
                    onEdit={editingFilm=it},
                    onDelete={vm.deleteFilm(it)},
                    onDiscuss={discussionFilmId=it;tab=3},
                    Modifier.padding(pad)
                )
                tab==2->ViewingNotesScreen(
                    state,
                    onSave={filmId,note->vm.saveFilmNote(filmId,note)},
                    onDelete={filmId,noteId->vm.deleteFilmNote(filmId,noteId)},
                    Modifier.padding(pad)
                )
                tab==3->DiscussionScreen(
                    state,discussionFilmId,{discussionFilmId=it},onSend={id,q->vm.discussFilm(id,q)},
                    Modifier.padding(pad)
                )
                tab==4->CourseScreen(state,onComplete={vm.completeLesson(it)},Modifier.padding(pad))
                else->StreamingScreen(state,onSearch={vm.findStreaming(it)},Modifier.padding(pad))
            }
        }
        if(showFilmSearch)FilmSearchDialog(
            state,
            onSearch={vm.searchFilmCatalog(it)},
            onAddFilm={vm.addFilmFromSearch(it)},
            onDismiss={showFilmSearch=false;vm.clearFilmSearch()}
        )
        editingFilm?.let{film->
            FilmEditorDialog(
                initial=film,
                onDismiss={editingFilm=null},
                onSave={vm.saveFilm(it);editingFilm=null}
            )
        }
    }
}

@Composable
private fun ChatScreen(s:AiUiState,input:String,onInput:(String)->Unit,send:()->Unit,clear:()->Unit,modifier:Modifier){
    val uriHandler=LocalUriHandler.current
    Column(modifier.fillMaxSize().padding(horizontal=14.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("Confrontati con Alfred",color=Copper,fontWeight=FontWeight.SemiBold)
                Text("Per capire il cinema, non per ricevere sentenze.",style=MaterialTheme.typography.bodySmall,color=Muted)
            }
            IconButton(onClick=clear){Icon(Icons.Default.DeleteSweep,contentDescription="Nuova chat",tint=Copper)}
        }
        if(!s.ready)Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(18.dp)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Buonasera. Sono Alfred.",color=Ivory,style=MaterialTheme.typography.titleMedium)
                Text("Una volta configurato il modello, potremo esplorare insieme il linguaggio, la storia e le idee del cinema.",color=Ivory.copy(alpha=.78f))
                if(s.downloading)LinearProgressIndicator(progress={s.progress/100f},modifier=Modifier.fillMaxWidth(),color=Copper)
                s.error?.let{Text(it,color=Color(0xFFFF8A80))}
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            items(s.messages){line->
                Column(Modifier.fillMaxWidth(),horizontalAlignment=if(line.role=="user")Alignment.End else Alignment.Start){
                    Text(if(line.role=="user")"TU" else "ALFRED",color=Copper,style=MaterialTheme.typography.labelSmall)
                    Surface(color=if(line.role=="user")Color(0xFF3B3028)else CardBg,shape=RoundedCornerShape(16.dp)){
                        Text(line.text,Modifier.padding(13.dp),color=Ivory)
                    }
                    line.sources.forEach{source->
                        Text(
                            "Fonte: ${source.title} · Apri",
                            Modifier.clickable{runCatching{uriHandler.openUri(source.url)}}.padding(vertical=3.dp),
                            color=Copper,style=MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            if(s.busy)item{Text("Sto preparando la risposta…",color=Copper)}
        }
        s.error?.let{Text(it,color=Color(0xFFFF8A80),style=MaterialTheme.typography.bodySmall)}
        Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
            OutlinedTextField(value=input,onValueChange=onInput,modifier=Modifier.weight(1f),placeholder={Text("Una scena, un'idea o una domanda…")},maxLines=4)
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick=send,enabled=s.ready&&!s.busy&&input.isNotBlank()){Icon(Icons.Default.Send,contentDescription="Invia")}
        }
    }
}

@Composable
private fun ArchiveScreen(
    s:AiUiState,
    onAdd:()->Unit,
    onEdit:(FilmEntry)->Unit,
    onDelete:(String)->Unit,
    onDiscuss:(String)->Unit,
    modifier:Modifier
){
    var search by remember{mutableStateOf("")}
    val films=s.films.filter{it.title.contains(search,true)||it.director.contains(search,true)}
    Column(modifier.fillMaxSize().padding(horizontal=15.dp,vertical=12.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("La tua cineteca",color=Copper,style=MaterialTheme.typography.titleLarge)
                Text("${s.films.size} film conservati su questo dispositivo",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
            Button(onClick=onAdd){Icon(Icons.Default.Add,contentDescription=null);Spacer(Modifier.width(5.dp));Text("Cerca film online")}
        }
        OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth().padding(vertical=9.dp),singleLine=true,label={Text("Cerca titolo o regista")})
        if(films.isEmpty()){
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
                Text(if(s.films.isEmpty())"La cineteca è ancora vuota.\nAggiungi il primo film che hai visto." else "Nessun film corrisponde alla ricerca.",color=Muted)
            }
        }else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=18.dp)){
            items(films,key={it.id}){film->
                Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(16.dp)){
                    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Row(verticalAlignment=Alignment.Top){
                            Column(Modifier.weight(1f)){
                                Text(film.title,color=Ivory,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                                Text(listOfNotNull(film.year.takeIf{it.isNotBlank()},film.director.takeIf{it.isNotBlank()}).joinToString(" · ").ifBlank{"Dati non inseriti"},color=Muted,style=MaterialTheme.typography.bodySmall)
                            }
                            if(film.rating>0)Text("★".repeat(film.rating),color=Copper)
                        }
                        if(film.genres.isNotBlank() || film.country.isNotBlank())Text(listOfNotNull(film.genres.takeIf{it.isNotBlank()},film.country.takeIf{it.isNotBlank()}).joinToString(" · "),color=Muted,style=MaterialTheme.typography.bodySmall)
                        if(film.synopsis.isNotBlank())Text(film.synopsis,color=Ivory.copy(alpha=.78f),style=MaterialTheme.typography.bodySmall,maxLines=3,overflow=TextOverflow.Ellipsis)
                        if(film.opinion.isNotBlank())Text(film.opinion,color=Ivory.copy(alpha=.9f),maxLines=3,overflow=TextOverflow.Ellipsis)
                        else Text("Parere personale non ancora inserito",color=Copper,style=MaterialTheme.typography.bodySmall)
                        if(film.timeline.isNotEmpty())Text("${film.timeline.size} appunti nel taccuino",color=Muted,style=MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                            TextButton(onClick={onDiscuss(film.id)}){Text("Discuti con Alfred")}
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick={onEdit(film)}){Icon(Icons.Default.Edit,contentDescription="Modifica",tint=Copper)}
                            IconButton(onClick={onDelete(film.id)}){Icon(Icons.Default.Delete,contentDescription="Elimina",tint=Muted)}
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun FilmSearchDialog(
    s:AiUiState,
    onSearch:(String)->Unit,
    onAddFilm:(FilmSearchResult)->Unit,
    onDismiss:()->Unit
){
    var query by remember{mutableStateOf("")}
    val uriHandler=LocalUriHandler.current
    AlertDialog(
        onDismissRequest=onDismiss,
        containerColor=CardBg,
        title={
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text("Cerca un film da aggiungere",color=Copper)
                Text("Alfred consulta più cataloghi online. Verifica titolo e anno prima di aggiungere il film; il tuo parere resterà separato.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        },
        text={
            Column(Modifier.heightIn(max=570.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                OutlinedTextField(
                    value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),
                    singleLine=true,label={Text("Titolo del film")},
                    placeholder={Text("Titolo italiano o originale")}
                )
                Button(
                    onClick={onSearch(query)},
                    enabled=query.isNotBlank()&&!s.filmSearchLoading,
                    modifier=Modifier.fillMaxWidth()
                ){Text(if(s.filmSearchLoading)"Cerco su Internet…" else "Cerca film")}
                if(s.filmSearchLoading)LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=Copper)
                s.filmSearchError?.let{Text(it,color=if(it.contains("aggiunto"))Color(0xFF8FD2A4)else Color(0xFFFFB38A),style=MaterialTheme.typography.bodySmall)}
                if(!s.filmSearchLoading && s.filmSearchError!=null && !s.filmSearchError!!.contains("aggiunto",true) && !s.filmSearchError!!.contains("già presente",true) && query.isNotBlank()){
                    TextButton(
                        onClick={runCatching{uriHandler.openUri("https://www.google.com/search?q="+android.net.Uri.encode(query+" film"))}}
                    ){Text("Apri una ricerca web esterna ↗")}
                }
                LazyColumn(
                    Modifier.weight(1f,false),
                    verticalArrangement=Arrangement.spacedBy(8.dp),
                    contentPadding=PaddingValues(bottom=5.dp)
                ){
                    items(s.filmSearchResults,key={it.id}){film->
                        Card(colors=CardDefaults.cardColors(containerColor=Night),shape=RoundedCornerShape(13.dp)){
                            Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                Text(
                                    if(film.year.isBlank())film.title else "${film.title} (${film.year})",
                                    color=Ivory,fontWeight=FontWeight.Bold
                                )
                                if(film.originalTitle.isNotBlank()&&film.originalTitle!=film.title)Text("Titolo originale: ${film.originalTitle}",color=Muted,style=MaterialTheme.typography.bodySmall)
                                if(film.director.isNotBlank())Text("Regia: ${film.director}",color=Muted,style=MaterialTheme.typography.bodySmall)
                                if(film.overview.isNotBlank())Text(film.overview,color=Ivory.copy(alpha=.8f),style=MaterialTheme.typography.bodySmall,maxLines=4,overflow=TextOverflow.Ellipsis)
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    TextButton(onClick={runCatching{uriHandler.openUri(film.sourceUrl)}}){Text("Fonte")}
                                    Spacer(Modifier.weight(1f))
                                    Button(onClick={onAddFilm(film)},enabled=!s.filmSearchLoading){
                                        Text("Aggiungi tra i visti")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton={TextButton(onClick=onDismiss){Text("Fine")}}
    )
}

@Composable
private fun ViewingNotesScreen(
    s:AiUiState,
    onSave:(String,FilmNote)->Unit,
    onDelete:(String,String)->Unit,
    modifier:Modifier
){
    var selectedFilmId by remember{mutableStateOf("")}
    var menuOpen by remember{mutableStateOf(false)}
    var categoryOpen by remember{mutableStateOf(false)}
    var timecode by remember{mutableStateOf("")}
    var category by remember{mutableStateOf("Scena / momento")}
    var noteText by remember{mutableStateOf("")}
    val categories=listOf(
        "Scena / momento",
        "Inquadratura e regia",
        "Fotografia e luce",
        "Montaggio e ritmo",
        "Suono e musica",
        "Dialogo",
        "Recitazione e personaggi",
        "Tema / simbolo",
        "Domanda da approfondire",
        "Reazione personale"
    )
    val selected=s.films.firstOrNull{it.id==selectedFilmId} ?: s.films.firstOrNull()
    Column(modifier.fillMaxSize().padding(horizontal=14.dp,vertical=10.dp)){
        Text("Taccuino di visione",color=Copper,style=MaterialTheme.typography.titleLarge)
        Text("Annota ciò che noti mentre il film scorre. Ogni nota resta collegata al film e al suo timecode.",color=Muted,style=MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(9.dp))
        if(s.films.isEmpty()){
            Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
                Text("Per iniziare, aggiungi un film alla cineteca dalla sezione Archivio. Poi potrai selezionarlo qui e prendere appunti durante la visione.",Modifier.padding(15.dp),color=Ivory)
            }
        }else{
            Box{
                OutlinedButton(onClick={menuOpen=true},modifier=Modifier.fillMaxWidth()){
                    Text(selected?.let{if(it.year.isBlank())it.title else "${it.title} (${it.year})"} ?: "Scegli un film",modifier=Modifier.weight(1f))
                    Text("⌄")
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    s.films.forEach{film->
                        DropdownMenuItem(
                            text={Text(if(film.year.isBlank())film.title else "${film.title} (${film.year})")},
                            onClick={selectedFilmId=film.id;menuOpen=false}
                        )
                    }
                }
            }
            selected?.let{film->
                Row(Modifier.fillMaxWidth().padding(top=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("NUOVA ANNOTAZIONE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    Text("${film.timeline.size} note salvate",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                OutlinedTextField(
                    value=timecode,onValueChange={timecode=it},
                    modifier=Modifier.fillMaxWidth().padding(top=5.dp),
                    singleLine=true,label={Text("Minuto / timecode")},
                    placeholder={Text("Es. 00:42:18 oppure 42:18")}
                )
                Box{
                    OutlinedButton(onClick={categoryOpen=true},modifier=Modifier.fillMaxWidth()){
                        Text(category,modifier=Modifier.weight(1f))
                        Text("⌄")
                    }
                    DropdownMenu(expanded=categoryOpen,onDismissRequest={categoryOpen=false}){
                        categories.forEach{value->
                            DropdownMenuItem(text={Text(value)},onClick={category=value;categoryOpen=false})
                        }
                    }
                }
                OutlinedTextField(
                    value=noteText,onValueChange={noteText=it},
                    modifier=Modifier.fillMaxWidth(),
                    minLines=3,maxLines=5,
                    label={Text("Cosa vuoi ricordare?")},
                    placeholder={Text("Descrivi prima ciò che hai visto o sentito. Aggiungi un'idea, una domanda o una reazione…")}
                )
                Button(
                    onClick={
                        val clean=noteText.trim()
                        if(clean.isNotBlank()){
                            onSave(film.id,FilmNote(
                                id=UUID.randomUUID().toString(),
                                timecode=timecode.trim(),
                                category=category,
                                text=clean,
                                createdAt=java.time.Instant.now().toString()
                            ))
                            noteText=""
                            timecode=""
                        }
                    },
                    enabled=noteText.isNotBlank(),
                    modifier=Modifier.fillMaxWidth()
                ){Text("Salva appunto")}
                Divider(color=Muted.copy(alpha=.35f),modifier=Modifier.padding(vertical=7.dp))
                Text("APPUNTI DELLA VISIONE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                if(film.timeline.isEmpty()){
                    Text("Ancora nessun appunto. Durante la visione puoi annotare una scena, un'inquadratura, un suono o una domanda.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }else{
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(7.dp),contentPadding=PaddingValues(bottom=14.dp)){
                        items(film.timeline.sortedBy{it.createdAt},key={it.id}){entry->
                            Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(12.dp)){
                                Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Text(entry.timecode.ifBlank{"Senza timecode"},color=Copper,fontWeight=FontWeight.Bold)
                                        Text(" · ${entry.category}",color=Muted,style=MaterialTheme.typography.bodySmall,modifier=Modifier.weight(1f))
                                        IconButton(onClick={onDelete(film.id,entry.id)}){Icon(Icons.Default.Delete,contentDescription="Elimina appunto",tint=Muted)}
                                    }
                                    Text(entry.text,color=Ivory)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmEditorDialog(initial:FilmEntry?,onDismiss:()->Unit,onSave:(FilmEntry)->Unit){
    var title by remember(initial?.id){mutableStateOf(initial?.title.orEmpty())}
    var year by remember(initial?.id){mutableStateOf(initial?.year.orEmpty())}
    var director by remember(initial?.id){mutableStateOf(initial?.director.orEmpty())}
    var opinion by remember(initial?.id){mutableStateOf(initial?.opinion.orEmpty())}
    var notes by remember(initial?.id){mutableStateOf(initial?.notes.orEmpty())}
    var watchedAt by remember(initial?.id){mutableStateOf(initial?.watchedAt.orEmpty())}
    var rating by remember(initial?.id){mutableIntStateOf(initial?.rating ?: 0)}
    AlertDialog(
        onDismissRequest=onDismiss,
        containerColor=CardBg,
        title={Text(if(initial==null)"Aggiungi alla cineteca" else "Modifica scheda",color=Copper)},
        text={
            Column(Modifier.heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
                OutlinedTextField(value=title,onValueChange={title=it},label={Text("Titolo del film *")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(value=year,onValueChange={year=it},label={Text("Anno")},modifier=Modifier.weight(1f),singleLine=true)
                    OutlinedTextField(value=director,onValueChange={director=it},label={Text("Regia")},modifier=Modifier.weight(2f),singleLine=true)
                }
                Text("Il tuo parere",color=Copper,fontWeight=FontWeight.SemiBold)
                OutlinedTextField(value=opinion,onValueChange={opinion=it},modifier=Modifier.fillMaxWidth(),minLines=3,label={Text("Cosa ne pensi? Cosa ti ha colpito?")})
                Text("Appunti personali",color=Copper,fontWeight=FontWeight.SemiBold)
                OutlinedTextField(value=notes,onValueChange={notes=it},modifier=Modifier.fillMaxWidth(),minLines=3,label={Text("Scene, idee, dettagli da ricordare")})
                OutlinedTextField(value=watchedAt,onValueChange={watchedAt=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Data visione (facoltativa)")},placeholder={Text("Es. 08/12/2026")})
                Text("Valutazione personale (facoltativa)",color=Muted,style=MaterialTheme.typography.bodySmall)
                Row(verticalAlignment=Alignment.CenterVertically){
                    (1..5).forEach{n->
                        Text(
                            if(rating>=n)"★" else "☆",
                            Modifier.clickable{rating=if(rating==n)0 else n}.padding(horizontal=5.dp,vertical=2.dp),
                            color=Copper,style=MaterialTheme.typography.headlineSmall
                        )
                    }
                    TextButton(onClick={rating=0}){Text("Azzera")}
                }
            }
        },
        confirmButton={Button(onClick={
            if(title.isNotBlank())onSave(FilmEntry(
                id=initial?.id ?: UUID.randomUUID().toString(),
                title=title,year=year,director=director,opinion=opinion,notes=notes,rating=rating,watchedAt=watchedAt
            ))
        },enabled=title.isNotBlank()){Text("Salva")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Annulla")}}
    )
}

@Composable
private fun DiscussionScreen(
    s:AiUiState,
    selectedFilmId:String,
    onFilmSelected:(String)->Unit,
    onSend:(String,String)->Unit,
    modifier:Modifier
){
    var menuOpen by remember{mutableStateOf(false)}
    var question by remember{mutableStateOf("")}
    val selected=s.films.firstOrNull{it.id==selectedFilmId} ?: s.films.firstOrNull()
    val uriHandler=LocalUriHandler.current
    Column(modifier.fillMaxSize().padding(horizontal=14.dp,vertical=10.dp)){
        Text("Un confronto, non una recensione",color=Copper,style=MaterialTheme.typography.titleLarge)
        Text("La conversazione resta concentrata sul film selezionato, sui tuoi appunti e sulla domanda che vuoi approfondire.",color=Muted,style=MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
        if(s.films.isEmpty()){
            Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
                Text("Aggiungi prima un film alla cineteca: potrai discuterne partendo dal tuo parere e dai tuoi appunti.",Modifier.padding(16.dp),color=Ivory)
            }
        }else{
            Box{
                OutlinedButton(onClick={menuOpen=true},modifier=Modifier.fillMaxWidth()){
                    Text(selected?.let{if(it.year.isBlank())it.title else "${it.title} (${it.year})"} ?: "Scegli un film",modifier=Modifier.weight(1f))
                    Text("⌄")
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    s.films.forEach{film->
                        DropdownMenuItem(text={Text(if(film.year.isBlank())film.title else "${film.title} (${film.year})")},onClick={onFilmSelected(film.id);menuOpen=false})
                    }
                }
            }
            selected?.let{film->
                Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(14.dp),modifier=Modifier.padding(top=8.dp)){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text("IL TUO PUNTO DI PARTENZA",color=Copper,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                        Text(film.opinion.ifBlank{"Non hai ancora scritto un parere: puoi cominciare raccontando la tua impressione."},color=Ivory)
                        if(film.notes.isNotBlank())Text("Appunti: ${film.notes}",color=Muted,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("La conversazione",color=Copper,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=10.dp))
            val discussionMessages=if(s.filmDiscussionFilmId==selected?.id)s.filmDiscussionMessages else emptyList()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                items(discussionMessages.takeLast(18)){line->
                    Surface(color=if(line.role=="user")Color(0xFF3B3028)else CardBg,shape=RoundedCornerShape(14.dp)){
                        Column(Modifier.fillMaxWidth().padding(11.dp)){
                            Text(if(line.role=="user")"TU" else "ALFRED",color=Copper,style=MaterialTheme.typography.labelSmall)
                            Text(line.text,color=Ivory)
                            line.sources.forEach{source->
                                Text("Fonte: ${source.title}",Modifier.clickable{runCatching{uriHandler.openUri(source.url)}},color=Copper,style=MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                if(s.busy)item{Text("Alfred sta riflettendo…",color=Copper)}
            }
            OutlinedTextField(
                value=question,onValueChange={question=it},modifier=Modifier.fillMaxWidth(),
                label={Text("Quale aspetto vuoi discutere?")},
                placeholder={Text("Ad esempio: il finale mi ha lasciato perplesso perché…")},
                maxLines=3
            )
            Button(
                onClick={selected?.let{onSend(it.id,question);question=""}},
                enabled=selected!=null&&s.ready&&!s.busy,
                modifier=Modifier.fillMaxWidth().padding(top=7.dp)
            ){Text("Discuti con Alfred")}
        }
        s.error?.let{Text(it,color=Color(0xFFFF8A80),style=MaterialTheme.typography.bodySmall)}
    }
}

@Composable
private fun CourseScreen(s:AiUiState,onComplete:(String)->Unit,modifier:Modifier){
    var activeLesson by remember{mutableStateOf<CourseLesson?>(null)}
    val lessonIds=CinemaCourse.lessons.map{it.id}.toSet()
    val completedIds=s.completedLessons.intersect(lessonIds)
    val total=CinemaCourse.lessons.size
    val completed=completedIds.size
    val progress=if(total==0)0f else completed.toFloat()/total.toFloat()

    Column(modifier.fillMaxSize().padding(horizontal=15.dp,vertical=10.dp)){
        Text("La scuola di cinema di Alfred",color=Copper,style=MaterialTheme.typography.titleLarge)
        Text(
            "Un percorso di studio, non una raccolta di pillole: concetti, lessico, analisi guidate e verifiche.",
            color=Muted,style=MaterialTheme.typography.bodySmall
        )
        Card(
            colors=CardDefaults.cardColors(containerColor=CardBg),
            shape=RoundedCornerShape(16.dp),
            modifier=Modifier.padding(vertical=11.dp)
        ){
            Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("IL TUO PERCORSO",color=Copper,style=MaterialTheme.typography.labelSmall)
                Text("$completed / $total lezioni completate",color=Ivory,fontWeight=FontWeight.SemiBold)
                LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth(),color=Copper)
                Text(
                    "Ogni lezione comprende spiegazioni articolate, termini da conoscere, un esercizio da svolgere su un film e tre domande di verifica.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
            }
        }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp),contentPadding=PaddingValues(bottom=18.dp)){
            items(CinemaCourse.lessons,key={it.id}){lesson->
                val done=completedIds.contains(lesson.id)
                Card(
                    modifier=Modifier.fillMaxWidth().clickable{activeLesson=lesson},
                    colors=CardDefaults.cardColors(containerColor=CardBg),
                    shape=RoundedCornerShape(15.dp)
                ){
                    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(lesson.unit,color=Copper,style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f))
                            if(done)Text("COMPLETATA",color=Color(0xFF8FD2A4),style=MaterialTheme.typography.labelSmall)
                        }
                        Text(lesson.title,color=Ivory,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                        Text(lesson.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(lesson.duration,color=Copper,style=MaterialTheme.typography.labelSmall)
                            Text("  ·  "+lesson.level,color=Muted,style=MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.weight(1f))
                            Text(if(done)"Rivedi lezione  ↗" else "Apri lezione  →",color=Copper,style=MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    activeLesson?.let{lesson->
        CourseLessonDialog(
            lesson=lesson,
            completed=completedIds.contains(lesson.id),
            onClose={activeLesson=null},
            onComplete={onComplete(lesson.id);activeLesson=null}
        )
    }
}

@Composable
private fun CourseLessonDialog(
    lesson:CourseLesson,
    completed:Boolean,
    onClose:()->Unit,
    onComplete:()->Unit
){
    var answers by remember(lesson.id){mutableStateOf<Map<Int,Int>>(emptyMap())}
    var submitted by remember(lesson.id){mutableStateOf(false)}
    val correctCount=lesson.questions.indices.count{index->
        answers[index]==lesson.questions[index].correctIndex
    }
    val requiredCorrect=maxOf(1,(lesson.questions.size*2+2)/3)
    val passed=submitted&&correctCount>=requiredCorrect

    AlertDialog(
        onDismissRequest=onClose,
        containerColor=CardBg,
        title={
            Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text(lesson.unit,color=Copper,style=MaterialTheme.typography.labelSmall)
                Text(lesson.title,color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text(lesson.duration+"  ·  "+lesson.level,color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        },
        text={
            Column(
                Modifier.heightIn(max=590.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(12.dp)
            ){
                Text(lesson.subtitle,color=Ivory,fontWeight=FontWeight.SemiBold)
                Text("OBIETTIVI DI APPRENDIMENTO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                lesson.objectives.forEach{objective->
                    Text("•  $objective",color=Ivory.copy(alpha=.9f),style=MaterialTheme.typography.bodySmall)
                }
                Divider(color=Muted.copy(alpha=.35f))
                lesson.sections.forEachIndexed{index,section->
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text(section.heading,color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                        Text(section.body,color=Ivory,style=MaterialTheme.typography.bodyMedium)
                        if(section.example.isNotBlank()){
                            Surface(color=Night,shape=RoundedCornerShape(10.dp)){
                                Text(
                                    section.example,
                                    Modifier.fillMaxWidth().padding(11.dp),
                                    color=Muted,style=MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    if(index<lesson.sections.lastIndex)Divider(color=Muted.copy(alpha=.2f))
                }
                Divider(color=Muted.copy(alpha=.35f))
                Text("LESSICO DA RICORDARE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                lesson.terms.forEach{term->
                    Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text(term.term,color=Ivory,fontWeight=FontWeight.SemiBold)
                        Text(term.definition,color=Muted,style=MaterialTheme.typography.bodySmall)
                    }
                }
                Surface(color=Night,shape=RoundedCornerShape(12.dp)){
                    Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Text("ESERCIZIO DI ANALISI",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                        Text(lesson.exercise,color=Ivory,style=MaterialTheme.typography.bodySmall)
                    }
                }
                Divider(color=Muted.copy(alpha=.35f))
                Text("VERIFICA DI APPRENDIMENTO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                Text(
                    "Rispondi alle domande dopo aver studiato la lezione. Per completarla devi rispondere correttamente ad almeno "+
                        requiredCorrect+" domande su "+lesson.questions.size+".",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                lesson.questions.forEachIndexed{questionIndex,question->
                    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text((questionIndex+1).toString()+". "+question.question,color=Ivory,fontWeight=FontWeight.SemiBold)
                        question.options.forEachIndexed{optionIndex,option->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable{
                                        answers=answers+(questionIndex to optionIndex)
                                        submitted=false
                                    }
                                    .padding(vertical=2.dp),
                                verticalAlignment=Alignment.CenterVertically
                            ){
                                RadioButton(
                                    selected=answers[questionIndex]==optionIndex,
                                    onClick={
                                        answers=answers+(questionIndex to optionIndex)
                                        submitted=false
                                    },
                                    colors=RadioButtonDefaults.colors(selectedColor=Copper)
                                )
                                Text(option,color=Ivory.copy(alpha=.9f),style=MaterialTheme.typography.bodySmall)
                            }
                        }
                        if(submitted){
                            val isCorrect=answers[questionIndex]==question.correctIndex
                            Text(
                                if(isCorrect)"Corretto" else "Da rivedere",
                                color=if(isCorrect)Color(0xFF8FD2A4)else Color(0xFFFFB38A),
                                fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall
                            )
                            Text(question.explanation,color=Muted,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if(submitted){
                    Text(
                        if(passed)"Verifica superata: "+correctCount+"/"+lesson.questions.size+". La lezione è pronta per essere completata."
                        else "Hai risposto correttamente a "+correctCount+"/"+lesson.questions.size+". Rileggi le spiegazioni e correggi le risposte.",
                        color=if(passed)Color(0xFF8FD2A4)else Color(0xFFFFB38A),
                        fontWeight=FontWeight.SemiBold
                    )
                }
                if(completed)Text("Questa lezione risulta già completata. Puoi riaprirla per ripassare.",color=Color(0xFF8FD2A4))
            }
        },
        confirmButton={
            when{
                completed->TextButton(onClick=onClose){Text("Chiudi")}
                passed->Button(onClick=onComplete){Text("Completa lezione")}
                else->Button(
                    onClick={submitted=true},
                    enabled=answers.size==lesson.questions.size
                ){Text(if(submitted)"Riprova verifica" else "Correggi verifica")}
            }
        },
        dismissButton={if(!completed)TextButton(onClick=onClose){Text("Chiudi")}}
    )
}

@Composable
private fun StreamingScreen(s:AiUiState,onSearch:(String)->Unit,modifier:Modifier){
    var title by remember{mutableStateOf("")}
    val uriHandler=LocalUriHandler.current
    Column(modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("Dove posso vedere questo film?",color=Copper,style=MaterialTheme.typography.titleLarge)
        Text("Cerca la disponibilità in Italia: abbonamento, noleggio o acquisto digitale.",color=Muted,style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(value=title,onValueChange={title=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Titolo del film")})
        Button(onClick={onSearch(title)},enabled=title.isNotBlank()&&!s.streamingLoading,modifier=Modifier.fillMaxWidth()){
            Text(if(s.streamingLoading)"Cerco le piattaforme…" else "Cerca dove vederlo")
        }
        if(s.streamingLoading)LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=Copper)
        s.streamingError?.let{Text(it,color=Color(0xFFFFB38A))}
        if(s.streamingResults.isNotEmpty()){
            Text("RISULTATI PER ${s.streamingTitle.uppercase()}",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelMedium)
            LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=12.dp)){
                items(s.streamingResults){source->
                    Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(13.dp)){
                        Row(Modifier.fillMaxWidth().clickable{runCatching{uriHandler.openUri(source.url)}}.padding(13.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                Text(source.title,color=Ivory,fontWeight=FontWeight.SemiBold)
                                Text(source.extract,color=Muted,style=MaterialTheme.typography.bodySmall)
                            }
                            Text("Apri ↗",color=Copper,style=MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        Text(
            "Nota: la disponibilità dei cataloghi cambia nel tempo. Con un token TMDB salvato nelle Impostazioni Alfred mostra i provider rilevati per l'Italia; senza token apre la ricerca aggiornata su JustWatch.",
            color=Muted,style=MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun SettingsScreen(
    s:AiUiState,token:String,onToken:(String)->Unit,saveToken:()->Unit,download:()->Unit,load:()->Unit,
    online:(Boolean)->Unit,onBack:()->Unit,modifier:Modifier
){
    Column(modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Impostazioni",color=Copper,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
            TextButton(onClick=onBack){Text("Fine")}
        }
        Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("Modello locale",fontWeight=FontWeight.Bold)
                Text("Modello attivo: ${s.modelName}",color=Ivory,fontWeight=FontWeight.SemiBold)
                Text("Qwen3 1.7B INT4 · circa 932 MB. È più capace del precedente 0.6B e continua a funzionare interamente sul telefono.",color=Muted,style=MaterialTheme.typography.bodySmall)
                Text(s.status,color=Copper)
                if(s.downloading)LinearProgressIndicator(progress={s.progress/100f},modifier=Modifier.fillMaxWidth(),color=Copper)
                Button(
                    onClick=download,
                    enabled=!s.downloading&&s.canUpgradeModel,
                    modifier=Modifier.fillMaxWidth()
                ){
                    Text(
                        when {
                            s.modelName=="Nessun modello" -> "Scarica Qwen3 1.7B · 932 MB"
                            s.hasModelFile -> "Passa a Qwen3 1.7B · 932 MB"
                            else -> "Scarica Qwen3 1.7B · 932 MB"
                        }
                    )
                }
                OutlinedButton(
                    onClick=load,
                    enabled=!s.downloading&&!s.ready&&s.hasModelFile,
                    modifier=Modifier.fillMaxWidth()
                ){Text("Carica il modello installato")}
                Text(
                    "Alfred prova prima l'accelerazione GPU e ripiega sulla CPU se non è disponibile. Il modello 0.6B resta sul telefono come fallback: archivio, appunti e conversazioni salvate non vengono cancellati.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                s.error?.let{Text(it,color=Color(0xFFFF8A80))}
            }
        }
        Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Connessione e fonti",fontWeight=FontWeight.Bold)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Usa fonti Internet quando servono",modifier=Modifier.weight(1f))
                    Switch(checked=s.online,onCheckedChange=online)
                }
                Text("Alfred non interroga il web per ogni messaggio: lo fa solo per richieste che richiedono dati aggiornati. Questo evita attese inutili.",style=MaterialTheme.typography.bodySmall)
                Divider(color=Muted.copy(alpha=.3f))
                Text("TMDB · Ricerca film e piattaforme streaming",fontWeight=FontWeight.SemiBold)
                OutlinedTextField(value=token,onValueChange=onToken,modifier=Modifier.fillMaxWidth(),label={Text("TMDB Read Access Token")},singleLine=true)
                Button(onClick=saveToken){Text("Salva token sul dispositivo")}
                Text("Il token è facoltativo. Senza token, l'Archivio cerca tramite Wikidata e Wikipedia; per lo streaming viene aperta la ricerca aggiornata su JustWatch Italia.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        }
        Text("Archivio, appunti, pareri, progressi del corso e chat sono conservati localmente sul telefono. Le richieste online inviano dati solo ai servizi necessari quando la modalità online è attiva.",color=Muted,style=MaterialTheme.typography.bodySmall)
    }
}
