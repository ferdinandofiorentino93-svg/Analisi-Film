package it.fuoricampo.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.view.View
import android.view.WindowInsetsController
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.UUID
import java.net.URL
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        window.navigationBarColor = android.graphics.Color.rgb(11, 11, 14)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        }
        setContent{AlfredApp()}
    }
}

@Composable
fun AlfredApp(vm:LocalChatViewModel=viewModel()){
    val state by vm.ui.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var token by remember{mutableStateOf(vm.tmdbToken())}

    val backupExportLauncher=rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ){uri->
        if(uri!=null){
            val result=runCatching{
                val output=context.contentResolver.openOutputStream(uri)
                    ?: error("Impossibile creare il file di backup.")
                output.bufferedWriter(Charsets.UTF_8).use{it.write(vm.exportBackup())}
            }
            Toast.makeText(
                context,
                if(result.isSuccess)"Backup Alfred esportato." else "Esportazione non riuscita: ${result.exceptionOrNull()?.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val backupImportLauncher=rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ){uri->
        if(uri!=null){
            val contentResult=runCatching{
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use{it.readText()}
                    ?: error("Impossibile leggere il file selezionato.")
            }
            val message=contentResult.fold(
                onSuccess={raw->vm.importBackup(raw)},
                onFailure={error->"Lettura del backup non riuscita: ${error.message}"}
            )
            if(message==null)token=vm.tmdbToken()
            Toast.makeText(
                context,
                message ?: "Backup ripristinato. I dati locali sono stati aggiornati.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    var input by remember{mutableStateOf("")}
    var tab by remember{mutableIntStateOf(0)}
    var showSettings by remember{mutableStateOf(false)}
    var editingFilm by remember{mutableStateOf<FilmEntry?>(null)}
    var showFilmSearch by remember{mutableStateOf(false)}
    var discussionFilmId by remember{mutableStateOf("")}
    var dialogueMode by remember{mutableStateOf("free")}
    var dialogueHub by remember{mutableStateOf(true)}
    var showDialogueFilmPicker by remember{mutableStateOf(false)}
    var requestedCourseLessonId by remember{mutableStateOf("")}
    var archiveSearchQuery by remember{mutableStateOf("")}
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
            bottomBar={
                AlfredBottomNavigation(
                    selectedIndex = tab,
                    onSelect = { selectedTab ->
                    if(selectedTab==3){
                        dialogueMode="free"
                        dialogueHub=true
                    }
                    tab = selectedTab
                }
                )
            }
        ){pad->
            Box(Modifier.fillMaxSize().padding(pad)){
                CinemaBackdrop(Modifier.matchParentSize())
                when{
                    showSettings->SettingsScreen(
                        state,token,{token=it},{vm.saveToken(token)},{vm.downloadModel()},{vm.loadModel()},{vm.setOnline(it)},
                        onBack={showSettings=false},
                        onTutorial={showSettings=false;showOnboarding=true},
                        onExportBackup={backupExportLauncher.launch("Alfred-backup.json")},
                        onImportBackup={backupImportLauncher.launch(arrayOf("application/json","text/*"))},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==0->HomeScreen(
                        state,
                        tmdbToken = token,
                        onOpenArchive={tab=1},
                        onOpenNotebook={tab=2},
                        onOpenDialogue={prompt->
                            if(!state.busy){
                                vm.startNewDialogue("free")
                                input=prompt;dialogueMode="free";dialogueHub=false;tab=3
                            }
                        },
                        onOpenCourse={tab=4},
                        onOpenStreaming={query->tab=5;if(query.isNotBlank())vm.findStreaming(query)},
                        onResumeFilm={filmId->
                            if(!state.busy){
                                vm.openOrCreateFilmDialogue(filmId)
                                discussionFilmId=filmId;dialogueMode="film";dialogueHub=false;tab=3
                            }
                        },
                        onResumeDialogue={
                            if(!state.busy){
                                val latest=state.dialogueSessions.filter{it.mode=="free"}.maxByOrNull{it.updatedAt}
                                if(latest!=null)vm.openDialogueSession(latest.id) else vm.startNewDialogue("free")
                                dialogueMode="free";dialogueHub=false;tab=3
                            }
                        },
                        onSettings={showSettings=true},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==1->ArchiveScreen(
                        s=state,
                        onAdd={showFilmSearch=true},
                        onEdit={editingFilm=it},
                        onDelete={vm.deleteFilm(it)},
                        onDiscuss={
                            if(!state.busy){
                                vm.openOrCreateFilmDialogue(it)
                                discussionFilmId=it;dialogueMode="film";dialogueHub=false;tab=3
                            }
                        },
                        onStreaming={title,type->vm.findStreaming(title,type);tab=5},
                        initialSearch=archiveSearchQuery,
                        onSearchConsumed={archiveSearchQuery=""},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==2->ViewingNotesScreen(
                        state,
                        onSave={filmId,note->vm.saveFilmNote(filmId,note)},
                        onDelete={filmId,noteId->vm.deleteFilmNote(filmId,noteId)},
                        onDeleteCourseNote={noteId->vm.deleteCourseNote(noteId)},
                        onOpenLesson={lessonId->requestedCourseLessonId=lessonId;tab=4},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==3 && dialogueHub->DialogueHubScreen(
                        state,
                        onAnalyze={showDialogueFilmPicker=true},
                        onDeepen={
                            if(!state.busy){
                                vm.startNewDialogue("free","Approfondimento")
                                input="Vorrei approfondire questo argomento cinematografico: "
                                dialogueMode="free";dialogueHub=false
                            }
                        },
                        onAdvice={
                            if(!state.busy){
                                vm.startNewDialogue("free","Consiglio cinematografico")
                                input="Vorrei un consiglio cinematografico personalizzato. Aiutami a scegliere cosa vedere."
                                dialogueMode="free";dialogueHub=false
                            }
                        },
                        onFree={
                            if(!state.busy){
                                vm.startNewDialogue("free")
                                input="";dialogueMode="free";dialogueHub=false
                            }
                        },
                        onOpenSession={sessionId->
                            val session=state.dialogueSessions.firstOrNull{it.id==sessionId}
                            if(session!=null&&!state.busy&&vm.openDialogueSession(sessionId)){
                                dialogueMode=if(session.mode=="film")"film" else "free"
                                discussionFilmId=session.filmId
                                input=""
                                dialogueHub=false
                            }
                        },
                        onRename={sessionId,title->vm.renameDialogueSession(sessionId,title)},
                        onDelete={sessionId->vm.deleteDialogueSession(sessionId)},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==3 && dialogueMode=="free"->ChatScreen(
                        state,input,{input=it},{vm.send(input);input=""},{vm.clearChat()},
                        sessionTitle=state.dialogueSessions.firstOrNull{it.id==state.activeDialogueSessionId}?.title ?: "La conversazione",
                        onBack={dialogueHub=true},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==3->DiscussionScreen(
                        state,discussionFilmId,{filmId->
                            if(!state.busy){
                                vm.openOrCreateFilmDialogue(filmId)
                                discussionFilmId=filmId
                            }
                        },onSend={id,q->vm.discussFilm(id,q)},
                        sessionTitle=state.dialogueSessions.firstOrNull{it.id==state.activeDialogueSessionId}?.title ?: "Analisi del film",
                        onBack={dialogueHub=true},
                        modifier=Modifier.fillMaxSize()
                    )
                    tab==4->CourseScreen(
                        s=state,
                        onComplete={vm.completeLesson(it)},
                        onSaveNote={lessonId,text->vm.saveCourseNote(lessonId,text)},
                        requestedLessonId=requestedCourseLessonId,
                        onLessonRequestHandled={requestedCourseLessonId=""},
                        modifier=Modifier.fillMaxSize()
                    )
                    else->StreamingScreen(
                        state,
                        onSearch={title,type->vm.findStreaming(title,type)},
                        onSaveToArchive={detail->vm.addStreamingTitleToArchive(detail)},
                        onDiscuss={filmTitle->
                            if(!state.busy){
                                vm.startNewDialogue("free","Approfondimento streaming")
                                input="Vorrei analizzare $filmTitle: temi, stile, regia e contesto."
                                dialogueMode="free";dialogueHub=false;tab=3
                            }
                        },
                        onOpenArchive={
                            archiveSearchQuery=state.streamingDetail?.title?.takeIf{it.isNotBlank()} ?: state.streamingTitle
                            tab=1
                        },
                        modifier=Modifier.fillMaxSize()
                    )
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
        if(showDialogueFilmPicker)DialogueFilmPickerDialog(
            state=state,
            onDismiss={showDialogueFilmPicker=false},
            onSelect={filmId->
                if(!state.busy){
                    vm.openOrCreateFilmDialogue(filmId)
                    discussionFilmId=filmId
                    dialogueMode="film"
                    dialogueHub=false
                    showDialogueFilmPicker=false
                    tab=3
                }
            },
            onOpenArchive={showDialogueFilmPicker=false;tab=1}
        )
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


@Composable
private fun DialogueHubScreen(
    s:AiUiState,
    onAnalyze:()->Unit,
    onDeepen:()->Unit,
    onAdvice:()->Unit,
    onFree:()->Unit,
    onOpenSession:(String)->Unit,
    onRename:(String,String)->Unit,
    onDelete:(String)->Unit,
    modifier:Modifier
){
    var renameTarget by remember{mutableStateOf<DialogueSession?>(null)}
    var renameValue by remember{mutableStateOf("")}
    var deleteTarget by remember{mutableStateOf<DialogueSession?>(null)}
    val sessions=s.dialogueSessions.sortedByDescending{it.updatedAt}

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=15.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)
    ){
        NoirPageHeader(
            "ALFRED / DIPARTIMENTO CINEMA",
            "Dialogo",
            "Analizza, approfondisci e parla di cinema con Alfred.",
            Modifier.fillMaxWidth(),
            "04"
        )
        Surface(
            color=CardBg,
            shape=RoundedCornerShape(13.dp),
            border=BorderStroke(1.dp,Copper.copy(alpha=.42f))
        ){
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("LA TUA CONVERSAZIONE SUL CINEMA",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.1.sp))
                Text("Da una scena a un'idea.",color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text(
                    "Ogni discussione ha il proprio spazio e la propria cronologia. Puoi riprendere una sessione, rinominarla o eliminarla senza modificare le altre.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
            }
        }
        Text("INIZIA UNA CONVERSAZIONE",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
        DialogueActionCard(
            "Analizza un film o una serie",
            "Temi, stile, regia e significati",
            Icons.Default.Movie,
            onAnalyze,
            enabled=!s.busy
        )
        DialogueActionCard(
            "Approfondisci un argomento",
            "Autori, generi, movimenti e teorie",
            Icons.Default.School,
            onDeepen,
            enabled=!s.busy
        )
        DialogueActionCard(
            "Chiedi un consiglio",
            "Cosa vedere e percorsi di visione",
            Icons.Default.Search,
            onAdvice,
            enabled=!s.busy
        )
        DialogueActionCard(
            "Conversazione libera",
            "Parla di cinema senza un tema prestabilito",
            Icons.Default.Chat,
            onFree,
            enabled=!s.busy
        )
        if(s.busy){
            Surface(
                modifier=Modifier.fillMaxWidth(),
                color=Wine.copy(alpha=.28f),
                shape=RoundedCornerShape(9.dp),
                border=BorderStroke(1.dp,Copper.copy(alpha=.35f))
            ){
                Row(Modifier.padding(11.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    CircularProgressIndicator(modifier=Modifier.size(18.dp),color=Copper,strokeWidth=2.dp)
                    Text("Alfred sta rispondendo. Puoi consultare l'archivio, ma le sessioni restano bloccate fino al termine della risposta.",color=Ivory,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("ARCHIVIO DELLE CONVERSAZIONI",color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text("Salvato su questo dispositivo · ${sessions.size} sessioni",color=Muted,style=MaterialTheme.typography.labelSmall)
            }
        }
        if(sessions.isEmpty()){
            Surface(
                modifier=Modifier.fillMaxWidth(),
                color=CardBg,
                shape=RoundedCornerShape(10.dp),
                border=BorderStroke(1.dp,FineLine)
            ){
                Column(
                    Modifier.fillMaxWidth().padding(15.dp),
                    verticalArrangement=Arrangement.spacedBy(4.dp)
                ){
                    Text("Nessuna conversazione salvata",color=Ivory,fontWeight=FontWeight.SemiBold)
                    Text(
                        "Quando inizi una nuova discussione, Alfred la conserverà qui. Le conversazioni precedenti restano separate.",
                        color=Muted,style=MaterialTheme.typography.bodySmall
                    )
                }
            }
        }else{
            sessions.forEach{session->
                val film=s.films.firstOrNull{it.id==session.filmId}
                DialogueSessionCard(
                    session=session,
                    relatedFilm=film?.title.orEmpty(),
                    active=session.id==s.activeDialogueSessionId,
                    onOpen={onOpenSession(session.id)},
                    onRename={
                        renameTarget=session
                        renameValue=session.title
                    },
                    onDelete={deleteTarget=session},
                    enabled=!s.busy
                )
            }
        }
    }

    renameTarget?.let{session->
        AlertDialog(
            onDismissRequest={renameTarget=null},
            containerColor=CardBg,
            title={Text("Rinomina conversazione",color=Ivory)},
            text={
                OutlinedTextField(
                    value=renameValue,
                    onValueChange={renameValue=it.take(80)},
                    modifier=Modifier.fillMaxWidth(),
                    singleLine=true,
                    label={Text("Nome della conversazione")},
                    placeholder={Text("Es. Il montaggio in Hitchcock")}
                )
            },
            confirmButton={
                TextButton(
                    onClick={
                        onRename(session.id,renameValue)
                        renameTarget=null
                    },
                    enabled=renameValue.isNotBlank()
                ){Text("Salva",color=Copper)}
            },
            dismissButton={TextButton(onClick={renameTarget=null}){Text("Annulla",color=Muted)}}
        )
    }

    deleteTarget?.let{session->
        AlertDialog(
            onDismissRequest={deleteTarget=null},
            containerColor=CardBg,
            title={Text("Eliminare la conversazione?",color=Ivory)},
            text={
                Text(
                    "La sessione «${session.title}» e i suoi messaggi verranno rimossi da questo dispositivo. L'operazione non elimina le altre conversazioni.",
                    color=Muted
                )
            },
            confirmButton={
                TextButton(
                    onClick={
                        onDelete(session.id)
                        deleteTarget=null
                    }
                ){Text("Elimina",color=Color(0xFFE59B89))}
            },
            dismissButton={TextButton(onClick={deleteTarget=null}){Text("Annulla",color=Muted)}}
        )
    }
}

@Composable
private fun DialogueSessionCard(
    session:DialogueSession,
    relatedFilm:String,
    active:Boolean,
    onOpen:()->Unit,
    onRename:()->Unit,
    onDelete:()->Unit,
    enabled:Boolean=true
){
    var menuOpen by remember(session.id){mutableStateOf(false)}
    val subtitle=when(session.mode){
        "film"->"Analisi film"+if(relatedFilm.isNotBlank())" · $relatedFilm" else ""
        else->"Conversazione libera"
    }
    val preview=session.messages.lastOrNull()?.text.orEmpty()
    Card(
        colors=CardDefaults.cardColors(containerColor=if(active)Wine.copy(alpha=.22f)else CardBg),
        shape=RoundedCornerShape(10.dp),
        border=BorderStroke(1.dp,if(active)Copper.copy(alpha=.62f)else FineLine)
    ){
        Row(
            Modifier.fillMaxWidth().padding(start=11.dp,end=4.dp,top=9.dp,bottom=9.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(9.dp)
        ){
            Icon(
                if(session.mode=="film")Icons.Default.Movie else Icons.Default.Chat,
                contentDescription=null,
                tint=Copper,
                modifier=Modifier.size(25.dp)
            )
            Column(
                Modifier.weight(1f).clickable(enabled=enabled,onClick=onOpen),
                verticalArrangement=Arrangement.spacedBy(2.dp)
            ){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    Text(
                        session.title,
                        color=Ivory,
                        fontWeight=FontWeight.SemiBold,
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis,
                        modifier=Modifier.weight(1f,false)
                    )
                    if(active){
                        Text("ATTIVA",color=Copper,style=MaterialTheme.typography.labelSmall)
                    }
                }
                Text(subtitle,color=Copper,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(
                    if(preview.isNotBlank())preview else "Conversazione non ancora iniziata",
                    color=Muted,
                    style=MaterialTheme.typography.bodySmall,
                    maxLines=2,
                    overflow=TextOverflow.Ellipsis
                )
                Text(
                    session.messages.size.toString()+" messaggi",
                    color=Muted.copy(alpha=.8f),
                    style=MaterialTheme.typography.labelSmall
                )
            }
            Box{
                IconButton(onClick={menuOpen=true},enabled=enabled,modifier=Modifier.size(40.dp)){
                    Text("⋮",color=Copper,style=MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    DropdownMenuItem(
                        text={Text("Apri conversazione")},
                        enabled=enabled,
                        onClick={menuOpen=false;onOpen()}
                    )
                    DropdownMenuItem(
                        text={Text("Rinomina")},
                        enabled=enabled,
                        onClick={menuOpen=false;onRename()}
                    )
                    DropdownMenuItem(
                        text={Text("Elimina")},
                        enabled=enabled,
                        onClick={menuOpen=false;onDelete()}
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogueActionCard(
    title:String,
    subtitle:String,
    icon:ImageVector,
    onClick:()->Unit,
    enabled:Boolean=true
){
    Card(
        modifier=Modifier.fillMaxWidth().clickable(enabled=enabled,onClick=onClick),
        colors=CardDefaults.cardColors(containerColor=CardBg),
        shape=RoundedCornerShape(11.dp),
        border=BorderStroke(1.dp,Copper.copy(alpha=.38f))
    ){
        Row(
            Modifier.fillMaxWidth().padding(horizontal=13.dp,vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)
        ){
            Icon(icon,contentDescription=null,tint=Copper,modifier=Modifier.size(29.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(title,color=Ivory,style=MaterialTheme.typography.titleMedium)
                Text(subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.ArrowForward,contentDescription=null,tint=Copper)
        }
    }
}

@Composable
private fun DialogueRecentCard(
    title:String,
    subtitle:String,
    preview:String,
    onClick:()->Unit
){
    Card(
        modifier=Modifier.fillMaxWidth().clickable(onClick=onClick),
        colors=CardDefaults.cardColors(containerColor=CardBg),
        shape=RoundedCornerShape(10.dp),
        border=BorderStroke(1.dp,FineLine)
    ){
        Row(
            Modifier.fillMaxWidth().padding(11.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(10.dp)
        ){
            Icon(Icons.Default.Chat,contentDescription=null,tint=Copper,modifier=Modifier.size(25.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text(title,color=Ivory,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(subtitle,color=Copper,style=MaterialTheme.typography.labelSmall)
                if(preview.isNotBlank())Text(preview,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.ArrowForward,contentDescription="Riprendi conversazione",tint=Copper)
        }
    }
}

@Composable
private fun DialogueFilmPickerDialog(
    state:AiUiState,
    onDismiss:()->Unit,
    onSelect:(String)->Unit,
    onOpenArchive:()->Unit
){
    AlertDialog(
        onDismissRequest=onDismiss,
        containerColor=CardBg,
        title={
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text("Analizza un film o una serie",color=Ivory,style=MaterialTheme.typography.titleLarge)
                Text("Scegli un titolo dalla tua Cineteca per iniziare una conversazione dedicata.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        },
        text={
            if(state.films.isEmpty()){
                Text("La Cineteca è ancora vuota. Aggiungi prima un film all'Archivio.",color=Ivory)
            }else{
                LazyColumn(
                    Modifier.heightIn(max=430.dp),
                    verticalArrangement=Arrangement.spacedBy(7.dp)
                ){
                    items(state.films,key={it.id}){film->
                        Card(
                            modifier=Modifier.fillMaxWidth().clickable(enabled=!state.busy){onSelect(film.id)},
                            colors=CardDefaults.cardColors(containerColor=Night),
                            shape=RoundedCornerShape(9.dp),
                            border=BorderStroke(1.dp,FineLine)
                        ){
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment=Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(10.dp)
                            ){
                                FilmPosterThumbnail(film.posterUrl,film.title,Modifier.width(42.dp).height(62.dp))
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                    Text(film.title,color=Ivory,fontWeight=FontWeight.SemiBold)
                                    Text(listOfNotNull(film.year.takeIf{it.isNotBlank()},film.director.takeIf{it.isNotBlank()}).joinToString(" · "),color=Muted,style=MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.ArrowForward,contentDescription="Seleziona",tint=Copper)
                            }
                        }
                    }
                }
            }
        },
        confirmButton={
            if(state.films.isEmpty()){
                TextButton(onClick=onOpenArchive){Text("Apri Archivio",color=Copper)}
            }else{
                TextButton(onClick=onDismiss){Text("Annulla",color=Copper)}
            }
        },
        dismissButton={
            if(state.films.isEmpty()) TextButton(onClick=onDismiss){Text("Chiudi",color=Muted)}
        }
    )
}

@Composable
private fun ChatScreen(
    s:AiUiState,
    input:String,
    onInput:(String)->Unit,
    send:()->Unit,
    clear:()->Unit,
    sessionTitle:String,
    onBack:()->Unit,
    modifier:Modifier
){
    val uriHandler=LocalUriHandler.current
    Column(modifier.fillMaxSize().padding(horizontal=15.dp,vertical=9.dp)){
        Row(
            Modifier.fillMaxWidth().padding(bottom=6.dp),
            horizontalArrangement=Arrangement.spacedBy(3.dp),
            verticalAlignment=Alignment.CenterVertically
        ){
            IconButton(onClick=onBack){
                Icon(Icons.Default.ArrowBack,contentDescription="Torna a Dialogo",tint=Copper)
            }
            NoirPageHeader(
                "CABINA DI PROIEZIONE / 01",
                sessionTitle,
                "Idee, linguaggio e storia del cinema.",
                Modifier.weight(1f),
                "A"
            )
            IconButton(onClick=clear){
                Icon(Icons.Default.DeleteSweep,contentDescription="Nuova chat",tint=Muted)
            }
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
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding=PaddingValues(vertical=12.dp),
            verticalArrangement=Arrangement.spacedBy(11.dp)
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
                        Text(line.text,Modifier.padding(horizontal=13.dp,vertical=11.dp),color=Ivory)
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
            if(s.busy)item{Text("Alfred sta preparando una risposta…",color=Copper,style=MaterialTheme.typography.bodySmall)}
        }
        s.error?.let{Text(it,color=Color(0xFFE59B89),style=MaterialTheme.typography.bodySmall)}
        AlfredMessageComposer(
            value=input,
            onValueChange=onInput,
            onSend=send,
            enabled=s.ready&&!s.busy,
            placeholder="Una scena, un'idea o una domanda…",
            modifier=Modifier.padding(bottom=5.dp)
        )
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
    onStreaming:(String,String)->Unit,
    initialSearch:String,
    onSearchConsumed:()->Unit,
    modifier:Modifier
){
    var search by remember{mutableStateOf(initialSearch)}
    LaunchedEffect(initialSearch){
        if(initialSearch.isNotBlank()){
            search=initialSearch
            onSearchConsumed()
        }
    }
    var filter by remember{mutableStateOf("Tutti")}
    var typeFilter by remember{mutableStateOf("Tutti")}
    val ratedCount=s.films.count{it.rating>0}
    val noteCount=s.films.count{it.timeline.isNotEmpty()}
    val matching=s.films.filter{film->
        search.isBlank() ||
            film.title.contains(search,true) ||
            film.director.contains(search,true) ||
            film.year.contains(search,true) ||
            film.genres.contains(search,true) ||
            film.country.contains(search,true)
    }
    val typeMatched=matching.filter{film->
        when(typeFilter){
            "Film"->film.mediaType!="tv"
            "Serie"->film.mediaType=="tv"
            else->true
        }
    }
    val films=when(filter){
        "Valutati"->typeMatched.filter{it.rating>0}
        "Con appunti"->typeMatched.filter{it.timeline.isNotEmpty()||it.notes.isNotBlank()||it.opinion.isNotBlank()}
        else->typeMatched
    }

    Column(modifier.fillMaxSize().padding(horizontal=15.dp,vertical=12.dp)){
        NoirPageHeader(
            "ARCHIVIO PRIVATO / 02",
            "La tua cineteca",
            "${s.films.size} titoli conservati su questo dispositivo",
            Modifier.fillMaxWidth(),
            "02"
        )
        Row(
            Modifier.fillMaxWidth().padding(vertical=7.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp)
        ){
            ArchiveStat("TITOLI",s.films.size.toString(),Modifier.weight(1f))
            ArchiveStat("VALUTATI",ratedCount.toString(),Modifier.weight(1f))
            ArchiveStat("CON APPUNTI",noteCount.toString(),Modifier.weight(1f))
        }
        Button(
            onClick=onAdd,
            modifier=Modifier.fillMaxWidth(),
            shape=RoundedCornerShape(11.dp),
            colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
        ){
            Icon(Icons.Default.Add,contentDescription=null)
            Spacer(Modifier.width(7.dp))
            Text("Aggiungi film o serie")
        }
        OutlinedTextField(
            value=search,
            onValueChange={search=it},
            modifier=Modifier.fillMaxWidth().padding(top=9.dp,bottom=5.dp),
            singleLine=true,
            shape=RoundedCornerShape(11.dp),
            label={Text("Cerca titolo, autore, anno o genere")},
            leadingIcon={Icon(Icons.Default.Search,contentDescription=null,tint=Copper)}
        )
        Row(
            horizontalArrangement=Arrangement.spacedBy(7.dp),
            modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom=4.dp)
        ){
            listOf("Tutti","Film","Serie").forEach{option->
                FilterChip(
                    selected=typeFilter==option,
                    onClick={typeFilter=option},
                    label={Text(option)},
                    colors=FilterChipDefaults.filterChipColors(
                        selectedContainerColor=Wine,
                        selectedLabelColor=Ivory
                    )
                )
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp),modifier=Modifier.padding(bottom=9.dp)){
            listOf("Tutti","Valutati","Con appunti").forEach{option->
                FilterChip(
                    selected=filter==option,
                    onClick={filter=option},
                    label={Text(option)},
                    colors=FilterChipDefaults.filterChipColors(
                        selectedContainerColor=Wine,
                        selectedLabelColor=Ivory
                    )
                )
            }
        }
        if(films.isEmpty()){
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Icon(Icons.Default.Movie,contentDescription=null,tint=Copper,modifier=Modifier.size(38.dp))
                    Text(
                        when{
                            s.films.isEmpty()->"La tua cineteca è ancora vuota."
                            search.isNotBlank()->"Nessun titolo corrisponde alla ricerca."
                            typeFilter=="Film"->"Non hai ancora aggiunto film."
                            typeFilter=="Serie"->"Non hai ancora aggiunto serie."
                            filter=="Valutati"->"Non hai ancora assegnato valutazioni."
                            else->"Non ci sono ancora titoli con appunti."
                        },
                        color=Ivory,style=MaterialTheme.typography.titleMedium
                    )
                    if(s.films.isEmpty()){
                        Text("Cerca un film o una serie e aggiungilo alla tua collezione personale.",color=Muted,style=MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick=onAdd){Text("Cerca un titolo")}
                    }
                }
            }
        }else{
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(bottom=5.dp)){
                Text("I TUOI TITOLI",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
                Spacer(Modifier.weight(1f))
                Text("${films.size} risultati",color=Muted,style=MaterialTheme.typography.labelSmall)
            }
            LazyColumn(
                modifier=Modifier.weight(1f),
                verticalArrangement=Arrangement.spacedBy(9.dp),
                contentPadding=PaddingValues(bottom=18.dp)
            ){
                items(films,key={it.id}){film->
                    Card(
                        colors=CardDefaults.cardColors(containerColor=CardBg),
                        shape=RoundedCornerShape(11.dp),
                        border=BorderStroke(1.dp,Copper.copy(alpha=.36f))
                    ){
                        Row(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment=Alignment.Top,
                            horizontalArrangement=Arrangement.spacedBy(11.dp)
                        ){
                            FilmPosterThumbnail(
                                film.posterUrl,
                                film.title,
                                Modifier.width(76.dp).height(112.dp)
                            )
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement=Arrangement.spacedBy(4.dp)
                            ){
                                Text(
                                    if(film.mediaType=="tv")"SERIE" else "FILM",
                                    color=Copper,
                                    style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.sp)
                                )
                                Text(
                                    film.title,
                                    color=Ivory,
                                    fontWeight=FontWeight.SemiBold,
                                    style=MaterialTheme.typography.titleMedium,
                                    maxLines=2,
                                    overflow=TextOverflow.Ellipsis
                                )
                                Text(
                                    listOfNotNull(
                                        film.year.takeIf{it.isNotBlank()},
                                        film.director.takeIf{it.isNotBlank()}?.let{
                                            (if(film.mediaType=="tv")"Creatori: " else "Regia: ")+it
                                        }
                                    ).joinToString(" · ").ifBlank{"Autori e anno da completare"},
                                    color=Muted,
                                    style=MaterialTheme.typography.bodySmall,
                                    maxLines=2,
                                    overflow=TextOverflow.Ellipsis
                                )
                                if(film.mediaType=="tv"&&(film.seasonCount>0||film.episodeCount>0||film.seriesStatus.isNotBlank())){
                                    Text(
                                        listOfNotNull(
                                            film.seasonCount.takeIf{it>0}?.let{"$it stagioni"},
                                            film.episodeCount.takeIf{it>0}?.let{"$it episodi"},
                                            seriesStatusLabel(film.seriesStatus).takeIf{it.isNotBlank()}
                                        ).joinToString(" · "),
                                        color=Copper,style=MaterialTheme.typography.labelSmall
                                    )
                                }else if(film.runtimeLabel.isNotBlank()){
                                    Text(film.runtimeLabel,color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                                if(film.rating>0){
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                        Text("★",color=Copper)
                                        Text("${film.rating}/5",color=Ivory,style=MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if(film.genres.isNotBlank()||film.country.isNotBlank()){
                                    Text(
                                        listOfNotNull(
                                            film.genres.takeIf{it.isNotBlank()},
                                            film.country.takeIf{it.isNotBlank()}
                                        ).joinToString(" · "),
                                        color=Copper,
                                        style=MaterialTheme.typography.labelSmall,
                                        maxLines=2,
                                        overflow=TextOverflow.Ellipsis
                                    )
                                }
                                if(film.synopsis.isNotBlank()){
                                    Text(
                                        film.synopsis,
                                        color=Ivory.copy(alpha=.78f),
                                        style=MaterialTheme.typography.bodySmall,
                                        maxLines=2,
                                        overflow=TextOverflow.Ellipsis
                                    )
                                }
                                if(film.timeline.isNotEmpty()){
                                    Text("${film.timeline.size} appunti nel Taccuino",color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                                Row(
                                    verticalAlignment=Alignment.CenterVertically,
                                    horizontalArrangement=Arrangement.spacedBy(1.dp)
                                ){
                                    TextButton(
                                        onClick={onDiscuss(film.id)},
                                        contentPadding=PaddingValues(horizontal=5.dp,vertical=3.dp)
                                    ){Text("Dialoga",color=Copper,style=MaterialTheme.typography.labelMedium)}
                                    TextButton(
                                        onClick={onStreaming(film.title,film.mediaType)},
                                        contentPadding=PaddingValues(horizontal=5.dp,vertical=3.dp)
                                    ){Text("Dove vederlo",color=Copper,style=MaterialTheme.typography.labelMedium)}
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick={onEdit(film)},modifier=Modifier.size(38.dp)){
                                        Icon(Icons.Default.Edit,contentDescription="Modifica scheda",tint=Copper,modifier=Modifier.size(19.dp))
                                    }
                                    IconButton(onClick={onDelete(film.id)},modifier=Modifier.size(38.dp)){
                                        Icon(Icons.Default.Delete,contentDescription="Elimina titolo",tint=Muted,modifier=Modifier.size(19.dp))
                                    }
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
private fun ArchiveStat(label:String,value:String,modifier:Modifier=Modifier){
    Surface(
        modifier=modifier,
        color=CardBg,
        shape=RoundedCornerShape(9.dp),
        border=BorderStroke(1.dp,FineLine)
    ){
        Column(Modifier.padding(horizontal=8.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(2.dp)){
            Text(value,color=Ivory,style=MaterialTheme.typography.titleLarge)
            Text(label,color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FilmPosterThumbnail(url:String,title:String,modifier:Modifier=Modifier){
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue=null,key1=url){
        value=if(url.isBlank())null else withContext(Dispatchers.IO){
            runCatching{
                val connection=URL(url).openConnection().apply{
                    connectTimeout=7000
                    readTimeout=7000
                    setRequestProperty("User-Agent","Alfred Android")
                }
                connection.getInputStream().use{stream->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Surface(
        modifier=modifier,
        color=Ink,
        shape=RoundedCornerShape(8.dp),
        border=BorderStroke(1.dp,Copper.copy(alpha=.34f))
    ){
        Box(contentAlignment=Alignment.Center){
            if(bitmap!=null){
                Image(
                    bitmap=bitmap!!,
                    contentDescription="Locandina di $title",
                    modifier=Modifier.fillMaxSize(),
                    contentScale=ContentScale.Crop
                )
            }else{
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Icon(Icons.Default.Movie,contentDescription=null,tint=Copper,modifier=Modifier.size(25.dp))
                    Text("ALFRED",color=Muted,style=MaterialTheme.typography.labelSmall,letterSpacing=1.sp)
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
    var typeFilter by remember{mutableStateOf("Tutti")}
    val visibleResults=s.filmSearchResults.filter{film->
        when(typeFilter){
            "Film"->film.mediaType!="tv"
            "Serie"->film.mediaType=="tv"
            else->true
        }
    }
    val uriHandler=LocalUriHandler.current
    AlertDialog(
        onDismissRequest=onDismiss,
        containerColor=CardBg,
        title={
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text("Cerca un film o una serie",color=Copper)
                Text("Alfred consulta i cataloghi di film e serie. Verifica titolo e anno prima di aggiungere il titolo alla tua Cineteca.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        },
        text={
            Column(Modifier.heightIn(max=570.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                OutlinedTextField(
                    value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth(),
                    singleLine=true,label={Text("Titolo del film o della serie")},
                    placeholder={Text("Titolo italiano o originale")}
                )
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    listOf("Tutti","Film","Serie").forEach{option->
                        FilterChip(
                            selected=typeFilter==option,
                            onClick={typeFilter=option},
                            label={Text(option)},
                            colors=FilterChipDefaults.filterChipColors(
                                selectedContainerColor=Wine,
                                selectedLabelColor=Ivory
                            )
                        )
                    }
                }
                Button(
                    onClick={onSearch(query)},
                    enabled=query.isNotBlank()&&!s.filmSearchLoading,
                    modifier=Modifier.fillMaxWidth()
                ){Text(if(s.filmSearchLoading)"Cerco su Internet…" else "Cerca titoli")}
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
                    items(visibleResults,key={it.id}){film->
                        Card(colors=CardDefaults.cardColors(containerColor=Night),shape=RoundedCornerShape(10.dp)){
                            Column(Modifier.fillMaxWidth().padding(11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                Text(if(film.mediaType=="tv")"SERIE" else "FILM",color=Copper,style=MaterialTheme.typography.labelSmall)
                                Text(
                                    if(film.year.isBlank())film.title else "${film.title} (${film.year})",
                                    color=Ivory,fontWeight=FontWeight.Bold
                                )
                                if(film.originalTitle.isNotBlank()&&film.originalTitle!=film.title)Text("Titolo originale: ${film.originalTitle}",color=Muted,style=MaterialTheme.typography.bodySmall)
                                if(film.director.isNotBlank())Text(
                                    (if(film.mediaType=="tv")"Creatori: " else "Regia: ")+film.director,
                                    color=Muted,style=MaterialTheme.typography.bodySmall
                                )
                                if(film.mediaType=="tv"&&(film.seasonCount>0||film.episodeCount>0||film.seriesStatus.isNotBlank())){
                                    Text(
                                        listOfNotNull(
                                            film.seasonCount.takeIf{it>0}?.let{"$it stagioni"},
                                            film.episodeCount.takeIf{it>0}?.let{"$it episodi"},
                                            seriesStatusLabel(film.seriesStatus).takeIf{it.isNotBlank()}
                                        ).joinToString(" · "),
                                        color=Copper,style=MaterialTheme.typography.labelSmall
                                    )
                                }else if(film.runtimeLabel.isNotBlank()){
                                    Text(film.runtimeLabel,color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                                if(film.overview.isNotBlank())Text(film.overview,color=Ivory.copy(alpha=.8f),style=MaterialTheme.typography.bodySmall,maxLines=4,overflow=TextOverflow.Ellipsis)
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    TextButton(onClick={runCatching{uriHandler.openUri(film.sourceUrl)}}){Text("Fonte")}
                                    Spacer(Modifier.weight(1f))
                                    Button(onClick={onAddFilm(film)},enabled=!s.filmSearchLoading){
                                        Text("Aggiungi alla Cineteca")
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

private data class NotebookNoteItem(
    val id:String,
    val text:String,
    val category:String,
    val timecode:String="",
    val createdAt:String,
    val filmId:String="",
    val filmTitle:String="",
    val lessonId:String="",
    val lessonTitle:String=""
)

@Composable
private fun ViewingNotesScreen(
    s:AiUiState,
    onSave:(String,FilmNote)->Unit,
    onDelete:(String,String)->Unit,
    onDeleteCourseNote:(String)->Unit,
    onOpenLesson:(String)->Unit,
    modifier:Modifier
){
    var selectedFilmId by remember{mutableStateOf("")}
    var menuOpen by remember{mutableStateOf(false)}
    var categoryOpen by remember{mutableStateOf(false)}
    var timecode by remember{mutableStateOf("")}
    var category by remember{mutableStateOf("Scena / momento")}
    var noteText by remember{mutableStateOf("")}
    var selectedGroup by remember{mutableStateOf("Tutte")}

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
        "Reazione personale",
        "Citazione",
        "Lezione / corso"
    )
    val selected=s.films.firstOrNull{it.id==selectedFilmId} ?: s.films.firstOrNull()
    val allLessons=(CinemaCourse.lessons+WorldCinemaCourse.regions.flatMap{it.countries}.flatMap{it.lessons})
        .associateBy{it.id}
    val filmNotes=s.films.flatMap{film->
        film.timeline.map{note->
            NotebookNoteItem(
                id=note.id,
                text=note.text,
                category=note.category,
                timecode=note.timecode,
                createdAt=note.createdAt,
                filmId=film.id,
                filmTitle=film.title
            )
        }
    }
    val courseNotes=s.courseNotes.map{note->
        val lesson=allLessons[note.lessonId]
        NotebookNoteItem(
            id=note.id,
            text=note.text,
            category="Lezione / corso",
            createdAt=note.createdAt,
            lessonId=note.lessonId,
            lessonTitle=lesson?.title ?: "Lezione non disponibile"
        )
    }
    val allNotes=(filmNotes+courseNotes).sortedByDescending{it.createdAt}
    fun groupOf(note:NotebookNoteItem):String = when{
        note.category.equals("Citazione",true)->"Citazioni"
        note.lessonId.isNotBlank()||note.category.contains("lezione",true)->"Lezioni"
        note.category.contains("domanda",true)||note.category.contains("idea",true)||note.category.contains("reazione",true)->"Idee"
        else->"Analisi"
    }
    val groupedNotes=allNotes.filter{selectedGroup=="Tutte"||groupOf(it)==selectedGroup}

    Column(modifier.fillMaxSize().padding(horizontal=14.dp,vertical=10.dp)){
        NoirPageHeader(
            "NOTE DI REGIA / 03",
            "Taccuino",
            "Appunti collegati ai film e alle lezioni della Scuola di cinema.",
            Modifier.fillMaxWidth(),
            "03"
        )
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
            NoteGroupCard(
                "Analisi",
                allNotes.count{groupOf(it)=="Analisi"},
                Icons.Default.Movie,
                selectedGroup=="Analisi",
                Modifier.weight(1f)
            ){selectedGroup=if(selectedGroup=="Analisi")"Tutte" else "Analisi"}
            NoteGroupCard(
                "Idee",
                allNotes.count{groupOf(it)=="Idee"},
                Icons.Default.Search,
                selectedGroup=="Idee",
                Modifier.weight(1f)
            ){selectedGroup=if(selectedGroup=="Idee")"Tutte" else "Idee"}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
            NoteGroupCard(
                "Citazioni",
                allNotes.count{groupOf(it)=="Citazioni"},
                Icons.Default.Chat,
                selectedGroup=="Citazioni",
                Modifier.weight(1f)
            ){selectedGroup=if(selectedGroup=="Citazioni")"Tutte" else "Citazioni"}
            NoteGroupCard(
                "Lezioni",
                allNotes.count{groupOf(it)=="Lezioni"},
                Icons.Default.School,
                selectedGroup=="Lezioni",
                Modifier.weight(1f)
            ){selectedGroup=if(selectedGroup=="Lezioni")"Tutte" else "Lezioni"}
        }
        Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=2.dp,bottom=5.dp)){
            Text(
                if(selectedGroup=="Tutte")"TUTTI GLI APPUNTI" else selectedGroup.uppercase(),
                color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.1.sp)
            )
            Spacer(Modifier.weight(1f))
            Text("${groupedNotes.size} salvati",color=Muted,style=MaterialTheme.typography.labelSmall)
            if(selectedGroup!="Tutte"){
                TextButton(onClick={selectedGroup="Tutte"},contentPadding=PaddingValues(horizontal=5.dp)){
                    Text("Mostra tutti",color=Copper,style=MaterialTheme.typography.labelSmall)
                }
            }
        }

        if(s.films.isEmpty()&&s.courseNotes.isEmpty()){
            Card(
                colors=CardDefaults.cardColors(containerColor=CardBg),
                border=BorderStroke(1.dp,FineLine),
                shape=RoundedCornerShape(10.dp)
            ){
                Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Text("Il Taccuino raccoglie anche gli appunti del Corso.",color=Ivory,style=MaterialTheme.typography.titleMedium)
                    Text(
                        "Aggiungi un film alla Cineteca per annotare scene e timecode, oppure salva un appunto direttamente da una lezione della Scuola di cinema.",
                        color=Muted,style=MaterialTheme.typography.bodySmall
                    )
                }
            }
        }else if(s.films.isNotEmpty()){
            Box{
                OutlinedButton(onClick={menuOpen=true},modifier=Modifier.fillMaxWidth()){
                    Icon(Icons.Default.Movie,contentDescription=null,tint=Copper)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        selected?.let{
                            val type=if(it.mediaType=="tv")"Serie" else "Film"
                            "$type · "+if(it.year.isBlank())it.title else "${it.title} (${it.year})"
                        } ?: "Scegli un titolo",
                        modifier=Modifier.weight(1f),
                        maxLines=1,
                        overflow=TextOverflow.Ellipsis
                    )
                    Text("⌄",color=Copper)
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    s.films.forEach{film->
                        DropdownMenuItem(
                            text={Text(
                                (if(film.mediaType=="tv")"Serie · " else "Film · ")+
                                    if(film.year.isBlank())film.title else "${film.title} (${film.year})"
                            )},
                            onClick={selectedFilmId=film.id;menuOpen=false}
                        )
                    }
                }
            }
            selected?.let{film->
                Row(
                    Modifier.fillMaxWidth().padding(top=7.dp),
                    verticalAlignment=Alignment.CenterVertically
                ){
                    Text("NUOVA ANNOTAZIONE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    Text("${film.timeline.size} note per questo titolo",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                OutlinedTextField(
                    value=timecode,
                    onValueChange={timecode=it},
                    modifier=Modifier.fillMaxWidth().padding(top=5.dp),
                    singleLine=true,
                    label={Text("Minuto / timecode")},
                    placeholder={Text("Es. 00:42:18 oppure 42:18")}
                )
                Box{
                    OutlinedButton(onClick={categoryOpen=true},modifier=Modifier.fillMaxWidth()){
                        Text(category,modifier=Modifier.weight(1f))
                        Text("⌄",color=Copper)
                    }
                    DropdownMenu(expanded=categoryOpen,onDismissRequest={categoryOpen=false}){
                        categories.forEach{value->
                            DropdownMenuItem(text={Text(value)},onClick={category=value;categoryOpen=false})
                        }
                    }
                }
                OutlinedTextField(
                    value=noteText,
                    onValueChange={noteText=it},
                    modifier=Modifier.fillMaxWidth(),
                    minLines=2,
                    maxLines=4,
                    label={Text("Cosa vuoi conservare?")},
                    placeholder={Text("Descrivi una scena, annota un'idea o trascrivi una citazione…")}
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
                    modifier=Modifier.fillMaxWidth(),
                    shape=RoundedCornerShape(10.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
                ){Text("Salva nel Taccuino")}
            }
        }else{
            Text(
                "Gli appunti delle lezioni vengono salvati dal Corso. Apri una lezione per aggiungere altre note.",
                color=Muted,style=MaterialTheme.typography.bodySmall
            )
        }

        Divider(color=Muted.copy(alpha=.35f),modifier=Modifier.padding(vertical=7.dp))
        if(groupedNotes.isEmpty()){
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                Text(
                    if(allNotes.isEmpty())"Gli appunti salvati compariranno qui."
                    else "Non ci sono appunti in questa categoria.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
            }
        }else{
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement=Arrangement.spacedBy(7.dp),
                contentPadding=PaddingValues(bottom=14.dp)
            ){
                items(groupedNotes,key={it.id}){
                    val entry=it
                    Card(
                        colors=CardDefaults.cardColors(containerColor=CardBg),
                        shape=RoundedCornerShape(10.dp),
                        border=BorderStroke(1.dp,if(entry.lessonId.isNotBlank())Copper.copy(alpha=.32f)else FineLine)
                    ){
                        Column(
                            Modifier.fillMaxWidth().padding(11.dp),
                            verticalArrangement=Arrangement.spacedBy(4.dp)
                        ){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(
                                    groupOf(entry).uppercase(),
                                    color=Copper,
                                    style=MaterialTheme.typography.labelSmall.copy(letterSpacing=.8.sp)
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick={
                                        if(entry.lessonId.isNotBlank())onDeleteCourseNote(entry.id)
                                        else onDelete(entry.filmId,entry.id)
                                    },
                                    modifier=Modifier.size(34.dp)
                                ){
                                    Icon(Icons.Default.Delete,contentDescription="Elimina appunto",tint=Muted,modifier=Modifier.size(18.dp))
                                }
                            }
                            if(entry.lessonId.isNotBlank()){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Icon(Icons.Default.School,contentDescription=null,tint=Copper,modifier=Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(entry.lessonTitle,color=Ivory,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                                }
                                Text("Corso · ${entry.category}",color=Muted,style=MaterialTheme.typography.bodySmall)
                                TextButton(
                                    onClick={onOpenLesson(entry.lessonId)},
                                    contentPadding=PaddingValues(horizontal=0.dp,vertical=1.dp)
                                ){
                                    Icon(Icons.Default.ArrowForward,contentDescription=null,modifier=Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Apri la lezione")
                                }
                            }else{
                                Text(entry.filmTitle,color=Ivory,fontWeight=FontWeight.SemiBold)
                                Text(
                                    listOfNotNull(entry.timecode.takeIf{it.isNotBlank()},entry.category).joinToString(" · "),
                                    color=Muted,style=MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(entry.text,color=Ivory.copy(alpha=.92f),style=MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteGroupCard(
    title:String,
    count:Int,
    icon:ImageVector,
    selected:Boolean,
    modifier:Modifier=Modifier,
    onClick:()->Unit
){
    Card(
        modifier=modifier.height(70.dp).clickable(onClick=onClick),
        colors=CardDefaults.cardColors(containerColor=if(selected)Wine.copy(alpha=.72f)else CardBg),
        shape=RoundedCornerShape(10.dp),
        border=BorderStroke(1.dp,if(selected)Copper else FineLine)
    ){
        Row(
            Modifier.fillMaxSize().padding(horizontal=9.dp,vertical=8.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(7.dp)
        ){
            Icon(icon,contentDescription=null,tint=Copper,modifier=Modifier.size(22.dp))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)){
                Text(title,color=Ivory,style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text("$count appunti",color=Muted,style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun seriesStatusLabel(status:String):String=when(status.trim()){
    "Returning Series"->"In corso"
    "Ended"->"Conclusa"
    "Canceled"->"Cancellata"
    "In Production"->"In produzione"
    "Pilot"->"Episodio pilota"
    "Planned"->"In preparazione"
    else->status
}

@Composable
private fun FilmEditorDialog(initial:FilmEntry?,onDismiss:()->Unit,onSave:(FilmEntry)->Unit){
    var title by remember(initial?.id){mutableStateOf(initial?.title.orEmpty())}
    var mediaType by remember(initial?.id){mutableStateOf(initial?.mediaType ?: "movie")}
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
                OutlinedTextField(value=title,onValueChange={title=it},label={Text("Titolo del film o della serie *")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    FilterChip(
                        selected=mediaType=="movie",
                        onClick={mediaType="movie"},
                        label={Text("Film")},
                        colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
                    )
                    FilterChip(
                        selected=mediaType=="tv",
                        onClick={mediaType="tv"},
                        label={Text("Serie")},
                        colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
                    )
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedTextField(value=year,onValueChange={year=it},label={Text("Anno")},modifier=Modifier.weight(1f),singleLine=true)
                    OutlinedTextField(value=director,onValueChange={director=it},label={Text(if(mediaType=="tv")"Creatori" else "Regia")},modifier=Modifier.weight(2f),singleLine=true)
                }
                initial?.takeIf{mediaType=="tv"&&(it.seasonCount>0||it.episodeCount>0||it.seriesStatus.isNotBlank())}?.let{series->
                    Text(
                        listOfNotNull(
                            series.seasonCount.takeIf{it>0}?.let{"${it} stagioni"},
                            series.episodeCount.takeIf{it>0}?.let{"${it} episodi"},
                            seriesStatusLabel(series.seriesStatus).takeIf{it.isNotBlank()}
                        ).joinToString(" · "),
                        color=Copper,style=MaterialTheme.typography.labelSmall
                    )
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
            if(title.isNotBlank()){
                val identityChanged=initial!=null&&
                    (!title.trim().equals(initial.title,true)||mediaType!=initial.mediaType)
                val updated=initial?.copy(
                    title=title.trim(),mediaType=mediaType,year=year,director=director,
                    opinion=opinion,notes=notes,rating=rating,watchedAt=watchedAt,
                    catalogId=if(identityChanged)"" else initial.catalogId,
                    sourceUrl=if(identityChanged)"" else initial.sourceUrl,
                    posterUrl=if(identityChanged)"" else initial.posterUrl,
                    genres=if(identityChanged)"" else initial.genres,
                    country=if(identityChanged)"" else initial.country,
                    synopsis=if(identityChanged)"" else initial.synopsis,
                    runtimeLabel=if(identityChanged)"" else initial.runtimeLabel,
                    seasonCount=if(identityChanged)0 else initial.seasonCount,
                    episodeCount=if(identityChanged)0 else initial.episodeCount,
                    seriesStatus=if(identityChanged)"" else initial.seriesStatus
                ) ?: FilmEntry(
                    id=UUID.randomUUID().toString(),
                    title=title.trim(),mediaType=mediaType,year=year,director=director,
                    opinion=opinion,notes=notes,rating=rating,watchedAt=watchedAt
                )
                onSave(updated)
            }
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
    sessionTitle:String,
    onBack:()->Unit,
    modifier:Modifier
){
    var menuOpen by remember{mutableStateOf(false)}
    var question by remember{mutableStateOf("")}
    val selected=s.films.firstOrNull{it.id==selectedFilmId} ?: s.films.firstOrNull()
    val uriHandler=LocalUriHandler.current
    Column(modifier.fillMaxSize().padding(horizontal=14.dp,vertical=9.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
            IconButton(onClick=onBack){
                Icon(Icons.Default.ArrowBack,contentDescription="Torna a Dialogo",tint=Copper)
            }
            NoirPageHeader(
            "SALA DI ANALISI / 04",
            sessionTitle,
            "Un'analisi che resta legata al film, ai tuoi appunti e alle tue domande.",
            Modifier.weight(1f),
            "04"
        )
        }
        Spacer(Modifier.height(9.dp))
        if(s.films.isEmpty()){
            Card(colors=CardDefaults.cardColors(containerColor=CardBg),border=BorderStroke(1.dp,FineLine)){
                Text(
                    "Aggiungi prima un film alla cineteca: potrai discuterne partendo dal tuo parere e dai tuoi appunti.",
                    Modifier.padding(16.dp),color=Ivory
                )
            }
        }else{
            Box{
                OutlinedButton(onClick={menuOpen=true},modifier=Modifier.fillMaxWidth()){
                    Text(
                        selected?.let{if(it.year.isBlank())it.title else "${it.title} (${it.year})"} ?: "Scegli un film",
                        modifier=Modifier.weight(1f)
                    )
                    Text("⌄")
                }
                DropdownMenu(expanded=menuOpen,onDismissRequest={menuOpen=false}){
                    s.films.forEach{film->
                        DropdownMenuItem(
                            text={Text(if(film.year.isBlank())film.title else "${film.title} (${film.year})")},
                            onClick={onFilmSelected(film.id);menuOpen=false}
                        )
                    }
                }
            }
            selected?.let{film->
                Card(
                    colors=CardDefaults.cardColors(containerColor=CardBg),
                    shape=RoundedCornerShape(10.dp),
                    border=BorderStroke(1.dp,FineLine),
                    modifier=Modifier.padding(top=8.dp)
                ){
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Text(
                            "IL TUO PUNTO DI PARTENZA",
                            color=Copper,
                            style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.3.sp),
                            fontWeight=FontWeight.Bold
                        )
                        Text(
                            film.opinion.ifBlank{"Non hai ancora scritto un parere: puoi cominciare raccontando la tua impressione."},
                            color=Ivory
                        )
                        if(film.notes.isNotBlank())Text("Appunti: ${film.notes}",color=Muted,style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("La conversazione",color=Copper,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(top=10.dp))
            val discussionMessages=if(s.filmDiscussionFilmId==selected?.id)s.filmDiscussionMessages else emptyList()
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding=PaddingValues(vertical=8.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)
            ){
                items(discussionMessages.takeLast(18)){line->
                    Surface(
                        color=if(line.role=="user")Wine else CardBg,
                        shape=RoundedCornerShape(10.dp),
                        border=BorderStroke(1.dp,if(line.role=="user")Copper.copy(alpha=.2f)else FineLine)
                    ){
                        Column(Modifier.fillMaxWidth().padding(11.dp)){
                            Text(
                                if(line.role=="user")"TU" else "ALFRED",
                                color=if(line.role=="user")Muted else Copper,
                                style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.3.sp)
                            )
                            Text(line.text,color=Ivory)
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
                if(s.busy)item{Text("Alfred sta riflettendo…",color=Copper)}
            }
            AlfredMessageComposer(
                value=question,
                onValueChange={question=it},
                onSend={selected?.let{onSend(it.id,question);question=""}},
                enabled=selected!=null&&s.ready&&!s.busy,
                placeholder="Quale aspetto vuoi discutere? Racconta la scena o detta la tua domanda."
            )
        }
        s.error?.let{Text(it,color=Color(0xFFE59B89),style=MaterialTheme.typography.bodySmall)}
    }
}

@Composable
private fun CourseScreen(
    s:AiUiState,
    onComplete:(String)->Unit,
    onSaveNote:(String,String)->Unit,
    requestedLessonId:String,
    onLessonRequestHandled:()->Unit,
    modifier:Modifier
){
    var activeLesson by remember{mutableStateOf<CourseLesson?>(null)}
    var activeRegion by remember{mutableStateOf<CinemaMacroRegion?>(null)}
    var activeCountry by remember{mutableStateOf<CinemaCountryPath?>(null)}
    var activeCountryLesson by remember{mutableStateOf<CourseLesson?>(null)}

    val corePaths=CinemaCourse.lessons.groupBy{it.unit}.entries.toList()
    val coreIds=CinemaCourse.lessons.map{it.id}.toSet()
    val completedCore=s.completedLessons.intersect(coreIds)
    val totalCore=CinemaCourse.lessons.size
    val coreCompleted=completedCore.size
    val progress=if(totalCore==0)0f else coreCompleted.toFloat()/totalCore.toFloat()
    val nextLesson=CinemaCourse.lessons.firstOrNull{!s.completedLessons.contains(it.id)}
        ?: CinemaCourse.lessons.lastOrNull()
    val nextPath=nextLesson?.unit.orEmpty()
    val expandedPathState=remember{mutableStateOf(nextPath.ifBlank{corePaths.firstOrNull()?.key.orEmpty()})}
    val expandedPath=expandedPathState.value
    val worldLessons=WorldCinemaCourse.regions.flatMap{it.countries}.flatMap{it.lessons}
    LaunchedEffect(requestedLessonId){
        if(requestedLessonId.isNotBlank()){
            activeLesson=(CinemaCourse.lessons+worldLessons).firstOrNull{it.id==requestedLessonId}
            onLessonRequestHandled()
        }
    }
    val worldCompleted=s.completedLessons.intersect(worldLessons.map{it.id}.toSet()).size
    val worldTotal=worldLessons.size
    val regionsUnlocked=totalCore>0&&coreCompleted==totalCore

    Column(
        modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal=15.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)
    ){
        NoirPageHeader(
            "ALFRED / DIPARTIMENTO CINEMA",
            "La scuola di cinema",
            "Percorsi guidati, lezioni ibride ed esercizi per imparare a leggere il linguaggio cinematografico.",
            Modifier.fillMaxWidth(),
            "SCUOLA"
        )

        Surface(
            shape=RoundedCornerShape(13.dp),
            color=CardBg,
            border=BorderStroke(1.dp,Copper.copy(alpha=.52f))
        ){
            Box(
                Modifier.fillMaxWidth().background(
                    Brush.linearGradient(listOf(Color(0xFF492B35),Color(0xFF292027),Color(0xFF17171C)))
                )
            ){
                Column(
                    Modifier.fillMaxWidth().padding(15.dp),
                    verticalArrangement=Arrangement.spacedBy(9.dp)
                ){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text(
                            "IL TUO PERCORSO",
                            color=Copper,
                            style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp),
                            modifier=Modifier.weight(1f)
                        )
                        Text(
                            if(regionsUnlocked)"FONDAMENTA COMPLETATE" else "PROGRAMMA FONDAMENTALE",
                            color=Ivory.copy(alpha=.76f),
                            style=MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        "Imparare il linguaggio del cinema",
                        color=Ivory,
                        style=MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        "Dall'osservazione dell'inquadratura alla scrittura di un'analisi: teoria, esempi, esercizi e verifiche.",
                        color=Ivory.copy(alpha=.86f),
                        style=MaterialTheme.typography.bodySmall
                    )
                    Divider(color=Copper.copy(alpha=.42f))
                    Row(verticalAlignment=Alignment.Bottom){
                        Text(
                            coreCompleted.toString().padStart(2,'0'),
                            color=Copper,
                            style=MaterialTheme.typography.displaySmall.copy(fontFamily=FontFamily.Monospace)
                        )
                        Text(
                            " / "+totalCore+" LEZIONI",
                            color=Muted,
                            style=MaterialTheme.typography.labelSmall,
                            modifier=Modifier.padding(start=8.dp,bottom=7.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            (progress*100).toInt().toString()+"%",
                            color=Ivory,
                            style=MaterialTheme.typography.titleLarge
                        )
                    }
                    LinearProgressIndicator(
                        progress={progress},
                        modifier=Modifier.fillMaxWidth().height(5.dp),
                        color=Copper,
                        trackColor=FineLine
                    )
                    Row(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(corePaths.size.toString()+" PERCORSI",color=Muted,style=MaterialTheme.typography.labelSmall)
                        Text("·",color=Copper)
                        Text(totalCore.toString()+" LEZIONI",color=Muted,style=MaterialTheme.typography.labelSmall)
                        Text("·",color=Copper)
                        Text("TEORIA + PRATICA",color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    "A",
                    Modifier.align(Alignment.BottomEnd).padding(end=12.dp,bottom=0.dp),
                    color=Copper.copy(alpha=.065f),
                    style=MaterialTheme.typography.displayLarge.copy(fontSize=112.sp)
                )
            }
        }

        if(nextLesson!=null&&!regionsUnlocked){
            Card(
                modifier=Modifier.fillMaxWidth().clickable{activeLesson=nextLesson},
                colors=CardDefaults.cardColors(containerColor=CardBg),
                shape=RoundedCornerShape(11.dp),
                border=BorderStroke(1.dp,Copper.copy(alpha=.48f))
            ){
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(10.dp)
                ){
                    Surface(
                        modifier=Modifier.size(42.dp),
                        color=Wine,
                        shape=RoundedCornerShape(8.dp)
                    ){
                        Box(contentAlignment=Alignment.Center){
                            Icon(Icons.Default.School,contentDescription=null,tint=Ivory)
                        }
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text("RIPRENDI IL PERCORSO",color=Copper,style=MaterialTheme.typography.labelSmall)
                        Text(nextLesson.title,color=Ivory,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(nextLesson.unit+" · "+nextLesson.duration,color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.Default.ArrowForward,contentDescription="Apri la prossima lezione",tint=Copper)
                }
            }
        }

        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("ORGANIZZAZIONE PER PERCORSI",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.1.sp))
                Text("Le fondamenta del cinema",color=Ivory,style=MaterialTheme.typography.titleLarge)
            }
            Text(coreCompleted.toString()+"/"+totalCore,color=Muted,style=MaterialTheme.typography.labelMedium)
        }

        corePaths.forEachIndexed{pathIndex,pathEntry->
            val pathTitle=pathEntry.key.substringAfter("·").trim()
            val lessons=pathEntry.value
            val pathCompleted=lessons.count{completedCore.contains(it.id)}
            val pathProgress=if(lessons.isEmpty())0f else pathCompleted.toFloat()/lessons.size
            val expanded=expandedPath==pathEntry.key
            Card(
                modifier=Modifier.fillMaxWidth(),
                colors=CardDefaults.cardColors(containerColor=CardBg),
                shape=RoundedCornerShape(11.dp),
                border=BorderStroke(1.dp,if(expanded)Copper.copy(alpha=.56f)else FineLine)
            ){
                Column(Modifier.fillMaxWidth()){
                    Row(
                        Modifier.fillMaxWidth().clickable{
                            expandedPathState.value=if(expanded)"" else pathEntry.key
                        }.padding(horizontal=12.dp,vertical=11.dp),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(10.dp)
                    ){
                        Surface(
                            modifier=Modifier.size(42.dp),
                            color=if(pathCompleted==lessons.size)Wine else Ink,
                            shape=RoundedCornerShape(8.dp),
                            border=BorderStroke(1.dp,if(expanded)Copper.copy(alpha=.5f)else FineLine)
                        ){
                            Box(contentAlignment=Alignment.Center){
                                Text(
                                    (pathIndex+1).toString().padStart(2,'0'),
                                    color=if(pathCompleted==lessons.size)Copper else Muted,
                                    style=MaterialTheme.typography.titleMedium.copy(fontFamily=FontFamily.Monospace)
                                )
                            }
                        }
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                            Text(
                                "PERCORSO "+(pathIndex+1).toString().padStart(2,'0'),
                                color=Copper,
                                style=MaterialTheme.typography.labelSmall
                            )
                            Text(pathTitle,color=Ivory,style=MaterialTheme.typography.titleMedium)
                            Text(
                                pathCompleted.toString()+"/"+lessons.size+" lezioni completate",
                                color=Muted,
                                style=MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(
                                progress={pathProgress},
                                modifier=Modifier.fillMaxWidth().padding(top=2.dp).height(3.dp),
                                color=Copper,
                                trackColor=FineLine
                            )
                        }
                        Text(
                            if(pathCompleted==lessons.size)"✓" else if(expanded)"−" else "+",
                            color=if(pathCompleted==lessons.size)Color(0xFF9FC6A4)else Copper,
                            style=MaterialTheme.typography.titleLarge
                        )
                    }
                    if(expanded){
                        Divider(color=FineLine)
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=8.dp),
                            verticalArrangement=Arrangement.spacedBy(7.dp)
                        ){
                            lessons.forEachIndexed{lessonIndex,lesson->
                                val done=completedCore.contains(lesson.id)
                                Surface(
                                    modifier=Modifier.fillMaxWidth().clickable{activeLesson=lesson},
                                    color=if(done)Wine.copy(alpha=.18f)else Night,
                                    shape=RoundedCornerShape(9.dp),
                                    border=BorderStroke(1.dp,if(done)Copper.copy(alpha=.32f)else FineLine)
                                ){
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=10.dp),
                                        verticalAlignment=Alignment.CenterVertically,
                                        horizontalArrangement=Arrangement.spacedBy(9.dp)
                                    ){
                                        Text(
                                            (lessonIndex+1).toString().padStart(2,'0'),
                                            color=Copper,
                                            style=MaterialTheme.typography.titleMedium.copy(fontFamily=FontFamily.Monospace)
                                        )
                                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                                            Text(
                                                lesson.title,
                                                color=Ivory,
                                                fontWeight=FontWeight.SemiBold,
                                                style=MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                lesson.subtitle,
                                                color=Muted,
                                                style=MaterialTheme.typography.bodySmall,
                                                maxLines=2,
                                                overflow=TextOverflow.Ellipsis
                                            )
                                            Text(
                                                lesson.duration+" · "+lesson.level,
                                                color=Muted.copy(alpha=.9f),
                                                style=MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Text(
                                            if(done)"✓" else "→",
                                            color=if(done)Color(0xFF9FC6A4)else Copper,
                                            style=MaterialTheme.typography.titleLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color=Color(0xFF211B20),
            shape=RoundedCornerShape(11.dp),
            border=BorderStroke(1.dp,Copper.copy(alpha=.32f))
        ){
            Column(
                Modifier.fillMaxWidth().padding(13.dp),
                verticalArrangement=Arrangement.spacedBy(5.dp)
            ){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text("ATLANTE DEL CINEMA",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.1.sp))
                        Text("Le cinematografie del mondo",color=Ivory,style=MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        if(regionsUnlocked)"SBLOCCATO" else "DOPO LE FONDAMENTA",
                        color=if(regionsUnlocked)Color(0xFF9FC6A4)else Muted,
                        style=MaterialTheme.typography.labelSmall
                    )
                }
                Text(
                    "Cinque macroregioni · 25 percorsi nazionali · "+worldTotal+" lezioni di approfondimento.",
                    color=Muted,
                    style=MaterialTheme.typography.bodySmall
                )
                if(regionsUnlocked){
                    Text(worldCompleted.toString()+" / "+worldTotal+" lezioni avanzate completate",color=Copper,style=MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(
                        progress={if(worldTotal==0)0f else worldCompleted.toFloat()/worldTotal},
                        modifier=Modifier.fillMaxWidth().height(4.dp),
                        color=Copper,
                        trackColor=FineLine
                    )
                }else{
                    Text(
                        "Completa le verifiche di tutti i percorsi fondamentali per accedere alle scuole nazionali.",
                        color=Muted,
                        style=MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        WorldCinemaCourse.regions.forEachIndexed{index,region->
            val regionLessons=region.countries.flatMap{it.lessons}
            val regionDone=s.completedLessons.intersect(regionLessons.map{it.id}.toSet()).size
            Card(
                modifier=Modifier.fillMaxWidth().then(
                    if(regionsUnlocked)Modifier.clickable{activeRegion=region}else Modifier
                ),
                colors=CardDefaults.cardColors(containerColor=CardBg),
                shape=RoundedCornerShape(10.dp),
                border=BorderStroke(1.dp,if(regionsUnlocked)Copper.copy(alpha=.42f)else FineLine.copy(alpha=.78f))
            ){
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment=Alignment.CenterVertically
                ){
                    Text(
                        (index+1).toString().padStart(2,'0'),
                        color=Copper.copy(alpha=if(regionsUnlocked)1f else .56f),
                        style=MaterialTheme.typography.headlineMedium.copy(fontFamily=FontFamily.Monospace)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(region.title,color=Ivory,style=MaterialTheme.typography.titleMedium)
                        Text(region.subtitle,color=Muted,style=MaterialTheme.typography.bodySmall)
                        Text(
                            region.countries.size.toString()+" SCUOLE NAZIONALI · "+regionDone+"/"+regionLessons.size+" LEZIONI",
                            color=Copper,
                            style=MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(if(regionsUnlocked)"→" else "LOCK",color=if(regionsUnlocked)Copper else Muted,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    activeLesson?.let{lesson->
        CourseLessonDialog(
            lesson=lesson,
            completed=s.completedLessons.contains(lesson.id),
            onClose={activeLesson=null},
            onComplete={onComplete(lesson.id);activeLesson=null},
            onSaveNote=onSaveNote
        )
    }
    activeRegion?.let{region->
        CinemaRegionDialog(
            region=region,
            onClose={activeRegion=null},
            onCountry={country->activeRegion=null;activeCountry=country}
        )
    }
    activeCountry?.let{country->
        CinemaCountryDialog(
            country=country,
            completedIds=s.completedLessons,
            onClose={activeCountry=null},
            onLesson={lesson->activeCountry=null;activeCountryLesson=lesson}
        )
    }
    activeCountryLesson?.let{lesson->
        CourseLessonDialog(
            lesson=lesson,
            completed=s.completedLessons.contains(lesson.id),
            onClose={activeCountryLesson=null},
            onComplete={onComplete(lesson.id);activeCountryLesson=null},
            onSaveNote=onSaveNote
        )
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
    onComplete:()->Unit,
    onSaveNote:(String,String)->Unit
){
    var answers by remember(lesson.id){mutableStateOf<Map<Int,Int>>(emptyMap())}
    var personalNote by remember(lesson.id){mutableStateOf("")}
    var noteSaved by remember(lesson.id){mutableStateOf(false)}
    var submitted by remember(lesson.id){mutableStateOf(false)}
    var stage by remember(lesson.id){mutableStateOf("STUDIA")}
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
                if(completed){
                    Text("LEZIONE COMPLETATA",color=Color(0xFF9FC6A4),style=MaterialTheme.typography.labelSmall)
                }
            }
        },
        text={
            Column(
                Modifier.heightIn(max=590.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(11.dp)
            ){
                Text(lesson.subtitle,color=Ivory,fontWeight=FontWeight.SemiBold)
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    FilterChip(
                        selected=stage=="STUDIA",
                        onClick={stage="STUDIA"},
                        label={Text("01 · Studia",maxLines=1)},
                        colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
                    )
                    FilterChip(
                        selected=stage=="APPLICA",
                        onClick={stage="APPLICA"},
                        label={Text("02 · Applica",maxLines=1)},
                        colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
                    )
                    FilterChip(
                        selected=stage=="VERIFICA",
                        onClick={stage="VERIFICA"},
                        label={Text("03 · Verifica",maxLines=1)},
                        colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
                    )
                }
                when(stage){
                    "STUDIA"->{
                        Surface(
                            color=Night,
                            shape=RoundedCornerShape(10.dp),
                            border=BorderStroke(1.dp,FineLine)
                        ){
                            Column(
                                Modifier.fillMaxWidth().padding(11.dp),
                                verticalArrangement=Arrangement.spacedBy(6.dp)
                            ){
                                Text("OBIETTIVI DI APPRENDIMENTO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                                lesson.objectives.forEachIndexed{index,objective->
                                    Row(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.Top){
                                        Text((index+1).toString().padStart(2,'0'),color=Copper,style=MaterialTheme.typography.labelSmall)
                                        Text(objective,color=Ivory.copy(alpha=.9f),style=MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        lesson.sections.forEachIndexed{index,section->
                            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text(section.heading,color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                                Text(section.body,color=Ivory,style=MaterialTheme.typography.bodyMedium)
                                if(section.example.isNotBlank()){
                                    Surface(
                                        color=Night,
                                        shape=RoundedCornerShape(9.dp),
                                        border=BorderStroke(1.dp,FineLine)
                                    ){
                                        Column(
                                            Modifier.fillMaxWidth().padding(10.dp),
                                            verticalArrangement=Arrangement.spacedBy(4.dp)
                                        ){
                                            Text("ESEMPIO",color=Copper,style=MaterialTheme.typography.labelSmall)
                                            Text(section.example,color=Muted,style=MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            if(index<lesson.sections.lastIndex)Divider(color=Muted.copy(alpha=.2f))
                        }
                        if(lesson.terms.isNotEmpty()){
                            Surface(
                                color=Color(0xFF211B20),
                                shape=RoundedCornerShape(10.dp),
                                border=BorderStroke(1.dp,Copper.copy(alpha=.25f))
                            ){
                                Column(
                                    Modifier.fillMaxWidth().padding(11.dp),
                                    verticalArrangement=Arrangement.spacedBy(7.dp)
                                ){
                                    Text("LESSICO DA RICORDARE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                                    lesson.terms.forEach{term->
                                        Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                                            Text(term.term,color=Ivory,fontWeight=FontWeight.SemiBold)
                                            Text(term.definition,color=Muted,style=MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "APPLICA"->{
                        Text("DALLA TEORIA ALL'OSSERVAZIONE",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                        Text(
                            "Metti alla prova il metodo su una scena concreta. L'esercizio è parte della lezione: non cercare subito un significato, parti dagli elementi che puoi osservare.",
                            color=Ivory,style=MaterialTheme.typography.bodySmall
                        )
                        Surface(
                            color=Night,
                            shape=RoundedCornerShape(11.dp),
                            border=BorderStroke(1.dp,Copper.copy(alpha=.4f))
                        ){
                            Column(
                                Modifier.fillMaxWidth().padding(13.dp),
                                verticalArrangement=Arrangement.spacedBy(8.dp)
                            ){
                                Text("ESERCIZIO GUIDATO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                                Text(lesson.exercise,color=Ivory,style=MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Surface(
                            color=Color(0xFF211B20),
                            shape=RoundedCornerShape(10.dp),
                            border=BorderStroke(1.dp,Copper.copy(alpha=.32f))
                        ){
                            Column(
                                Modifier.fillMaxWidth().padding(11.dp),
                                verticalArrangement=Arrangement.spacedBy(7.dp)
                            ){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Icon(Icons.Default.Edit,contentDescription=null,tint=Copper,modifier=Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("IL TUO TACCUINO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    "Collega un'osservazione direttamente a questa lezione. La ritroverai nel Taccuino, nella categoria Lezioni.",
                                    color=Muted,style=MaterialTheme.typography.bodySmall
                                )
                                OutlinedTextField(
                                    value=personalNote,
                                    onValueChange={personalNote=it;noteSaved=false},
                                    modifier=Modifier.fillMaxWidth(),
                                    minLines=2,
                                    maxLines=4,
                                    label={Text("Appunto personale")}
                                )
                                Button(
                                    onClick={
                                        val clean=personalNote.trim()
                                        if(clean.isNotBlank()){
                                            onSaveNote(lesson.id,clean)
                                            personalNote=""
                                            noteSaved=true
                                        }
                                    },
                                    enabled=personalNote.isNotBlank(),
                                    modifier=Modifier.fillMaxWidth(),
                                    colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
                                ){Text("Salva nel Taccuino")}
                                if(noteSaved)Text("Appunto collegato alla lezione e salvato.",color=Color(0xFF9FC6A4),style=MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text("Prima della verifica",color=Ivory,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleMedium)
                        Text(
                            "Rileggi gli esempi della sezione Studio e prova a formulare una risposta con elementi visivi o sonori precisi. Quando sei pronto, passa alla verifica.",
                            color=Muted,style=MaterialTheme.typography.bodySmall
                        )
                    }
                    "VERIFICA"->{
                        Text("VERIFICA DI APPRENDIMENTO",color=Copper,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                        Text(
                            "Rispondi a tutte le domande. Per superare la lezione devi rispondere correttamente ad almeno "+
                                requiredCorrect+" domande su "+lesson.questions.size+".",
                            color=Muted,style=MaterialTheme.typography.bodySmall
                        )
                        lesson.questions.forEachIndexed{questionIndex,question->
                            Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                                Text(
                                    (questionIndex+1).toString()+". "+question.question,
                                    color=Ivory,fontWeight=FontWeight.SemiBold
                                )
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
                                        fontWeight=FontWeight.Bold,
                                        style=MaterialTheme.typography.labelSmall
                                    )
                                    Text(question.explanation,color=Muted,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                            if(questionIndex<lesson.questions.lastIndex)Divider(color=FineLine.copy(alpha=.45f))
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
                }
            }
        },
        confirmButton={
            when{
                completed->TextButton(onClick=onClose){Text("Chiudi")}
                stage=="STUDIA"->Button(onClick={stage="APPLICA"}){Text("Passa all'esercizio")}
                stage=="APPLICA"->Button(onClick={stage="VERIFICA"}){Text("Vai alla verifica")}
                passed->Button(onClick=onComplete){Text("Completa lezione")}
                else->Button(
                    onClick={submitted=true},
                    enabled=answers.size==lesson.questions.size
                ){Text(if(submitted)"Riprova verifica" else "Correggi verifica")}
            }
        },
        dismissButton={
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                if(stage!="STUDIA"&&!completed){
                    TextButton(onClick={stage=if(stage=="VERIFICA")"APPLICA" else "STUDIA"}){
                        Text("Indietro")
                    }
                }
                if(!completed)TextButton(onClick=onClose){Text("Chiudi")}
            }
        }
    )
}


@Composable
private fun StreamingScreen(
    s:AiUiState,
    onSearch:(String,String)->Unit,
    onSaveToArchive:(StreamingTitleDetail)->Boolean,
    onDiscuss:(String)->Unit,
    onOpenArchive:()->Unit,
    modifier:Modifier
){
    val context=LocalContext.current
    val prefs=remember{
        context.getSharedPreferences("alfred_streaming",android.content.Context.MODE_PRIVATE)
    }
    var title by remember(s.streamingTitle){mutableStateOf(s.streamingTitle)}
    var watchlist by remember{
        mutableStateOf(prefs.getStringSet("watchlist",emptySet())?.toList().orEmpty())
    }
    var recentSearches by remember{
        mutableStateOf(prefs.getStringSet("recent_searches",emptySet())?.toList().orEmpty())
    }
    var filter by remember{mutableStateOf("Tutti")}
    var mediaType by remember(s.streamingMediaType){mutableStateOf(s.streamingMediaType)}
    var archiveFeedback by remember(s.streamingDetail?.catalogId){mutableStateOf("")}
    val uriHandler=LocalUriHandler.current

    fun persist(key:String,values:List<String>){
        prefs.edit().putStringSet(key,values.toSet()).apply()
    }
    val runSearch:(String)->Unit={raw->
        val clean=raw.trim()
        if(clean.isNotBlank()){
            title=clean
            recentSearches=(listOf(clean)+recentSearches.filterNot{it.equals(clean,true)}).take(6)
            persist("recent_searches",recentSearches)
            filter="Tutti"
            onSearch(clean,mediaType)
        }
    }
    val isShowingResults=s.streamingTitle.isNotBlank() || s.streamingLoading || s.streamingError!=null
    val hasProviderBreakdown=s.streamingResults.any{!it.title.contains("justwatch",true)}
    val filteredResults=s.streamingResults.filter{source->
        when(filter){
            "Gratuito"->source.extract.contains("gratuito",true)&&!source.extract.contains("pubblicità",true)
            "Con pubblicità"->source.extract.contains("pubblicità",true)
            "Abbonamento"->source.extract.contains("abbonamento",true)
            "Noleggio"->source.extract.contains("noleggio",true)
            "Acquisto"->source.extract.contains("acquisto",true)
            else->true
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=15.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)
    ){
        if(isShowingResults){
            NoirPageHeader(
                "DIPARTIMENTO CINEMA / 06",
                "Risultati",
                "Dove vedere film e serie in Italia.",
                Modifier.fillMaxWidth(),
                "06"
            )
        }else{
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text("SALA / DISTRIBUZIONE",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.4.sp))
                    Text("Streaming",color=Ivory,style=MaterialTheme.typography.headlineMedium)
                    Text("Scheda del titolo, provider e disponibilità in Italia.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }
                Text("▣",color=Copper,style=MaterialTheme.typography.displaySmall)
            }
        }

        OutlinedTextField(
            value=title,
            onValueChange={title=it},
            modifier=Modifier.fillMaxWidth(),
            singleLine=true,
            shape=RoundedCornerShape(12.dp),
            label={Text(if(mediaType=="tv")"Cerca una serie" else "Cerca un film")},
            placeholder={Text(if(mediaType=="tv")"Es. The Bear" else "Es. La Dolce Vita")}
        )
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
            FilterChip(
                selected=mediaType=="movie",
                onClick={mediaType="movie"},
                label={Text("Film")},
                colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
            )
            FilterChip(
                selected=mediaType=="tv",
                onClick={mediaType="tv"},
                label={Text("Serie TV")},
                colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Wine,selectedLabelColor=Ivory)
            )
        }
        Button(
            onClick={runSearch(title)},
            enabled=title.isNotBlank()&&!s.streamingLoading,
            modifier=Modifier.fillMaxWidth(),
            shape=RoundedCornerShape(11.dp),
            colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
        ){
            Icon(Icons.Default.Search,contentDescription=null)
            Spacer(Modifier.width(7.dp))
            Text(if(s.streamingLoading)"Verifico le piattaforme…" else "Cerca dove vederlo")
        }

        if(s.streamingLoading){
            LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=Copper,trackColor=FineLine)
        }
        s.streamingError?.let{message->
            Surface(
                color=CardBg,
                shape=RoundedCornerShape(10.dp),
                border=BorderStroke(1.dp,FineLine)
            ){
                Text(message,Modifier.fillMaxWidth().padding(12.dp),color=Muted,style=MaterialTheme.typography.bodySmall)
            }
        }

        if(isShowingResults){
            if(s.streamingTitle.isNotBlank()){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                        Text(if(s.streamingMediaType=="tv")"SERIE TV · DISPONIBILITÀ IN ITALIA" else "FILM · DISPONIBILITÀ IN ITALIA",color=Copper,style=MaterialTheme.typography.labelSmall)
                        Text(s.streamingDetail?.title?.takeIf{it.isNotBlank()} ?: s.streamingTitle,color=Ivory,style=MaterialTheme.typography.titleLarge)
                    }
                    if(!watchlist.any{it.equals(s.streamingTitle,true)}){
                        OutlinedButton(
                            onClick={
                                watchlist=(watchlist+s.streamingTitle).distinct().take(50)
                                persist("watchlist",watchlist)
                            },
                            shape=RoundedCornerShape(9.dp)
                        ){Text("＋ Lista")}
                    }else{
                        Text("✓ In lista",color=Color(0xFF9FB79C),style=MaterialTheme.typography.labelMedium)
                    }
                }
            }

            s.streamingDetail?.let{detail->
                val archived=s.films.firstOrNull{film->
                    (detail.catalogId.isNotBlank()&&film.catalogId==detail.catalogId)||
                        (film.mediaType==detail.mediaType&&film.title.equals(detail.title,true)&&
                            (film.year.isBlank()||detail.year.isBlank()||film.year==detail.year))
                }
                Card(
                    colors=CardDefaults.cardColors(containerColor=CardBg),
                    shape=RoundedCornerShape(12.dp),
                    border=BorderStroke(1.dp,Copper.copy(alpha=.42f))
                ){
                    Row(
                        Modifier.fillMaxWidth().padding(11.dp),
                        verticalAlignment=Alignment.Top,
                        horizontalArrangement=Arrangement.spacedBy(11.dp)
                    ){
                        FilmPosterThumbnail(
                            detail.posterUrl,
                            detail.title,
                            Modifier.width(88.dp).height(130.dp)
                        )
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement=Arrangement.spacedBy(5.dp)
                        ){
                            Text(if(detail.mediaType=="tv")"SERIE" else "FILM",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.sp))
                            Text(
                                listOfNotNull(
                                    detail.year.takeIf{it.isNotBlank()},
                                    detail.runtimeLabel.takeIf{it.isNotBlank()}
                                ).joinToString(" · ").ifBlank{"Scheda TMDB"},
                                color=Muted,style=MaterialTheme.typography.bodySmall
                            )
                            if(detail.rating>0.0){
                                Text("★ ${String.format(java.util.Locale.ITALIAN,"%.1f",detail.rating)}/10",color=Copper,style=MaterialTheme.typography.labelMedium)
                            }
                            if(detail.genres.isNotBlank())Text(detail.genres,color=Muted,style=MaterialTheme.typography.bodySmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            if(detail.originalTitle.isNotBlank()&&detail.originalTitle!=detail.title){
                                Text("Titolo originale: ${detail.originalTitle}",color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=2,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if(detail.overview.isNotBlank()){
                        Divider(color=FineLine)
                        Text(
                            detail.overview,
                            Modifier.fillMaxWidth().padding(11.dp),
                            color=Ivory.copy(alpha=.88f),
                            style=MaterialTheme.typography.bodySmall
                        )
                    }
                    if(detail.creators.isNotBlank()||detail.country.isNotBlank()||
                        (detail.mediaType=="tv"&&(detail.seasonCount>0||detail.episodeCount>0||detail.seriesStatus.isNotBlank()))){
                        Divider(color=FineLine)
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=8.dp),
                            verticalArrangement=Arrangement.spacedBy(3.dp)
                        ){
                            if(detail.creators.isNotBlank()){
                                Text(
                                    (if(detail.mediaType=="tv")"CREATORI" else "REGIA"),
                                    color=Copper,style=MaterialTheme.typography.labelSmall
                                )
                                Text(detail.creators,color=Ivory,style=MaterialTheme.typography.bodySmall)
                            }
                            if(detail.country.isNotBlank())Text("Origine: ${detail.country}",color=Muted,style=MaterialTheme.typography.bodySmall)
                            if(detail.mediaType=="tv"&&(detail.seasonCount>0||detail.episodeCount>0||detail.seriesStatus.isNotBlank())){
                                Text(
                                    listOfNotNull(
                                        detail.seasonCount.takeIf{it>0}?.let{"${it} stagioni"},
                                        detail.episodeCount.takeIf{it>0}?.let{"${it} episodi"},
                                        seriesStatusLabel(detail.seriesStatus).takeIf{it.isNotBlank()}
                                    ).joinToString(" · "),
                                    color=Copper,style=MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    Divider(color=FineLine)
                    Column(
                        Modifier.fillMaxWidth().padding(11.dp),
                        verticalArrangement=Arrangement.spacedBy(6.dp)
                    ){
                        Button(
                            onClick={
                                val wasNew=onSaveToArchive(detail)
                                archiveFeedback=if(wasNew)"Aggiunto alla Cineteca." else "Scheda della Cineteca aggiornata senza modificare voti e appunti."
                            },
                            modifier=Modifier.fillMaxWidth(),
                            colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
                        ){
                            Icon(Icons.Default.Add,contentDescription=null)
                            Spacer(Modifier.width(6.dp))
                            Text(if(archived==null)"Aggiungi alla Cineteca" else "Aggiorna dati nella Cineteca")
                        }
                        if(archiveFeedback.isNotBlank()){
                            Text(archiveFeedback,color=Color(0xFF9FC6A4),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if(hasProviderBreakdown){
                Row(
                    modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement=Arrangement.spacedBy(6.dp)
                ){
                    listOf("Tutti","Gratuito","Con pubblicità","Abbonamento","Noleggio","Acquisto").forEach{option->
                        FilterChip(
                            selected=filter==option,
                            onClick={filter=option},
                            label={Text(option)},
                            colors=FilterChipDefaults.filterChipColors(
                                selectedContainerColor=Wine,
                                selectedLabelColor=Ivory
                            )
                        )
                    }
                }
            }

            if(filteredResults.isEmpty()&&!s.streamingLoading){
                Text("Nessuna piattaforma trovata per questo filtro.",color=Muted,style=MaterialTheme.typography.bodySmall)
            }else{
                filteredResults.forEach{source->
                    val externalCheck=source.title.contains("justwatch",true)
                    Card(
                        colors=CardDefaults.cardColors(containerColor=CardBg),
                        shape=RoundedCornerShape(10.dp),
                        border=BorderStroke(1.dp,if(externalCheck)FineLine else Copper.copy(alpha=.45f))
                    ){
                        Row(
                            Modifier.fillMaxWidth().clickable{
                                runCatching{uriHandler.openUri(source.url)}
                            }.padding(13.dp),
                            verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(11.dp)
                        ){
                            Surface(
                                modifier=Modifier.size(42.dp),
                                color=if(externalCheck)Ink else Wine.copy(alpha=.55f),
                                shape=RoundedCornerShape(8.dp),
                                border=BorderStroke(1.dp,Copper.copy(alpha=.35f))
                            ){
                                Box(contentAlignment=Alignment.Center){
                                    Text(if(externalCheck)"↗" else "▶",color=Copper,style=MaterialTheme.typography.titleLarge)
                                }
                            }
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                Text(source.title,color=Ivory,fontWeight=FontWeight.SemiBold)
                                Text(source.extract,color=Muted,style=MaterialTheme.typography.bodySmall)
                                Text(
                                    if(externalCheck)"Disponibilità da verificare su JustWatch Italia"
                                    else "Provider segnalato per l'Italia · verifica finale su JustWatch",
                                    color=if(externalCheck)Muted else Copper,
                                    style=MaterialTheme.typography.labelSmall
                                )
                            }
                            Icon(Icons.Default.ArrowForward,contentDescription="Apri",tint=Copper)
                        }
                    }
                }
            }

            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick=onOpenArchive,modifier=Modifier.weight(1f),shape=RoundedCornerShape(10.dp)){
                    Text("Apri Archivio")
                }
                Button(
                    onClick={onDiscuss(s.streamingTitle)},
                    modifier=Modifier.weight(1f),
                    shape=RoundedCornerShape(10.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Wine,contentColor=Ivory)
                ){
                    Text("Analizza con Alfred")
                }
            }
            Text(
                "La disponibilità può cambiare. La scheda descrittiva e i provider arrivano da TMDB; la ricerca su JustWatch consente la verifica finale di catalogo, prezzi e variazioni.",
                color=Muted,style=MaterialTheme.typography.bodySmall
            )
            TextButton(onClick={
                title=""
            }){Text("Nuova ricerca",color=Copper)}
        }else{
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("ESPLORA",color=Copper,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    listOf("Classici","Noir","Drammatici").forEach{genre->
                        AssistChip(
                            onClick={mediaType="movie";runSearch("$genre film")},
                            label={Text(genre)},
                            border=BorderStroke(1.dp,FineLine)
                        )
                    }
                }
            }

            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("La mia Watchlist",color=Ivory,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    Text(watchlist.size.toString(),color=Muted,style=MaterialTheme.typography.labelMedium)
                }
                if(watchlist.isEmpty()){
                    Text("Salva qui i titoli che vuoi cercare o guardare più avanti.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }else{
                    watchlist.forEach{saved->
                        Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(9.dp),border=BorderStroke(1.dp,FineLine)){
                            Row(Modifier.fillMaxWidth().padding(horizontal=11.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                                Column(Modifier.weight(1f).clickable{runSearch(saved)}.padding(vertical=4.dp)){
                                    Text(saved,color=Ivory,fontWeight=FontWeight.SemiBold)
                                    Text("Tocca per verificare la disponibilità",color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick={
                                    watchlist=watchlist.filterNot{it==saved}
                                    persist("watchlist",watchlist)
                                }){
                                    Icon(Icons.Default.Delete,contentDescription="Rimuovi dalla Watchlist",tint=Muted)
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Ultime ricerche",color=Ivory,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f))
                    if(recentSearches.isNotEmpty()){
                        TextButton(onClick={recentSearches=emptyList();persist("recent_searches",recentSearches)}){
                            Text("Svuota",color=Copper)
                        }
                    }
                }
                if(recentSearches.isEmpty()){
                    Text("Le ricerche effettuate compariranno qui.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }else{
                    recentSearches.forEach{recent->
                        Surface(
                            modifier=Modifier.fillMaxWidth().clickable{runSearch(recent)},
                            color=CardBg,
                            shape=RoundedCornerShape(9.dp),
                            border=BorderStroke(1.dp,FineLine)
                        ){
                            Row(Modifier.padding(11.dp),verticalAlignment=Alignment.CenterVertically){
                                Icon(Icons.Default.Search,contentDescription=null,tint=Copper)
                                Spacer(Modifier.width(9.dp))
                                Text(recent,color=Ivory,modifier=Modifier.weight(1f))
                                Icon(Icons.Default.ArrowForward,contentDescription=null,tint=Copper)
                            }
                        }
                    }
                }
            }

            if(s.films.isNotEmpty()){
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Dalla tua cineteca",color=Ivory,style=MaterialTheme.typography.titleLarge)
                    s.films.take(5).forEach{film->
                        Surface(
                            modifier=Modifier.fillMaxWidth().clickable{
                                mediaType=film.mediaType
                                runSearch(film.title)
                            },
                            color=CardBg,
                            shape=RoundedCornerShape(9.dp),
                            border=BorderStroke(1.dp,FineLine)
                        ){
                            Row(Modifier.padding(11.dp),verticalAlignment=Alignment.CenterVertically){
                                Icon(Icons.Default.Movie,contentDescription=null,tint=Copper)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)){
                                    Text(film.title,color=Ivory,fontWeight=FontWeight.SemiBold)
                                    Text("Verifica dove guardarlo",color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                                Icon(Icons.Default.ArrowForward,contentDescription=null,tint=Copper)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingsScreen(
    s:AiUiState,token:String,onToken:(String)->Unit,saveToken:()->Unit,download:()->Unit,load:()->Unit,
    online:(Boolean)->Unit,onBack:()->Unit,onTutorial:()->Unit,
    onExportBackup:()->Unit,onImportBackup:()->Unit,modifier:Modifier
){
    var confirmBackupRestore by remember{mutableStateOf(false)}
    Column(
        modifier.fillMaxSize().padding(18.dp).verticalScroll(rememberScrollState()),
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
        Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Backup locale",fontWeight=FontWeight.Bold)
                Text(
                    "Esporta o ripristina Cineteca, note, progressi del Corso, conversazioni, preferenze e Watchlist. Il file include anche il token TMDB se salvato: conservalo in un luogo privato.",
                    color=Muted,style=MaterialTheme.typography.bodySmall
                )
                Button(onClick=onExportBackup,modifier=Modifier.fillMaxWidth()){
                    Text("Esporta backup JSON")
                }
                OutlinedButton(
                    onClick={confirmBackupRestore=true},
                    modifier=Modifier.fillMaxWidth()
                ){
                    Text("Ripristina da backup")
                }
            }
        }
        if(confirmBackupRestore){
            AlertDialog(
                onDismissRequest={confirmBackupRestore=false},
                title={Text("Ripristinare un backup?")},
                text={Text("Il ripristino sostituisce i dati Alfred presenti sul telefono con quelli contenuti nel file scelto. Esporta prima un backup corrente per sicurezza.")},
                confirmButton={
                    TextButton(onClick={
                        confirmBackupRestore=false
                        onImportBackup()
                    }){Text("Scegli file")}
                },
                dismissButton={
                    TextButton(onClick={confirmBackupRestore=false}){Text("Annulla")}
                }
            )
        }
        OutlinedButton(onClick=onTutorial,modifier=Modifier.fillMaxWidth()){
            Text("Rivedi l'introduzione di Alfred")
        }
        Text("Archivio, appunti, pareri, progressi del corso e chat sono conservati localmente sul telefono. La dettatura usa il servizio vocale di Android: il testo riconosciuto viene inserito nel campo di scrittura e puoi correggerlo prima dell'invio.",color=Muted,style=MaterialTheme.typography.bodySmall)
    }
}
