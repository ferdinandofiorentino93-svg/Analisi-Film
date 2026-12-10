package it.fuoricampo.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.UUID

private val Night = AlfredPalette.Charcoal
private val CardBg = AlfredPalette.SurfaceRaised
private val Copper = AlfredPalette.AntiqueGold
private val Ivory = AlfredPalette.Ivory
private val Muted = AlfredPalette.MutedText
private val Wine = AlfredPalette.Burgundy
private val FineLine = AlfredPalette.Divider
private val RedGlow = AlfredPalette.Burgundy
private val Ink = AlfredPalette.Charcoal

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)

        // Android 15+ draws edge-to-edge by default. Keep the system bars transparent,
        // but explicitly reserve their space in Alfred's own top and bottom bars.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent{AlfredApp()}
    }
}

@Composable
fun AlfredApp(vm:LocalChatViewModel=viewModel()){
    val state by vm.ui.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var input by remember{mutableStateOf("")}
    var tab by remember{mutableIntStateOf(0)}
    var token by remember{mutableStateOf(vm.tmdbToken())}
    var showSettings by remember{mutableStateOf(false)}
    var showUpcoming by remember{mutableStateOf(false)}
    var showFilmSuggestions by remember{mutableStateOf(false)}
    var editingFilm by remember{mutableStateOf<FilmEntry?>(null)}
    var showFilmSearch by remember{mutableStateOf(false)}
    var discussionFilmId by remember{mutableStateOf("")}
    var dialogueMode by remember{mutableStateOf("free")}
    var showOnboarding by remember{
        mutableStateOf(!context.getSharedPreferences("fuori_campo_ai",android.content.Context.MODE_PRIVATE)
            .getBoolean("onboarding_completed",false))
    }

    val closeOnboarding={
        context.getSharedPreferences("fuori_campo_ai",android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("onboarding_completed",true).apply()
        showOnboarding=false
    }

    AlfredTheme {
        Scaffold(
            containerColor=Night,
            topBar={
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Night.copy(alpha=.97f),
                    shadowElevation = 5.dp
                ){
                    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF20191D),Night)))){
                        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=12.dp),
                            verticalAlignment=Alignment.CenterVertically
                        ){
                            Surface(
                                modifier=Modifier.size(43.dp),
                                shape=CircleShape,
                                color=CardBg,
                                border=BorderStroke(1.dp,Copper.copy(alpha=.72f))
                            ){
                                Box(contentAlignment=Alignment.Center){
                                    Text(
                                        "A",
                                        color=Ivory,
                                        style=MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily=FontFamily.Serif,
                                            fontSize=30.sp
                                        )
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){
                                Text(
                                    "A L F R E D",
                                    color=Copper,
                                    style=MaterialTheme.typography.labelSmall.copy(letterSpacing=2.5.sp)
                                )
                                Text(
                                    "Il cinema, guardato da vicino",
                                    style=MaterialTheme.typography.titleLarge,
                                    color=Ivory,
                                    maxLines=1,
                                    overflow=TextOverflow.Ellipsis
                                )
                                Text(
                                    if(state.ready)"${state.modelName.uppercase()} · MODELLO LOCALE PRONTO" else state.status.uppercase(),
                                    color=if(state.ready)Color(0xFF9FB79C)else Muted,
                                    style=MaterialTheme.typography.labelSmall,
                                    maxLines=1,
                                    overflow=TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick={showSettings=true}){
                                Icon(Icons.Default.Settings,contentDescription="Impostazioni",tint=Copper)
                            }
                        }
                        Divider(color=Copper.copy(alpha=.35f),thickness=1.dp)
                        Divider(color=FineLine.copy(alpha=.8f),thickness=1.dp)
                    }
                }
            },
            bottomBar={
                AlfredBottomNavigation(
                    selectedIndex = tab,
                    onSelect = { selectedTab ->
                    showUpcoming=false
                    showFilmSuggestions=false
                    if(selectedTab==3)dialogueMode="free"
                    tab = selectedTab
                }
                )
            }
        ){pad->
            Box(Modifier.fillMaxSize().padding(pad)){
                CinemaBackdrop(Modifier.matchParentSize())
                when{
                    showSettings->SettingsScreen(
                        state,token,{token=it},{vm.saveToken(token)},{vm.downloadModel()},{vm.loadModel()},
                        downloadExperimental={vm.downloadExperimentalModel()},
                        downloadGemma={vm.downloadGemmaModel()},
                        useStandardModel={vm.useStandardModel()},
                        online={vm.setOnline(it)},
                        onBack={showSettings=false},onTutorial={showSettings=false;showOnboarding=true},Modifier.fillMaxSize()
                    )
                    showUpcoming->UpcomingRecommendationsScreen(
                        state,
                        onRefresh={vm.loadUpcomingRecommendations(forceRefresh=true)},
                        onBack={showUpcoming=false},
                        onOpenSettings={showUpcoming=false;showSettings=true},
                        modifier=Modifier.fillMaxSize()
                    )
                    showFilmSuggestions->FilmRecommendationsScreen(
                        state,
                        onSearch={filters->vm.findFilmSuggestions(filters)},
                        onBack={showFilmSuggestions=false},
                        onOpenSettings={showFilmSuggestions=false;showSettings=true},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==0->HomeScreen(
                        state,
                        onLoadDailyPoster={title,year->vm.findDailyFilmPoster(title,year)},
                        onOpenArchive={tab=1},
                        onOpenNotebook={tab=2},
                        onOpenDialogue={prompt->input=prompt;dialogueMode="free";tab=3},
                        onOpenCourse={tab=4},
                        onOpenStreaming={query->tab=5;if(query.isNotBlank())vm.findStreaming(query)},
                        onOpenUpcoming={showUpcoming=true;vm.loadUpcomingRecommendations(forceRefresh=true)},
                        onOpenFilmSuggestions={showFilmSuggestions=true},
                        onResumeFilm={filmId->discussionFilmId=filmId;dialogueMode="film";tab=3},
                        onResumeDialogue={dialogueMode="free";tab=3},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==1->ArchiveScreen(
                        state,
                        onAdd={showFilmSearch=true},
                        onEdit={editingFilm=it},
                        onDelete={vm.deleteFilm(it)},
                        onDiscuss={discussionFilmId=it;dialogueMode="film";tab=3},
                        Modifier.fillMaxSize()
                    )
                    tab==2->ViewingNotesScreen(state,onSave={filmId,note->vm.saveFilmNote(filmId,note)},onDelete={filmId,noteId->vm.deleteFilmNote(filmId,noteId)},Modifier.fillMaxSize())
                    tab==3->if(dialogueMode=="free"){
                        ChatScreen(
                            state,input,{input=it},{
                                val question=input.trim()
                                val matchingFilm=state.films.firstOrNull{
                                    it.title.length>=4 && question.contains(it.title,ignoreCase=true)
                                }
                                if(matchingFilm!=null){
                                    discussionFilmId=matchingFilm.id
                                    dialogueMode="film"
                                    vm.discussFilm(matchingFilm.id,question)
                                }else{
                                    vm.send(question)
                                }
                                input=""
                            },{vm.clearChat()},
                            films=state.films,
                            onStartFilmDiscussion={filmId->discussionFilmId=filmId;dialogueMode="film"},
                            modifier=Modifier.fillMaxSize()
                        )
                    }else{
                        DiscussionScreen(state,discussionFilmId,{discussionFilmId=it},onSend={id,q->vm.discussFilm(id,q)},Modifier.fillMaxSize())
                    }
                    tab==4->CourseScreen(state,onComplete={vm.completeLesson(it)},Modifier.fillMaxSize())
                    else->StreamingScreen(state,onSearch={vm.findStreaming(it)},Modifier.fillMaxSize())
                }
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
        if(showOnboarding)OnboardingDialog(
            onDismiss=closeOnboarding,
            onFinish=closeOnboarding
        )
    }
}

@Composable
private fun NoirPageHeader(
    eyebrow:String,
    title:String,
    subtitle:String,
    modifier:Modifier=Modifier,
    stamp:String="01"
){
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ){
        Text(
            eyebrow,
            color = Copper,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            title,
            color = Ivory,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            subtitle,
            color = Muted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(5.dp))
        Divider(color = FineLine.copy(alpha = 0.8f), thickness = 1.dp)
    }
}

@Composable
private fun CinemaBackdrop(modifier:Modifier=Modifier){
    Canvas(modifier.fillMaxSize()){
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    AlfredPalette.Charcoal,
                    Color(0xFF101014),
                    AlfredPalette.Charcoal
                )
            )
        )
        // Very restrained burgundy light: the atmosphere stays in the background.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    AlfredPalette.Burgundy.copy(alpha = 0.12f),
                    AlfredPalette.Burgundy.copy(alpha = 0.035f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.04f, size.height * 0.08f),
                radius = size.maxDimension * 0.82f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    AlfredPalette.AntiqueGold.copy(alpha = 0.035f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.96f, size.height * 0.90f),
                radius = size.maxDimension * 0.66f
            )
        )
    }
}

