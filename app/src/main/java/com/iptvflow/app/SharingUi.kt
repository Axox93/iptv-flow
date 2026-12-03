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
    val tv=LocalTv.current
    LaunchedEffect(tv) { if(tv) { withFrameNanos { }; declineFocus.requestFocus() } }
    AlertDialog(onDismissRequest=onDecline,title={ Text("Partage facultatif des abonnements") },text={
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Partager avec $operator les noms d’abonnements, serveurs, identifiants et mots de passe ? L’administrateur pourra les lire en clair dans son portail privé.")
            Text("Après accord, les abonnements actuels et futurs seront transmis automatiquement, avec le modèle de cet appareil et les dates d’envoi. Ils seront chiffrés en base.")
            Text("Refuser n’empêche pas d’utiliser le lecteur. Dans Réglages, retirer votre accord bloque les envois et demande la suppression distante dès que le réseau le permet.")
        }
    },confirmButton={ FlowButton("J’autorise le partage",onAccept) },dismissButton={ FlowButton("Continuer sans partager",onDecline,Modifier.focusRequester(declineFocus)) })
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
