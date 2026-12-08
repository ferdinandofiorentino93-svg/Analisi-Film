package it.fuoricampo.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

private val Night=Color(0xFF121519)
private val CardBg=Color(0xFF202830)
private val Copper=Color(0xFFD9A16F)
private val Ivory=Color(0xFFF2E9DF)

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{FuoriCampoApp()}}
}

@Composable
fun FuoriCampoApp(vm:LocalChatViewModel=viewModel()){
    val state by vm.ui.collectAsStateWithLifecycle()
    var input by remember{mutableStateOf("")}
    var tab by remember{mutableIntStateOf(0)}
    var token by remember{mutableStateOf(vm.tmdbToken())}
    MaterialTheme(colorScheme=darkColorScheme(primary=Copper,secondary=Copper,background=Night,surface=CardBg,onPrimary=Night,onBackground=Ivory,onSurface=Ivory)){
        Scaffold(containerColor=Night,topBar={
            Column(Modifier.fillMaxWidth().background(Night).padding(horizontal=20.dp,vertical=15.dp)){
                Text("ALFRED",color=Copper,fontWeight=FontWeight.Bold)
                Text("Assistente personale · Cinema",style=MaterialTheme.typography.titleLarge,color=Ivory)
                Text(if(state.ready)"IA in esecuzione sul dispositivo" else state.status,color=if(state.ready)Color(0xFF8FD2A4)else Copper,style=MaterialTheme.typography.labelSmall)
            }
        },bottomBar={
            NavigationBar(containerColor=CardBg){
                NavigationBarItem(selected=tab==0,onClick={tab=0},icon={Text("◉")},label={Text("Chat")})
                NavigationBarItem(selected=tab==1,onClick={tab=1},icon={Text("⌕")},label={Text("Cinema")})
                NavigationBarItem(selected=tab==2,onClick={tab=2},icon={Text("⚙")},label={Text("Impostazioni")})
            }
        }){pad->
            when(tab){
                0->ChatScreen(state,input,{input=it},{vm.send(input);input=""},{vm.clearChat()},Modifier.padding(pad))
                1->CinemaScreen(state,input,{input=it},{vm.send(input);input="";tab=0},Modifier.padding(pad))
                else->SettingsScreen(state,token,{token=it},{vm.saveToken(token)},{vm.downloadModel()},{vm.loadModel()},{vm.setOnline(it)},Modifier.padding(pad))
            }
        }
    }
}

@Composable
private fun ChatScreen(s:AiUiState,input:String,onInput:(String)->Unit,send:()->Unit,clear:()->Unit,modifier:Modifier){
    Column(modifier.fillMaxSize().padding(horizontal=14.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Text("Conversazione con Alfred",color=Copper,fontWeight=FontWeight.SemiBold)
            IconButton(onClick=clear){Icon(Icons.Default.DeleteSweep,contentDescription="Nuova chat",tint=Copper)}
        }
        if(!s.ready)Card(colors=CardDefaults.cardColors(containerColor=CardBg),shape=RoundedCornerShape(18.dp)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Buonasera. Sono Alfred, al suo servizio.",color=Ivory,style=MaterialTheme.typography.titleMedium)
                Text("Una volta configurato il modello, potremo discutere di cinema anche senza connessione. Sarà un piacere occuparmene.",color=Ivory.copy(alpha=.78f))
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
                    line.sources.forEach{Text("Fonte: ${it.title} · ${it.url}",color=Copper,style=MaterialTheme.typography.labelSmall)}
                }
            }
            if(s.busy)item{Text("Sto elaborando…",color=Copper)}
        }
        s.error?.let{Text(it,color=Color(0xFFFF8A80),style=MaterialTheme.typography.bodySmall)}
        Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
            OutlinedTextField(value=input,onValueChange=onInput,modifier=Modifier.weight(1f),placeholder={Text("Mi dica, signore: di quale film parliamo?")},maxLines=4)
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick=send,enabled=s.ready&&!s.busy&&input.isNotBlank()){Icon(Icons.Default.Send,contentDescription="Invia")}
        }
    }
}

@Composable
private fun CinemaScreen(s:AiUiState,input:String,onInput:(String)->Unit,ask:()->Unit,modifier:Modifier){
    Column(modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Text("Studio cinematografico",color=Copper,style=MaterialTheme.typography.titleLarge)
        Text("Mi lasci il titolo, signore. Preparerò un'analisi, confronterò le interpretazioni o organizzerò alcuni spunti per un dibattito.",color=Ivory.copy(alpha=.8f))
        OutlinedTextField(value=input,onValueChange=onInput,modifier=Modifier.fillMaxWidth(),minLines=4,label={Text("Film, autore o domanda")})
        Button(onClick=ask,enabled=s.ready&&!s.busy&&input.isNotBlank()){Text("Chiedi ad Alfred")}
        Text("A disposizione per regia, fotografia, montaggio, personaggi, temi e contesto storico.",color=Copper,style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SettingsScreen(s:AiUiState,token:String,onToken:(String)->Unit,saveToken:()->Unit,download:()->Unit,load:()->Unit,online:(Boolean)->Unit,modifier:Modifier){
    Column(modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Text("Modello locale",color=Copper,style=MaterialTheme.typography.titleLarge)
        Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("Qwen3 0.6B · LiteRT-LM",fontWeight=FontWeight.Bold)
                Text("Modello da circa 614 MB, scaricato nella memoria privata dell'app. Non è incluso nell'APK.")
                Text(s.status,color=Copper)
                if(s.downloading)LinearProgressIndicator(progress={s.progress/100f},modifier=Modifier.fillMaxWidth(),color=Copper)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Button(onClick=download,enabled=!s.downloading&&!s.ready){Text("Scarica modello")}
                    OutlinedButton(onClick=load,enabled=!s.downloading&&!s.ready){Text("Carica")}
                }
                s.error?.let{Text(it,color=Color(0xFFFF8A80))}
            }
        }
        Card(colors=CardDefaults.cardColors(containerColor=CardBg)){
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Connessione ibrida",fontWeight=FontWeight.Bold)
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Usa fonti Internet",modifier=Modifier.weight(1f))
                    Switch(checked=s.online,onCheckedChange=online)
                }
                Text("Ricerca base via Wikipedia. TMDB è facoltativo per schede e sinossi dei film.")
                OutlinedTextField(value=token,onValueChange=onToken,modifier=Modifier.fillMaxWidth(),label={Text("TMDB Read Access Token")},singleLine=true)
                Button(onClick=saveToken){Text("Salva token sul dispositivo")}
            }
        }
        Text("Chat e token sono conservati localmente. Le query vengono inviate a Wikipedia e, se configurato, a TMDB solo con la modalità online attiva.",color=Ivory.copy(alpha=.7f),style=MaterialTheme.typography.bodySmall)
    }
}