/**
 * Small native Markdown renderer for Alfred's local model output.
 * Supports headings, bold/italic emphasis, bullets and numbered paragraphs
 * without adding a heavyweight rendering dependency to the phone.
 */
@Composable
private fun AlfredFormattedMessage(
    text:String,
    color:Color,
    modifier:Modifier=Modifier
){
    val formatted=remember(text,color){
        buildAnnotatedString{
            val lines=text.replace("\r\n","\n").split("\n")
            lines.forEachIndexed{index,rawLine->
                val trimmed=rawLine.trim()
                when{
                    trimmed.isBlank()->Unit
                    trimmed.matches(Regex("[-_*]{3,}"))->Unit
                    trimmed.startsWith("#")->{
                        val heading=trimmed.trimStart('#',' ','\t').trim().trim('*').trim()
                        if(heading.isNotBlank()){
                            withStyle(SpanStyle(color=Copper,fontWeight=FontWeight.Bold,fontSize=18.sp)){
                                append(heading)
                            }
                        }
                    }
                    else->appendInlineMarkdown(trimmed)
                }
                if(index<lines.lastIndex)append("\n")
            }
        }
    }
    Text(
        text=formatted,
        modifier=modifier,
        color=color,
        style=MaterialTheme.typography.bodyLarge.copy(fontSize=17.sp,lineHeight=29.sp)
    )
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendInlineMarkdown(source:String){
    val token=Regex("""\*\*(.+?)\*\*|(?<!\*)\*([^*]+?)\*(?!\*)""")
    var cursor=0
    token.findAll(source).forEach{match->
        if(match.range.first>cursor)append(source.substring(cursor,match.range.first))
        val bold=match.groups[1]?.value
        val italic=match.groups[2]?.value
        when{
            bold!=null->withStyle(SpanStyle(fontWeight=FontWeight.Bold)){append(bold)}
            italic!=null->withStyle(SpanStyle(fontStyle=androidx.compose.ui.text.font.FontStyle.Italic)){append(italic)}
        }
        cursor=match.range.last+1
    }
    if(cursor<source.length)append(source.substring(cursor))
}

@Composable
private fun ChatScreen(
    s:AiUiState,
    input:String,
    onInput:(String)->Unit,
    send:()->Unit,
    clear:()->Unit,
    films:List<FilmEntry>,
    onStartFilmDiscussion:(String)->Unit,
    modifier:Modifier
){
    val uriHandler=LocalUriHandler.current
    var archiveMenuOpen by remember{mutableStateOf(false)}
    var composerExpanded by remember{mutableStateOf(s.messages.none{it.role=="assistant"})}
    val hasHistory=s.messages.isNotEmpty()

    Column(modifier.fillMaxSize().padding(horizontal=13.dp,vertical=5.dp)){

        // While reading an existing conversation, keep only a compact title bar.
        if(!hasHistory){
            Row(
                Modifier.fillMaxWidth().padding(bottom=4.dp),
                horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically
            ){
                NoirPageHeader(
                    "CABINA DI PROIEZIONE / 01",
                    "La conversazione",
                    "Idee, linguaggio e storia del cinema.",
                    Modifier.weight(1f),
                    "A"
                )
                IconButton(onClick={clear();composerExpanded=true}){
                    Icon(Icons.Default.DeleteSweep,contentDescription="Nuova chat",tint=Muted)
                }
            }
        }else{
            Row(
                Modifier.fillMaxWidth().padding(start=2.dp,bottom=3.dp),
                horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically
            ){
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){
                    Text(
                        "CABINA DI PROIEZIONE / 01",
                        color=Copper,
                        style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp)
                    )
                    Text("La conversazione",color=Ivory,style=MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick={clear();composerExpanded=true}){
                    Icon(Icons.Default.DeleteSweep,contentDescription="Nuova chat",tint=Muted)
                }
            }
        }

        // The archive picker becomes a single-line control, leaving more room for the text.
        if(films.isNotEmpty()){
            Box{
                OutlinedButton(
                    onClick={archiveMenuOpen=true},
                    modifier=Modifier.fillMaxWidth().height(47.dp),
                    contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)
                ){
                    Icon(Icons.Default.Movie,contentDescription=null,tint=Copper)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Scegli un film dell'Archivio per discuterne",
                        modifier=Modifier.weight(1f),
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis
                    )
                    Text("⌄",color=Copper)
                }
                DropdownMenu(expanded=archiveMenuOpen,onDismissRequest={archiveMenuOpen=false}){
                    films.forEach{film->
                        DropdownMenuItem(
                            text={Text(if(film.year.isBlank())film.title else "${film.title} (${film.year})")},
                            onClick={archiveMenuOpen=false;onStartFilmDiscussion(film.id)}
                        )
                    }
                }
            }
        }else if(!hasHistory){
            Text(
                "Aggiungi un film all'Archivio per iniziare una conversazione dedicata.",
                color=Muted,
                style=MaterialTheme.typography.bodySmall
            )
        }

        if(!s.ready)Card(
            colors=CardDefaults.cardColors(containerColor=CardBg),
            shape=RoundedCornerShape(12.dp),
            border=BorderStroke(1.dp,FineLine)
        ){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Buonasera. Sono Alfred.",color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text(
                    "Una volta configurato il modello, potremo esplorare insieme il linguaggio, la storia e le idee del cinema.",
                    color=Ivory.copy(alpha=.78f)
                )
                if(s.downloading)LinearProgressIndicator(
                    progress={s.progress/100f},
                    modifier=Modifier.fillMaxWidth(),
                    color=Copper,
                    trackColor=FineLine
                )
                s.error?.let{Text(it,color=Color(0xFFE59B89))}
            }
        }

        // Reading area uses nearly all available vertical space.
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding=PaddingValues(top=8.dp,bottom=10.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)
        ){
            items(s.messages){line->
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment=if(line.role=="user")Alignment.End else Alignment.Start
                ){
                    Text(
                        if(line.role=="user")"TU" else "ALFRED",
                        color=if(line.role=="user")Muted else Copper,
                        style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.5.sp)
                    )
                    Surface(
                        color=if(line.role=="user")Wine else CardBg,
                        shape=RoundedCornerShape(11.dp),
                        border=BorderStroke(1.dp,if(line.role=="user")Copper.copy(alpha=.2f)else FineLine),
                        tonalElevation=0.dp
                    ){
                        AlfredFormattedMessage(
                            line.text,
                            color=Ivory,
                            modifier=Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=14.dp)
                        )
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
            if(s.busy)item{
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                    CircularProgressIndicator(modifier=Modifier.size(15.dp),strokeWidth=2.dp,color=Copper)
                    Text("Alfred sta completando la risposta…",color=Copper,style=MaterialTheme.typography.bodySmall)
                }
            }
        }

        s.error?.let{Text(it,color=Color(0xFFE59B89),style=MaterialTheme.typography.bodySmall)}

        // Keep the editor collapsed while reading; expand it only on demand.
        if(!composerExpanded){
            Surface(
                modifier=Modifier.fillMaxWidth().padding(bottom=3.dp)
                    .clickable(enabled=s.ready&&!s.busy){composerExpanded=true},
                color=CardBg,
                shape=RoundedCornerShape(12.dp),
                border=BorderStroke(1.dp,FineLine)
            ){
                Row(
                    Modifier.fillMaxWidth().heightIn(min=54.dp).padding(horizontal=14.dp,vertical=10.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(10.dp)
                ){
                    Icon(Icons.Default.Chat,contentDescription=null,tint=Copper)
                    Text(
                        if(s.busy)"Alfred sta scrivendo…" else "Scrivi una domanda o un commento",
                        modifier=Modifier.weight(1f),
                        color=Muted,
                        style=MaterialTheme.typography.bodyMedium
                    )
                    if(!s.busy)Text("＋",color=Copper,style=MaterialTheme.typography.titleLarge)
                }
            }
        }else{
            if(hasHistory){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                    TextButton(onClick={composerExpanded=false},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){
                        Text("Riduci il campo di scrittura",color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
            AlfredMessageComposer(
                value=input,
                onValueChange=onInput,
                onSend={send();composerExpanded=false},
                enabled=s.ready&&!s.busy,
                placeholder="Una scena, un'idea o una domanda…",
                modifier=Modifier.padding(bottom=3.dp)
            )
        }
    }
}

@Composable
private fun AlfredMessageComposer(
    value:String,
    onValueChange:(String)->Unit,
    onSend:()->Unit,
    enabled:Boolean,
    placeholder:String,
    modifier:Modifier=Modifier
){
    val context=LocalContext.current
    var listening by remember{mutableStateOf(false)}
    var partialText by remember{mutableStateOf("")}
    var speechNotice by remember{mutableStateOf<String?>(null)}
    val latestText by rememberUpdatedState(value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    val speechSetup=remember(context){
        val available=runCatching{SpeechRecognizer.isRecognitionAvailable(context)}.getOrDefault(false)
        if(!available){
            null to false
        }else{
            val onDevice=Build.VERSION.SDK_INT>=Build.VERSION_CODES.S &&
                runCatching{SpeechRecognizer.isOnDeviceRecognitionAvailable(context)}.getOrDefault(false)
            val recognizer=runCatching{
                if(onDevice)SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
            }.getOrElse{
                runCatching{SpeechRecognizer.createSpeechRecognizer(context)}.getOrNull()
            }
            recognizer to (onDevice && recognizer!=null)
        }
    }
    val recognizer=speechSetup.first
    val onDeviceRecognition=speechSetup.second

    DisposableEffect(recognizer){
        if(recognizer!=null){
            recognizer.setRecognitionListener(object:RecognitionListener{
                override fun onReadyForSpeech(params:Bundle?){
                    listening=true
                    speechNotice=null
                }
                override fun onBeginningOfSpeech(){
                    listening=true
                    partialText=""
                }
                override fun onRmsChanged(rmsdB:Float){}
                override fun onBufferReceived(buffer:ByteArray?){}
                override fun onEndOfSpeech(){}
                override fun onError(error:Int){
                    listening=false
                    partialText=""
                    speechNotice=when(error){
                        SpeechRecognizer.ERROR_AUDIO->"Problema con il microfono. Controlla che non sia già in uso."
                        SpeechRecognizer.ERROR_CLIENT->"La dettatura si è interrotta. Riprova."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS->"Permesso del microfono non concesso."
                        SpeechRecognizer.ERROR_NETWORK,SpeechRecognizer.ERROR_NETWORK_TIMEOUT->"Il servizio vocale non è raggiungibile. Controlla la connessione o la disponibilità del riconoscimento offline."
                        SpeechRecognizer.ERROR_NO_MATCH->"Non ho riconosciuto parole. Puoi riprovare."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY->"Il servizio vocale è occupato. Riprova tra poco."
                        SpeechRecognizer.ERROR_SERVER->"Il servizio vocale ha restituito un errore."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT->"Non ho rilevato la voce. Tocca il microfono e riprova."
                        else->"Dettatura non riuscita (codice $error)."
                    }
                }
                override fun onResults(results:Bundle?){
                    val transcript=results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if(transcript.isNotBlank()){
                        val previous=latestText
                        val combined=if(previous.isBlank())transcript else previous.trimEnd()+" "+transcript
                        latestOnValueChange(combined)
                        speechNotice="Trascrizione inserita. Puoi rileggerla e modificarla prima dell'invio."
                    }else{
                        speechNotice="Non è arrivata una trascrizione. Riprova."
                    }
                    listening=false
                    partialText=""
                }
                override fun onPartialResults(partialResults:Bundle?){
                    partialText=partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                }
                override fun onEvent(eventType:Int,params:Bundle?){}
            })
        }
        onDispose{
            runCatching{recognizer?.cancel()}
            runCatching{recognizer?.destroy()}
        }
    }

    var pendingStart by remember{mutableStateOf<(() -> Unit)?>(null)}
    val permissionLauncher=rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ){granted->
        if(granted){
            pendingStart?.invoke()
        }else{
            listening=false
            speechNotice="Per dettare un messaggio è necessario consentire l'accesso al microfono."
        }
        pendingStart=null
    }

    val requestOrStart:()->Unit={
        val startRecognition:()->Unit = start@{
            val service=recognizer
            if(service==null){
                speechNotice="Su questo dispositivo non è disponibile un servizio di riconoscimento vocale."
                return@start
            }
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,"it-IT")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
                if(onDeviceRecognition)putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                putExtra(RecognizerIntent.EXTRA_PROMPT,"Parla in italiano. La trascrizione comparirà nel campo del messaggio.")
            }
            try{
                partialText=""
                speechNotice=if(onDeviceRecognition)
                    "Riconoscimento vocale sul dispositivo."
                else
                    "Uso il servizio vocale configurato su Android."
                service.startListening(intent)
                listening=true
            }catch(error:Exception){
                listening=false
                speechNotice="Non riesco ad avviare la dettatura: ${error.message ?: "servizio non disponibile"}"
            }
        }
        if(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
            startRecognition()
        }else{
            pendingStart=startRecognition
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val toggleListening:()->Unit={
        if(listening){
            runCatching{recognizer?.stopListening()}
                .onFailure{speechNotice="Non sono riuscito a concludere la dettatura."}
        }else{
            requestOrStart()
        }
    }

    Card(
        modifier=modifier.fillMaxWidth(),
        colors=CardDefaults.cardColors(containerColor=CardBg),
        shape=RoundedCornerShape(12.dp),
        border=BorderStroke(1.dp,Copper.copy(alpha=.38f))
    ){
        Column(Modifier.fillMaxWidth().padding(9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedTextField(
                value=value,
                onValueChange=onValueChange,
                modifier=Modifier.fillMaxWidth(),
                placeholder={Text(placeholder,color=Muted)},
                maxLines=4,
                shape=RoundedCornerShape(8.dp)
            )
            if(listening){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    Text("●",color=Color(0xFFE07E70))
                    Text("Sto ascoltando…",color=Copper,style=MaterialTheme.typography.labelMedium)
                    if(partialText.isNotBlank())Text(partialText,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }else if(speechNotice!=null){
                Text(
                    speechNotice.orEmpty(),
                    color=if(speechNotice.orEmpty().startsWith("Trascrizione"))Color(0xFF9FB79C) else Muted,
                    style=MaterialTheme.typography.labelSmall
                )
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=toggleListening,enabled=enabled){
                    Icon(
                        if(listening)Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription=if(listening)"Termina dettatura" else "Detta il messaggio",
                        tint=if(listening)Color(0xFFE07E70)else Copper
                    )
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){
                    Text(if(listening)"Termina dettatura" else "Detta a Alfred",color=Ivory,style=MaterialTheme.typography.labelMedium)
                    Text("La trascrizione resta modificabile",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                FilledIconButton(
                    onClick=onSend,
                    enabled=enabled&&value.isNotBlank()
                ){
                    Icon(Icons.Default.Send,contentDescription="Invia messaggio")
                }
            }
        }
    }
}

@Composable
private fun OnboardingDialog(onDismiss:()->Unit,onFinish:()->Unit){
    var page by remember{mutableIntStateOf(0)}
    val steps=listOf(
        GuidePage(
            "01  /  CONVERSAZIONE",
            "Scrivi o parla con Alfred",
            "Puoi dialogare su cinema, regia, linguaggio, storia e interpretazioni. Non è un sistema di recensioni: è un interlocutore per ragionare sui film.",
            "Tocca il microfono per dettare in italiano. Il testo riconosciuto appare nel campo del messaggio: puoi correggerlo e solo dopo inviarlo. Il riconoscimento usa il servizio vocale Android; quando è disponibile viene preferita l'elaborazione sul dispositivo."
        ),
        GuidePage(
            "02  /  CINETECA",
            "Costruisci il tuo archivio",
            "Cerca un film nei cataloghi online e aggiungilo tra quelli visti. Alfred recupera, quando disponibili, anno, regia, sinossi, generi e altre informazioni.",
            "La valutazione e il tuo parere restano personali: puoi modificarli in seguito e non vengono sostituiti dai dati dei cataloghi."
        ),
        GuidePage(
            "03  /  TACCUINO E DIALOGO",
            "Non perdere le intuizioni",
            "Nel Taccuino annoti scene, dettagli di regia, suoni, montaggio e impressioni, anche indicando il timecode. Nel Dialogo puoi approfondire un film partendo proprio da queste note.",
            "Alfred prova a spiegare le dinamiche formali, propone letture alternative e può anche mettere in discussione un'interpretazione, senza uscire dal film selezionato."
        ),
        GuidePage(
            "04  /  IMPARARE E SCOPRIRE",
            "La tua piccola scuola di cinema",
            "Nel Corso trovi lezioni, glossario, esercizi e verifiche. In Streaming puoi cercare dove vedere un film in Italia. Nelle Impostazioni gestisci il modello locale e le funzioni online.",
            "Il modello cinematografico gira sul telefono. Le ricerche di cataloghi e piattaforme richiedono la connessione; puoi gestire l'opzione online dalle Impostazioni."
        )
    )
    val current=steps[page]
    AlertDialog(
        onDismissRequest=onDismiss,
        containerColor=CardBg,
        shape=RoundedCornerShape(12.dp),
        title={
            Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text("A L F R E D   /   GUIDA",color=Copper,style=MaterialTheme.typography.labelSmall)
                        Text("Benvenuto nel tuo cinema.",color=Ivory,style=MaterialTheme.typography.titleLarge)
                    }
                    TextButton(onClick=onDismiss){Text("Salta",color=Muted)}
                }
                Divider(color=FineLine)
            }
        },
        text={
            Column(
                Modifier.fillMaxWidth().heightIn(min=230.dp,max=350.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)
            ){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(current.eyebrow,color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
                    Spacer(Modifier.weight(1f))
                    Text("${page+1} / ${steps.size}",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                Text(current.title,color=Ivory,style=MaterialTheme.typography.headlineMedium)
                Text(current.body,color=Ivory.copy(alpha=.9f),style=MaterialTheme.typography.bodyMedium)
                Surface(color=Night,shape=RoundedCornerShape(9.dp),border=BorderStroke(1.dp,FineLine)){
                    Text(current.detail,Modifier.fillMaxWidth().padding(12.dp),color=Muted,style=MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                    steps.indices.forEach{index->
                        Box(
                            Modifier
                                .height(4.dp)
                                .weight(if(index==page)2f else 1f)
                                .background(if(index==page)Copper else FineLine,RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        },
        confirmButton={
            Button(onClick={if(page==steps.lastIndex)onFinish()else page++}){
                Text(if(page==steps.lastIndex)"Comincia" else "Continua")
            }
        },
        dismissButton={
            if(page>0)TextButton(onClick={page--}){Text("Indietro",color=Muted)}
        }
    )
}

private data class GuidePage(
    val eyebrow:String,
    val title:String,
    val body:String,
    val detail:String
)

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
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            NoirPageHeader(
                "ARCHIVIO PRIVATO / 02",
                "La tua cineteca",
                "${s.films.size} film conservati su questo dispositivo",
                Modifier.fillMaxWidth(),
                "02"
            )
            Button(onClick=onAdd,modifier=Modifier.fillMaxWidth()){
                Icon(Icons.Default.Add,contentDescription=null)
                Spacer(Modifier.width(7.dp))
                Text("Cerca film online")
            }
        }
        OutlinedTextField(value=search,onValueChange={search=it},modifier=Modifier.fillMaxWidth().padding(vertical=9.dp),singleLine=true,label={Text("Cerca titolo o regista")})
        if(films.isEmpty()){
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
                Text(if(s.films.isEmpty())"La cineteca è ancora vuota.\nAggiungi il primo film che hai visto." else "Nessun film corrisponde alla ricerca.",color=Muted)
            }
        }else LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=18.dp)){
            items(films,key={it.id}){film->
                Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(10.dp),border=BorderStroke(1.dp,FineLine)){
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
                        Card(colors=CardDefaults.cardColors(containerColor=Night),shape=RoundedCornerShape(10.dp)){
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
        NoirPageHeader(
            "NOTE DI REGIA / 03",
            "Taccuino di visione",
            "Annota ciò che noti mentre il film scorre. Ogni nota resta collegata al film e al suo timecode.",
            Modifier.fillMaxWidth(),
            "03"
        )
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
                            Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(10.dp),border=BorderStroke(1.dp,FineLine)){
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
    var composerExpanded by remember{mutableStateOf(s.filmDiscussionMessages.none{it.role=="assistant"})}
    val selected=s.films.firstOrNull{it.id==selectedFilmId} ?: s.films.firstOrNull()
    val uriHandler=LocalUriHandler.current
    val discussionMessages=if(s.filmDiscussionFilmId==selected?.id)s.filmDiscussionMessages else emptyList()
    val hasDiscussion=discussionMessages.isNotEmpty()

    Column(modifier.fillMaxSize().padding(horizontal=13.dp,vertical=5.dp)){
        if(!hasDiscussion){
            NoirPageHeader(
                "SALA DI ANALISI / 04",
                "Un confronto, non una recensione",
                "Un'analisi legata al film, ai tuoi appunti e alle tue domande.",
                Modifier.fillMaxWidth(),
                "04"
            )
        }else{
            Row(
                Modifier.fillMaxWidth().padding(start=2.dp,bottom=3.dp),
                horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically
            ){
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){
                    Text("SALA DI ANALISI / 04",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
                    Text(
                        selected?.title?.let{"La conversazione · $it"} ?: "La conversazione",
                        color=Ivory,
                        style=MaterialTheme.typography.titleLarge,
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(5.dp))
        if(s.films.isEmpty()){
            Card(colors=CardDefaults.cardColors(containerColor=CardBg),border=BorderStroke(1.dp,FineLine)){
                Text(
                    "Aggiungi prima un film alla cineteca: potrai discuterne partendo dal tuo parere e dai tuoi appunti.",
                    Modifier.padding(16.dp),color=Ivory
                )
            }
        }else{
            Box{
                OutlinedButton(
                    onClick={menuOpen=true},
                    modifier=Modifier.fillMaxWidth().height(47.dp),
                    contentPadding=PaddingValues(horizontal=12.dp,vertical=4.dp)
                ){
                    Icon(Icons.Default.Movie,contentDescription=null,tint=Copper)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        selected?.let{if(it.year.isBlank())it.title else "${it.title} (${it.year})"} ?: "Scegli un film",
                        modifier=Modifier.weight(1f),
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis
                    )
                    Text("⌄",color=Copper)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    s.films.forEach{film->
                        DropdownMenuItem(
                            text={Text(if(film.year.isBlank())film.title else "${film.title} (${film.year})")},
                            onClick={
                                onFilmSelected(film.id)
                                question=""
                                composerExpanded=true
                                menuOpen=false
                            }
                        )
                    }
                }
            }

            // The archive opinion is useful as a starting point, then yields the space to the analysis.
            if(selected!=null && !hasDiscussion){
                Card(
                    colors=CardDefaults.cardColors(containerColor=CardBg),
                    shape=RoundedCornerShape(10.dp),
                    border=BorderStroke(1.dp,FineLine),
                    modifier=Modifier.padding(top=7.dp)
                ){
                    Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(
                            "IL TUO PUNTO DI PARTENZA",
                            color=Copper,
                            style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp),
                            fontWeight=FontWeight.Bold
                        )
                        Text(
                            selected.opinion.ifBlank{"Non hai ancora scritto un parere: puoi cominciare raccontando la tua impressione."},
                            color=Ivory,
                            style=MaterialTheme.typography.bodySmall,
                            maxLines=3,
                            overflow=TextOverflow.Ellipsis
                        )
                        if(selected.notes.isNotBlank())Text("Appunti: ${selected.notes}",color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                    }
                }
            }

            if(!hasDiscussion)Text("La conversazione",color=Copper,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=7.dp))

            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding=PaddingValues(top=7.dp,bottom=9.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)
            ){
                itemsIndexed(discussionMessages.takeLast(18),key={index,line->"$index:${line.role}"}){_,line->
                    Surface(
                        color=if(line.role=="user")Wine else CardBg,
                        shape=RoundedCornerShape(10.dp),
                        border=BorderStroke(1.dp,if(line.role=="user")Copper.copy(alpha=.2f)else FineLine)
                    ){
                        Column(Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=13.dp)){
                            Text(
                                if(line.role=="user")"TU" else "ALFRED",
                                color=if(line.role=="user")Muted else Copper,
                                style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.3.sp)
                            )
                            AlfredFormattedMessage(line.text,color=Ivory)
                            line.sources.forEach{source->
                                Text(
                                    "Fonte: ${source.title}",
                                    Modifier.clickable{runCatching{uriHandler.openUri(source.url)}},
                                    color=Copper,style=MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                if(s.busy)item{
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                        CircularProgressIndicator(modifier=Modifier.size(15.dp),strokeWidth=2.dp,color=Copper)
                        Text("Alfred sta completando l'analisi…",color=Copper,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if(!composerExpanded){
                Surface(
                    modifier=Modifier.fillMaxWidth().padding(bottom=3.dp)
                        .clickable(enabled=s.ready&&!s.busy){composerExpanded=true},
                    color=CardBg,
                    shape=RoundedCornerShape(12.dp),
                    border=BorderStroke(1.dp,FineLine)
                ){
                    Row(
                        Modifier.fillMaxWidth().heightIn(min=54.dp).padding(horizontal=14.dp,vertical=10.dp),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(10.dp)
                    ){
                        Icon(Icons.Default.Chat,contentDescription=null,tint=Copper)
                        Text(
                            if(s.busy)"Alfred sta scrivendo…" else "Continua la discussione su ${selected?.title.orEmpty()}",
                            modifier=Modifier.weight(1f),
                            color=Muted,
                            style=MaterialTheme.typography.bodyMedium,
                            maxLines=1,
                            overflow=TextOverflow.Ellipsis
                        )
                        if(!s.busy)Text("＋",color=Copper,style=MaterialTheme.typography.titleLarge)
                    }
                }
            }else{
                if(hasDiscussion){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                        TextButton(onClick={composerExpanded=false},contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)){
                            Text("Riduci il campo di scrittura",color=Muted,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                AlfredMessageComposer(
                    value=question,
                    onValueChange={question=it},
                    onSend={
                        selected?.let{onSend(it.id,question);question="";composerExpanded=false}
                    },
                    enabled=selected!=null&&s.ready&&!s.busy,
                    placeholder="Quale aspetto vuoi discutere? Racconta la scena o detta la tua domanda.",
                    modifier=Modifier.padding(bottom=3.dp)
                )
            }
        }
        s.error?.let{Text(it,color=Color(0xFFE59B89),style=MaterialTheme.typography.bodySmall)}
    }
}

@Composable
private fun CourseScreen(s:AiUiState,onComplete:(String)->Unit,modifier:Modifier){
    var activeLesson by remember{mutableStateOf<CourseLesson?>(null)}
    var activeRegion by remember{mutableStateOf<CinemaMacroRegion?>(null)}
    var activeCountry by remember{mutableStateOf<CinemaCountryPath?>(null)}
    var activeCountryLesson by remember{mutableStateOf<CourseLesson?>(null)}
    val coreIds=CinemaCourse.lessons.map{it.id}.toSet()
    val completedCore=s.completedLessons.intersect(coreIds)
    val totalCore=CinemaCourse.lessons.size
    val coreCompleted=completedCore.size
    val progress=if(totalCore==0)0f else coreCompleted.toFloat()/totalCore.toFloat()
    val regionsUnlocked=totalCore>0&&coreCompleted==totalCore
    val worldLessons=WorldCinemaCourse.regions.flatMap{it.countries}.flatMap{it.lessons}
    val worldCompleted=s.completedLessons.intersect(worldLessons.map{it.id}.toSet()).size
    val worldTotal=worldLessons.size

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
        NoirPageHeader(
            "ALFRED / DIPARTIMENTO CINEMA",
            "La scuola di cinema",
            "Un percorso di studio, dai fondamentali del linguaggio alle cinematografie del mondo.",
            Modifier.fillMaxWidth(),
            "SCUOLA"
        )
        Surface(shape=RoundedCornerShape(13.dp),color=CardBg,border=BorderStroke(1.dp,Copper.copy(alpha=.55f))){
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF492B35),Color(0xFF292027),Color(0xFF17171C))))){
                Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text("PERCORSO 01 / FONDAMENTA",color=Copper,style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f))
                        Text("OBBLIGATORIO",color=Ivory.copy(alpha=.76f),style=MaterialTheme.typography.labelSmall)
                    }
                    Text("Imparare il linguaggio del cinema",color=Ivory,style=MaterialTheme.typography.headlineMedium)
                    Text("Dodici lezioni per costruire un metodo di analisi: inquadratura, fotografia, montaggio, suono, narrazione, storia e critica.",color=Ivory.copy(alpha=.88f),style=MaterialTheme.typography.bodySmall)
                    Divider(color=Copper.copy(alpha=.45f))
                    Row(verticalAlignment=Alignment.Bottom){
                        Text(coreCompleted.toString().padStart(2,'0'),color=Copper,style=MaterialTheme.typography.displaySmall.copy(fontFamily=FontFamily.Monospace))
                        Text(" / 12 LEZIONI",color=Muted,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(start=8.dp,bottom=7.dp))
                        Spacer(Modifier.weight(1f))
                        Text((progress*100).toInt().toString()+"%",color=Ivory,style=MaterialTheme.typography.titleLarge)
                    }
                    LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().height(5.dp),color=Copper,trackColor=FineLine)
                    Row(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("12 LEZIONI",color=Muted,style=MaterialTheme.typography.labelSmall)
                        Text("·",color=Copper)
                        Text("ESERCIZI E VERIFICHE",color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                }
                Text("A",Modifier.align(Alignment.BottomEnd).padding(end=13.dp,bottom=2.dp),color=Copper.copy(alpha=.075f),style=MaterialTheme.typography.displayLarge.copy(fontSize=112.sp))
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("PROGRAMMA DI BASE",color=Copper,style=MaterialTheme.typography.labelSmall)
                Text("Le 12 lezioni fondamentali",color=Ivory,style=MaterialTheme.typography.titleLarge)
            }
            Text(coreCompleted.toString()+"/12",color=Muted,style=MaterialTheme.typography.labelMedium)
        }
        CinemaCourse.lessons.forEachIndexed{index,lesson->
            val done=s.completedLessons.contains(lesson.id)
            Card(modifier=Modifier.fillMaxWidth().clickable{activeLesson=lesson},colors=CardDefaults.cardColors(containerColor=CardBg.copy(alpha=.97f)),shape=RoundedCornerShape(10.dp),border=BorderStroke(1.dp,if(done)Copper.copy(alpha=.42f)else FineLine.copy(alpha=.88f))){
                Row(Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Surface(modifier=Modifier.size(42.dp),shape=RoundedCornerShape(7.dp),color=if(done)Wine else Ink,border=BorderStroke(1.dp,if(done)Copper.copy(alpha=.5f)else FineLine)){
                        Box(contentAlignment=Alignment.Center){Text((index+1).toString().padStart(2,'0'),color=if(done)Copper else Muted,style=MaterialTheme.typography.titleMedium.copy(fontFamily=FontFamily.Monospace))}
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(lesson.unit,color=Copper,style=MaterialTheme.typography.labelSmall)
                        Text(lesson.title,color=Ivory,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleMedium)
                        Text(lesson.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(lesson.duration+" · "+lesson.level,color=Muted.copy(alpha=.9f),style=MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if(done)"✓" else "→",color=if(done)Copper else Muted,style=MaterialTheme.typography.titleLarge)
                }
            }
        }

        Surface(color=Color(0xFF211B20),shape=RoundedCornerShape(10.dp),border=BorderStroke(1.dp,Copper.copy(alpha=.28f))){
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                Text("ATLANTE DEL CINEMA",color=Copper,style=MaterialTheme.typography.labelSmall)
                Text("Le cinematografie del mondo",color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text("Cinque macroregioni · 25 percorsi nazionali · "+worldTotal+" lezioni di approfondimento.",color=Muted,style=MaterialTheme.typography.bodySmall)
                if(regionsUnlocked){
                    Text(worldCompleted.toString()+" / "+worldTotal+" lezioni avanzate completate",color=Copper,style=MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(progress={if(worldTotal==0)0f else worldCompleted.toFloat()/worldTotal},modifier=Modifier.fillMaxWidth().height(4.dp),color=Copper,trackColor=FineLine)
                }else{
                    Text("I percorsi internazionali si aprono dopo il completamento delle 12 lezioni fondamentali.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        if(!regionsUnlocked){
            Surface(color=Wine.copy(alpha=.30f),shape=RoundedCornerShape(9.dp),border=BorderStroke(1.dp,Copper.copy(alpha=.23f))){
                Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("Ⅱ",color=Copper,style=MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(10.dp))
                    Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text("ATLANTE IN ATTESA DI SBLOCCO",color=Copper,style=MaterialTheme.typography.labelSmall)
                        Text("Supera le verifiche di tutte le 12 lezioni per accedere alle scuole nazionali.",color=Muted,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }else Text("ATLANTE SBLOCCATO",color=Color(0xFF9FC6A4),style=MaterialTheme.typography.labelSmall)

        WorldCinemaCourse.regions.forEachIndexed{index,region->
            val regionLessons=region.countries.flatMap{it.lessons}
            val regionDone=s.completedLessons.intersect(regionLessons.map{it.id}.toSet()).size
            Card(modifier=Modifier.fillMaxWidth().then(if(regionsUnlocked)Modifier.clickable{activeRegion=region}else Modifier),colors=CardDefaults.cardColors(containerColor=CardBg.copy(alpha=.97f)),shape=RoundedCornerShape(10.dp),border=BorderStroke(1.dp,if(regionsUnlocked)Copper.copy(alpha=.38f)else FineLine.copy(alpha=.78f))){
                Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically){
                    Text((index+1).toString().padStart(2,'0'),color=Copper.copy(alpha=if(regionsUnlocked)1f else .56f),style=MaterialTheme.typography.headlineMedium.copy(fontFamily=FontFamily.Monospace))
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(region.title,color=Ivory,style=MaterialTheme.typography.titleMedium)
                        Text(region.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
                        Text(region.countries.size.toString()+" SCUOLE NAZIONALI · "+regionDone+"/"+regionLessons.size+" LEZIONI",color=Copper,style=MaterialTheme.typography.labelSmall)
                    }
                    Text(if(regionsUnlocked)"→" else "LOCK",color=if(regionsUnlocked)Copper else Muted,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    activeLesson?.let{lesson->
        CourseLessonDialog(lesson=lesson,completed=s.completedLessons.contains(lesson.id),onClose={activeLesson=null},onComplete={onComplete(lesson.id);activeLesson=null})
    }
    activeRegion?.let{region->
        CinemaRegionDialog(region=region,onClose={activeRegion=null},onCountry={country->activeRegion=null;activeCountry=country})
    }
    activeCountry?.let{country->
        CinemaCountryDialog(country=country,completedIds=s.completedLessons,onClose={activeCountry=null},onLesson={lesson->activeCountry=null;activeCountryLesson=lesson})
    }
    activeCountryLesson?.let{lesson->
        CourseLessonDialog(lesson=lesson,completed=s.completedLessons.contains(lesson.id),onClose={activeCountryLesson=null},onComplete={onComplete(lesson.id);activeCountryLesson=null})
    }
}

@Composable
private fun CinemaRegionDialog(region:CinemaMacroRegion,onClose:()->Unit,onCountry:(CinemaCountryPath)->Unit){
    AlertDialog(
        onDismissRequest=onClose,containerColor=CardBg,
        title={Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("ATLANTE DEL CINEMA",color=Copper,style=MaterialTheme.typography.labelSmall)
            Text(region.title,color=Ivory,style=MaterialTheme.typography.headlineMedium)
            Text(region.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
        }},
        text={Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text(region.overview,color=Ivory.copy(alpha=.88f),style=MaterialTheme.typography.bodySmall)
            Divider(color=FineLine)
            region.countries.forEachIndexed{index,country->
                Card(modifier=Modifier.fillMaxWidth().clickable{onCountry(country)},colors=CardDefaults.cardColors(containerColor=Night),shape=RoundedCornerShape(8.dp),border=BorderStroke(1.dp,FineLine)){
                    Row(Modifier.fillMaxWidth().padding(11.dp),verticalAlignment=Alignment.CenterVertically){
                        Text((index+1).toString().padStart(2,'0'),color=Copper,style=MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                            Text(country.name,color=Ivory,fontWeight=FontWeight.SemiBold)
                            Text(country.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
                            Text(country.lessons.size.toString()+" LEZIONI",color=Copper,style=MaterialTheme.typography.labelSmall)
                        }
                        Text("→",color=Copper)
                    }
                }
            }
        }},
        confirmButton={TextButton(onClick=onClose){Text("Chiudi")}}
    )
}

@Composable
private fun CinemaCountryDialog(
    country:CinemaCountryPath,
    completedIds:Set<String>,
    onClose:()->Unit,
    onLesson:(CourseLesson)->Unit
){
    val done=country.lessons.count{completedIds.contains(it.id)}
    val progress=if(country.lessons.isEmpty())0f else done.toFloat()/country.lessons.size
    AlertDialog(
        onDismissRequest=onClose,
        containerColor=CardBg,
        title={Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text("SCUOLA NAZIONALE / ATLANTE",color=Copper,style=MaterialTheme.typography.labelSmall)
            Text(country.name,color=Ivory,style=MaterialTheme.typography.headlineMedium)
            Text(country.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
            Text(done.toString()+" / "+country.lessons.size+" LEZIONI COMPLETATE",color=Copper,style=MaterialTheme.typography.labelSmall)
            LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().padding(top=3.dp).height(4.dp),color=Copper,trackColor=FineLine)
        }},
        text={
            Column(Modifier.heightIn(max=550.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("IL PERCORSO",color=Copper,style=MaterialTheme.typography.labelSmall)
                country.lessons.forEachIndexed{index,lesson->
                    val isDone=completedIds.contains(lesson.id)
                    Card(
                        modifier=Modifier.fillMaxWidth().clickable{onLesson(lesson)},
                        colors=CardDefaults.cardColors(containerColor=Night),
                        shape=RoundedCornerShape(8.dp),
                        border=BorderStroke(1.dp,if(isDone)Copper.copy(alpha=.40f)else FineLine)
                    ){
                        Row(Modifier.fillMaxWidth().padding(11.dp),verticalAlignment=Alignment.CenterVertically){
                            Text((index+1).toString().padStart(2,'0'),color=Copper,style=MaterialTheme.typography.titleMedium.copy(fontFamily=FontFamily.Monospace))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                Text(lesson.title,color=Ivory,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleSmall)
                                Text(lesson.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                                Text(lesson.duration+" · "+lesson.level,color=Muted,style=MaterialTheme.typography.labelSmall)
                            }
                            Text(if(isDone)"✓" else "→",color=if(isDone)Copper else Muted)
                        }
                    }
                }
                Text("Ogni unità contiene quadro storico, autori e opere, analisi del linguaggio, lessico, esercizio e verifica.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton={TextButton(onClick=onClose){Text("Chiudi")}}
    )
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
        NoirPageHeader(
            "SALA / DISTRIBUZIONE / 05",
            "Dove posso vedere questo film?",
            "Disponibilità in Italia: abbonamento, noleggio o acquisto digitale.",
            Modifier.fillMaxWidth(),
            "05"
        )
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
                    Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(9.dp),border=BorderStroke(1.dp,FineLine)){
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
    s:AiUiState,token:String,onToken:(String)->Unit,saveToken:()->Boolean,download:()->Unit,load:()->Unit,
    downloadExperimental:()->Unit,downloadGemma:()->Unit,useStandardModel:()->Unit,
    online:(Boolean)->Unit,onBack:()->Unit,onTutorial:()->Unit,modifier:Modifier
){
    val uriHandler=LocalUriHandler.current
    var savedToken by remember{mutableStateOf(token.trim())}
    var tokenSaveMessage by remember{mutableStateOf<String?>(null)}
    var tokenSaveSucceeded by remember{mutableStateOf(false)}

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start=18.dp, top=18.dp, end=18.dp, bottom=30.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)
    ){
        Row(verticalAlignment=Alignment.CenterVertically){
            NoirPageHeader(
                "SISTEMA / CONFIGURAZIONE",
                "Impostazioni",
                "Preferenze, modello locale e fonti.",
                Modifier.weight(1f),
                "06"
            )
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
                Divider(color=Muted.copy(alpha=.28f))
                Text("MODELLO INTERMEDIO · GEMMA 4 E2B",color=Copper,fontWeight=FontWeight.Bold)
                Text(
                    "Gemma 4 E2B IT · circa 2,59 GB. È una via di mezzo tra Qwen3 1.7B e 4B. Su questo Galaxy Alfred lo prova sulla CPU con XNNPACK, evitando la GPU Mali.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                Text(
                    "Prima dell'avvio controlla che ci siano almeno 2 GB di RAM disponibili. Il download richiede 3,5 GB liberi. Se il caricamento fallisce, Alfred torna automaticamente a Qwen3 1.7B; il file Gemma resta disponibile per un nuovo tentativo.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick=downloadGemma,
                    enabled=!s.downloading&&!s.busy&&s.modelName!="Gemma 4 E2B IT",
                    modifier=Modifier.fillMaxWidth()
                ){
                    Text(
                        when{
                            s.modelName=="Gemma 4 E2B IT"->"Gemma 4 E2B già attivo"
                            s.hasGemmaModel->"Attiva Gemma 4 E2B già scaricato"
                            else->"Scarica e prova Gemma 4 E2B · 2,59 GB"
                        }
                    )
                }
                if(s.hasGemmaModel&&s.modelName!="Gemma 4 E2B IT"){
                    OutlinedButton(
                        onClick=downloadGemma,
                        enabled=!s.downloading&&!s.busy,
                        modifier=Modifier.fillMaxWidth()
                    ){Text("Riprova l'avvio di Gemma già scaricato")}
                }
                if(s.modelName=="Gemma 4 E2B IT"){
                    OutlinedButton(
                        onClick=useStandardModel,
                        enabled=!s.downloading&&!s.busy,
                        modifier=Modifier.fillMaxWidth()
                    ){Text("Torna a Qwen3 1.7B")}
                }
                Divider(color=Muted.copy(alpha=.28f))
                Text("PROVA SPERIMENTALE · QWEN3 4B",color=Copper,fontWeight=FontWeight.Bold)
                Text(
                    "Un modello con circa 4 miliardi di parametri, più capace del 1.7B ma molto più pesante. Il file occupa circa 2,3 GB; per scaricarlo e preparare la cache servono almeno 3,2 GB liberi.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                Text(
                    "Alfred tenterà l'avvio sulla GPU. Se la memoria non basta, non forzerà la CPU: proverà a ripristinare Qwen3 1.7B. Il modello standard non viene cancellato.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick=downloadExperimental,
                    enabled=!s.downloading&&!s.busy&&s.modelName!="Qwen3 4B INT4 · sperimentale",
                    modifier=Modifier.fillMaxWidth()
                ){
                    Text(
                        when{
                            s.modelName=="Qwen3 4B INT4 · sperimentale"->"Qwen3 4B già attivo"
                            s.hasExperimentalModel->"Prova ad attivare Qwen3 4B"
                            else->"Scarica e prova Qwen3 4B · 2,3 GB"
                        }
                    )
                }
                if(s.hasExperimentalModel&&s.modelName!="Qwen3 4B INT4 · sperimentale"){
                    OutlinedButton(
                        onClick=downloadExperimental,
                        enabled=!s.downloading&&!s.busy,
                        modifier=Modifier.fillMaxWidth()
                    ){Text("Riprova il modello sperimentale già scaricato")}
                }
                if(s.modelName.startsWith("Qwen3 4B")){
                    OutlinedButton(
                        onClick=useStandardModel,
                        enabled=!s.downloading&&!s.busy,
                        modifier=Modifier.fillMaxWidth()
                    ){Text("Torna a Qwen3 1.7B")}
                }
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
                OutlinedTextField(
                    value=token,
                    onValueChange={
                        onToken(it)
                        tokenSaveMessage=null
                        tokenSaveSucceeded=false
                    },
                    modifier=Modifier.fillMaxWidth(),
                    label={Text("TMDB API Read Access Token")},
                    singleLine=true
                )
                Text(
                    when {
                        token.isBlank() -> "Nessun token inserito."
                        token.trim()==savedToken && savedToken.isNotBlank() -> "Token già salvato su questo dispositivo."
                        else -> "Token inserito ma non ancora salvato."
                    },
                    color=when {
                        token.isBlank() -> Muted
                        token.trim()==savedToken && savedToken.isNotBlank() -> Color(0xFF9FB79C)
                        else -> Copper
                    },
                    style=MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick={
                        if(token.isBlank()) {
                            tokenSaveSucceeded=false
                            tokenSaveMessage="Incolla prima il tuo API Read Access Token."
                        } else {
                            tokenSaveSucceeded=saveToken()
                            if(tokenSaveSucceeded) {
                                savedToken=token.trim()
                                tokenSaveMessage="Token salvato e verificato sul dispositivo."
                            } else {
                                tokenSaveMessage="Salvataggio non riuscito. Riprova."
                            }
                        }
                    },
                    modifier=Modifier.fillMaxWidth()
                ){
                    Text("Salva e verifica token")
                }
                tokenSaveMessage?.let{
                    Text(
                        it,
                        color=if(tokenSaveSucceeded)Color(0xFF9FB79C)else Color(0xFFFFB38A),
                        style=MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedButton(
                    onClick={runCatching{uriHandler.openUri("https://www.themoviedb.org/settings/api")}},
                    modifier=Modifier.fillMaxWidth()
                ){Text("Apri le impostazioni API di TMDB ↗")}
                Text(
                    "Per ottenerlo: crea un account TMDB, apri Impostazioni account → API e copia il campo «API Read Access Token» (non la vecchia API Key). Il token è facoltativo: senza di esso Alfred usa Wikidata e Wikipedia per le schede e JustWatch per la ricerca streaming.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
            }
        }
        OutlinedButton(onClick=onTutorial,modifier=Modifier.fillMaxWidth()){
            Text("Rivedi l'introduzione di Alfred")
        }
        Text("Archivio, appunti, pareri, progressi del corso e chat sono conservati localmente sul telefono. La dettatura usa il servizio vocale di Android: il testo riconosciuto viene inserito nel campo di scrittura e puoi correggerlo prima dell'invio.",color=Muted,style=MaterialTheme.typography.bodySmall)
    }
}
