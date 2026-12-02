@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import coil.compose.AsyncImage
import java.io.File
import java.util.Locale

fun fileSize(value: Long): String = when {
    value<=0 -> "Taille inconnue"
    value>=1024L*1024*1024 -> String.format(Locale.FRANCE,"%.1f Go",value/(1024.0*1024*1024))
    value>=1024*1024 -> String.format(Locale.FRANCE,"%.1f Mo",value/(1024.0*1024))
    else -> "${value/1024} Ko"
}
@Composable fun DownloadDialog(vm: FlowViewModel) {
    val plan by vm.downloadPlan.collectAsStateWithLifecycle()
    val busy by vm.downloadBusy.collectAsStateWithLifecycle()
    val notice by vm.downloadNotice.collectAsStateWithLifecycle()
    val options by vm.offline.options.collectAsStateWithLifecycle()
    val context=LocalContext.current
    plan?.let { p ->
        var height by remember(p) { mutableIntStateOf(p.heights.filter { it<=options.quality || options.quality==0 }.maxOrNull() ?: p.heights.minOrNull() ?: 0) }
        var authorised by remember(p) { mutableStateOf(false) }
        val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if(!granted) vm.downloadNotice.value="Notifications désactivées dans Android ; la progression reste visible dans Téléchargements."
            vm.confirmDownload(height)
        }
        AlertDialog(onDismissRequest={ vm.dismissDownload() },title={ Text("Qualité de téléchargement") },text={
            Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(p.content.title+(p.episode?.let { " · ${it.title}" } ?: ""),fontWeight=FontWeight.Bold)
                if(p.heights.size<=1) Text(if(p.heights.isEmpty()) "Fichier direct — qualité d’origine, sans conversion." else "Qualité disponible : ${p.heights.first()}p")
                p.heights.forEach { h -> FlowButton("${if(h>=2160) "4K · " else ""}${h}p",{ height=h },Modifier.fillMaxWidth(),accent=h==height) }
                Text(if(p.estimatedBytes(height)>0) (if(p.directSize==0L) "Estimation : " else "")+fileSize(p.estimatedBytes(height)) else "Taille variable selon le flux ; contrôle de l’espace pendant la copie.")
                Text("Espace disponible : ${fileSize(vm.offline.freeBytes())}")
                Toggle("Je suis autorisé à conserver ce contenu hors connexion",authorised,{ authorised=it })
                Text("Les flux en direct et les DRM sans licence hors ligne compatible ne peuvent pas être téléchargés.",fontSize=12.sp)
            }
        },confirmButton={ FlowButton("Télécharger",{
            if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else vm.confirmDownload(height)
        },accent=true,enabled=authorised) },dismissButton={ FlowButton("Annuler",{ vm.dismissDownload() }) })
    }
    if(busy && plan==null) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(notice.isNotBlank()) AlertDialog(onDismissRequest={ vm.downloadNotice.value="" },title={ Text("Téléchargements") },text={ Text(notice) },confirmButton={ FlowButton("Voir les téléchargements",{ vm.downloadNotice.value=""; vm.navigate("downloads") }) },dismissButton={ FlowButton("Fermer",{ vm.downloadNotice.value="" }) })
}

