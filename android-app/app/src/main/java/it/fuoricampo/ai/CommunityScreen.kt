package it.fuoricampo.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CommunityScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Indietro", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "ALFRED · INSIEME",
                    color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp)
                )
                Text("Community", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineSmall)
            }
            Icon(Icons.Default.Groups, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(28.dp))
        }

        Text(
            "Una comunità per chi ama guardare, studiare e discutere il cinema.",
            color = AlfredPalette.MutedText,
            style = MaterialTheme.typography.bodyMedium
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.6f))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("FONDAMENTA PRONTE · SERVIZIO NON ANCORA ATTIVO", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                Text(
                    "La Community non è ancora collegata a un backend: autenticazione e contenuti condivisi non sono quindi attivi in questa build.",
                    color = AlfredPalette.Ivory,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Alfred personale resta indipendente. La tua cineteca, le opinioni e il Taccuino non verranno trasferiti automaticamente alla Community.",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
                Divider(color = AlfredPalette.Divider)
                Text(
                    "Per attivarla serve creare il progetto Supabase dedicato ad Alfred, separato da NostraTopus. Il preventivo verificato per il piano Free è 0 USD al mese; il piano può però sospendere i progetti inattivi.",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Text("COSA TROVERAI", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)

        CommunityFeatureCard(
            icon = Icons.Default.Person,
            title = "Profilo cinematografico",
            detail = "Un profilo pubblico essenziale, con nome, bio e interessi che scegli di condividere."
        )
        CommunityFeatureCard(
            icon = Icons.Default.Interests,
            title = "I tuoi interessi",
            detail = "Generi, epoche, registi e linguaggi cinematografici per personalizzare il feed."
        )
        CommunityFeatureCard(
            icon = Icons.Default.RssFeed,
            title = "Feed senza follower",
            detail = "Discussioni, selezioni e attività pertinenti ai tuoi interessi, senza classifiche di popolarità."
        )
        CommunityFeatureCard(
            icon = Icons.Default.Notifications,
            title = "Centro notifiche",
            detail = "Aggiornamenti e inviti dentro Alfred. Le notifiche push sono rinviate per mantenere la prima versione gratuita."
        )

        Text(
            "Questa schermata è l'anteprima della Foundation 1.0, non una Community già utilizzabile.",
            color = AlfredPalette.MutedText,
            style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CommunityFeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface.copy(alpha = 0.85f)),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AlfredPalette.Divider)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                Text(detail, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
