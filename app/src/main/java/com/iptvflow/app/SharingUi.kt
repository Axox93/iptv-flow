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
            Text("Si vous acceptez, le nom de vos abonnements, l’adresse des serveurs, les identifiants et les mots de passe seront transmis à $operator.")
            Text("L’administrateur pourra consulter ces informations en clair dans son portail privé. Le modèle de cet appareil et les dates de transmission seront également enregistrés.")
            Text("Le partage concerne les abonnements déjà présents et ceux ajoutés ensuite sur cet appareil. Après votre accord, les mises à jour seront automatiques.")
            Text("Vous pouvez refuser et utiliser normalement IPTV Flow. Vous pourrez retirer votre accord dans Réglages ; aucun nouvel envoi ne sera effectué et une suppression distante sera demandée dès que le réseau le permettra.")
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