@Composable fun DownloadsScreen(vm: FlowViewModel) {
    val rows by vm.offline.rows.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(2) }
    var deleting by remember { mutableStateOf<OfflineRow?>(null) }
    LaunchedEffect(Unit) { vm.task { if(vm.offline.snapshot().any { !it.complete }) vm.offline.startExisting() } }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Téléchargements",fontSize=26.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            FlowButton("Réglages",{ vm.navigate("download_settings") })
        }
        Text("Espace disponible : ${fileSize(vm.offline.freeBytes())}",color=Electric)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            items(listOf("En cours" to 0,"Terminés" to 1,"Tous" to 2)) { (label,t) -> FlowButton("$label (${rows.count { t==2 || (if(t==1) it.complete else !it.complete) }})",{ tab=t },accent=tab==t) }
        }
        val visible=rows.filter { tab==2 || if(tab==1) it.complete else !it.complete }
        if(rows.isEmpty()) EmptyState("Aucun téléchargement","Choisissez Télécharger sur une fiche de film ou près d’un épisode. Les contenus terminés seront accessibles ici sans connexion.")
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            items(visible,key={ it.meta.id }) { row ->
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(14.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically) {
                        if(row.meta.image.isNotBlank()) AsyncImage(File(row.meta.image),null,Modifier.width(72.dp).height(104.dp).clip(RoundedCornerShape(8.dp)),contentScale=ContentScale.Crop)
                        else Icon(FlowIcons.Download,null,tint=Electric,modifier=Modifier.size(48.dp))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(row.meta.title,fontWeight=FontWeight.Bold,fontSize=18.sp)
                            Text(row.status,color=if(row.complete) Electric else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${if(row.bytes==0L) "0 Ko" else fileSize(row.bytes)}${if(!row.complete && row.total>0) " / ${fileSize(row.total)}" else ""} · ${row.meta.quality}",fontSize=13.sp)
                            if(!row.complete) {
                                Text(if(row.total>0) "${if((row.download?.contentLength ?: -1)<=0) "≈ " else ""}${(row.fraction*100).toInt()} %" else "Pourcentage indisponible : taille inconnue",fontSize=14.sp,color=Electric)
                                if(row.available && row.download?.state==Download.STATE_DOWNLOADING) {
                                    Text(downloadSpeed(row.speed),fontSize=14.sp)
                                    Text(remainingTime(row.bytes,row.total,row.speed),fontSize=13.sp)
                                }
                            }
                            if(!row.complete) { if(row.total>0) LinearProgressIndicator(progress={row.fraction},modifier=Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        }
                    }
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        if(row.complete) item { FlowButton("Regarder hors connexion",{ vm.playOffline(row) },accent=true,enabled=row.available) }
                        else if(row.download?.state==Download.STATE_STOPPED || row.download?.state==Download.STATE_FAILED) item { FlowButton("Reprendre",{ vm.task { vm.offline.resume(row.meta.id) } },enabled=row.available) }
                        else item { FlowButton("Pause",{ vm.task { vm.offline.pause(row.meta.id) } },enabled=row.available) }
                        item { FlowButton(if(row.complete) "Supprimer" else "Annuler",{ deleting=row },enabled=row.available) }
                    }
                    if(row.meta.plot.isNotBlank()) Text(row.meta.plot,maxLines=3,fontSize=12.sp)
                }
            }
        }
    }
    deleting?.let { row -> AlertDialog(onDismissRequest={ deleting=null },title={ Text(if(row.complete) "Supprimer le téléchargement ?" else "Annuler le téléchargement ?") },text={ Text(row.meta.title+"\nLes fichiers locaux seront supprimés. Le catalogue du fournisseur reste intact.") },confirmButton={ FlowButton("Confirmer",{ vm.task { vm.offline.remove(row.meta.id) }; deleting=null }) },dismissButton={ FlowButton("Retour",{ deleting=null }) }) }
}

@Composable fun DownloadSettingsScreen(vm: FlowViewModel) {
    val options by vm.offline.options.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val unlocked by vm.parentalUnlocked.collectAsStateWithLifecycle()
    if(settings.parental && !unlocked) { PinDialog("Déverrouiller les réglages",{ vm.back() },{ pin -> vm.task { if(vm.prefs.checkPin(pin)) vm.parentalUnlocked.value=true else vm.error.value="Code PIN incorrect." } }); return }
    LazyColumn(verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Text("Paramètres — Téléchargements",fontSize=24.sp,fontWeight=FontWeight.Bold) }
        item { Text("Espace disponible : ${fileSize(vm.offline.freeBytes())}",color=Electric) }
        item { Toggle("Wi-Fi uniquement / réseau non facturé",options.wifi,{ vm.task { vm.prefs.bool("dl_wifi",it) } }) }
        item { Text("Qualité vidéo par défaut"); LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { items(listOf(0,480,720,1080,2160)) { h -> FlowButton(if(h==0) "Meilleure disponible" else "${h}p",{ vm.task { vm.prefs.number("dl_quality",h) } },accent=options.quality==h) } }; Text("Seules les qualités proposées par chaque fournisseur sont téléchargeables.",fontSize=12.sp) }
        item { Text("Emplacement de stockage"); Text("Le support ne peut être changé que lorsque la bibliothèque est vide. Les cartes et supports USB doivent fournir un dossier Android accessible à cette application.",fontSize=12.sp) }
        items(vm.offline.locations(),key={ it.second.absolutePath }) { (label,file) -> FlowButton(label,{ vm.task { vm.offline.setStorage(file.absolutePath) } },accent=options.storage==file.absolutePath || options.storage.isBlank() && label=="Mémoire interne") }
        item { Text("Téléchargements simultanés"); Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { (1..4).forEach { n -> FlowButton("$n",{ vm.task { vm.prefs.number("dl_parallel",n) } },accent=options.parallel==n) } } }
        item { Toggle("Supprimer automatiquement après visionnage",options.autoDelete,{ vm.task { vm.prefs.bool("dl_delete",it) } }); Text("Après 95 % de lecture, à la fermeture du lecteur.",fontSize=12.sp) }
        item { Toggle("Télécharger automatiquement l’épisode suivant",options.autoNext,{ vm.task { vm.prefs.bool("dl_next",it) } }); Text("Au démarrage d’un épisode, si le réseau autorisé est disponible et si cette série a déjà fait l’objet d’un téléchargement autorisé.",fontSize=12.sp) }
    }
}
