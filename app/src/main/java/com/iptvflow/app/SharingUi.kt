package com.iptvflow.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable fun SharingConsentDialog(operator: String,onAccept: ()->Unit,onDecline: ()->Unit) {
    val declineFocus=remember { FocusRequester() }
    var details by remember { mutableStateOf(false) }
    val tv=LocalTv.current
    LaunchedEffect(tv) { if(tv) { withFrameNanos { }; declineFocus.requestFocus() } }
    AlertDialog(modifier=Modifier.widthIn(max=520.dp),onDismissRequest=onDecline,title={ Text("Partage facultatif",style=MaterialTheme.typography.titleLarge) },text={
        Column(Modifier.heightIn(max=280.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Pour améliorer le service, partagez vos abonnements avec $operator. Il pourra consulter en clair les serveurs, identifiants et mots de passe. Refuser laisse le lecteur utilisable ; l’accord se retire dans Réglages.",style=if(tv) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
            FlowButton(if(details) "Masquer les détails" else "Détails du partage",{ details=!details })
            if(details) Text("Après accord, les noms et identifiants des abonnements actuels et futurs sont transmis automatiquement, avec le modèle de cet appareil et les dates d’envoi. Les données sont chiffrées en base et consultables dans le portail privé de l’administrateur. Retirer l’accord bloque les envois et demande la suppression distante dès que le réseau le permet.",style=MaterialTheme.typography.bodyMedium)
        }
    },confirmButton={ FlowButton("Autoriser",onAccept) },dismissButton={ FlowButton("Sans partager",onDecline,Modifier.focusRequester(declineFocus)) })
}
@Composable fun SharingSettings(vm: FlowViewModel) {
    val s by vm.sharingState.collectAsStateWithLifecycle()
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Partage facultatif avec l’administrateur",color=Electric)
        Text(when {
            s.deletionPending -> "Partage désactivé — suppression distante en attente de connexion."
            s.enabled && s.lastSync>0 -> "Partage activé — dernière transmission : "+java.text.SimpleDateFormat("dd/MM/yyyy HH:mm",java.util.Locale.FRANCE).format(java.util.Date(s.lastSync))
            s.enabled -> "Partage activé — première transmission en attente."
            else -> "Partage désactivé. Vos abonnements restent uniquement sur cet appareil."
        })
        if(!vm.sharing.config.ready) Text("Service non activé : la configuration privée du serveur doit être terminée.")
        else if(s.enabled) FlowButton("Retirer mon accord et demander la suppression",{ vm.task { vm.sharing.revoke() } })
        else FlowButton("Choisir de partager mes abonnements",{ vm.sharingPrompt.value=true },enabled=!s.deletionPending)
    }
}
