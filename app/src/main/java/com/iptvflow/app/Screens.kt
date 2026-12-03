@file:OptIn(coil.annotation.ExperimentalCoilApi::class)
package com.iptvflow.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape


import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@Composable fun GroupsScreen(vm: FlowViewModel) {
    val kind by vm.kind.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var include by rememberSaveable(kind,account?.id) { mutableStateOf("") }
    var exclude by rememberSaveable(kind,account?.id) { mutableStateOf("") }
    var only by rememberSaveable(kind,account?.id) { mutableStateOf(false) }
    var selected by remember(kind) { mutableStateOf(setOf<String>()) }
    var rename by remember { mutableStateOf<GroupRow?>(null) }
    var options by remember { mutableStateOf<GroupRow?>(null) }
    var showRules by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(kind,account?.id) { account?.let { vm.repo.dao.rule(it.id,kind.name)?.let { r -> include=r.include; exclude=r.exclude; only=r.onlyMatches } } }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(tr("Gérer mes groupes"),fontSize=24.sp,fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Kind.entries.forEach { k -> FlowButton(k.label,{ vm.kind.value=k; selected=emptySet() },accent=kind==k) } }
        Field(query,{ query=it },"Rechercher un groupe")
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            item { FlowButton("Tout afficher",{ vm.bulk(groups.map { it.id }.toSet(),true) }) }
            item { FlowButton("Tout masquer",{ vm.bulk(groups.map { it.id }.toSet(),false) }) }
            item { FlowButton("Restaurer les règles",{ vm.bulk(groups.map { it.id }.toSet(),null) }) }
            item { FlowButton("Filtres automatiques",{ showRules=!showRules },accent=showRules) }
        }
        if(showRules) Column(Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Field(include,{ include=it },"Mots-clés à conserver",placeholder="FR, FRENCH, VOSTFR, MULTI")
            Field(exclude,{ exclude=it },"Mots-clés à exclure",placeholder="ADULT, XXX")
            Toggle("Conserver uniquement les groupes correspondants",only,{ only=it })
            Text(tr("Les mots-clés sont séparés par des virgules, sans distinction de casse. Appliquer remplace les exceptions de visibilité ; les noms et l’ordre sont conservés."),fontSize=12.sp)
            FlowButton("Appliquer les filtres",{ vm.saveRule(include,exclude,only); showRules=false },accent=true)
        }
        if(selected.isNotEmpty()) LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            item { Text("${selected.size} "+tr("sélectionnés"),Modifier.padding(10.dp)) }
            item { FlowButton("Afficher la sélection",{ vm.bulk(selected,true); selected=emptySet() }) }
            item { FlowButton("Masquer la sélection",{ vm.bulk(selected,false); selected=emptySet() }) }
            item { FlowButton("Désélectionner",{ selected=emptySet() }) }
        }
        Text("${groups.count { it.visible }} "+tr("affichés")+" · ${groups.count { !it.visible }} "+tr("masqués"),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        val filtered=groups.filter { query.isBlank() || it.name.contains(query,true) || it.original.contains(query,true) }
        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            items(filtered,key={ it.id }) { g ->
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(12.dp)).padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(LocalTv.current) FlowButton(if(g.id in selected) "✓" else "□",{ selected=if(g.id in selected) selected-g.id else selected+g.id },Modifier.semanticsLabel(tr("Sélectionner")+" "+g.name),accent=g.id in selected)
                    else Checkbox(g.id in selected,{ checked -> selected=if(checked) selected+g.id else selected-g.id })
                    Column(Modifier.weight(1f)) { Text((if(g.pinned) "★ " else "")+g.name,maxLines=2,fontWeight=FontWeight.Medium); if(g.name!=g.original) Text(g.original,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                    FlowButton(if(g.visible) "Visible" else "Masqué",{ vm.group(g.id) { it.copy(shown=!g.visible) } },accent=g.visible)
                    FlowButton("Options",{ options=g })
                }
            }
        }
        if(groups.isEmpty()) EmptyState("Aucun groupe","Actualisez le catalogue ou vérifiez votre abonnement.")
    }
    options?.let { g -> AlertDialog(onDismissRequest={ options=null },title={ Text(g.name) },text={ Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        FlowButton("Renommer",{ options=null; rename=g },Modifier.fillMaxWidth())
        FlowButton(if(g.pinned) "Désépingler" else "Épingler",{ vm.group(g.id) { it.copy(pinned=!g.pinned) }; options=null },Modifier.fillMaxWidth())
        FlowButton("Monter",{ vm.moveGroup(g.id,-1); options=null },Modifier.fillMaxWidth())
        FlowButton("Descendre",{ vm.moveGroup(g.id,1); options=null },Modifier.fillMaxWidth())
        FlowButton("Rétablir le nom original",{ vm.group(g.id) { it.copy(alias=null) }; options=null },Modifier.fillMaxWidth())
    } },confirmButton={ FlowButton("Fermer",{ options=null }) }) }
    rename?.let { g -> var value by remember(g.id) { mutableStateOf(g.name) }; AlertDialog(onDismissRequest={ rename=null },title={ Text(tr("Renommer le groupe")) },text={ Field(value,{ value=it },"Nom local") },confirmButton={ FlowButton("Enregistrer",{ vm.group(g.id) { it.copy(alias=value.trim().takeIf { n -> n.isNotEmpty() }) }; rename=null }) },dismissButton={ FlowButton("Annuler",{ rename=null }) }) }
}

@Composable fun DetailScreen(vm: FlowViewModel) {
    val c by vm.selected.collectAsStateWithLifecycle()
    val detail by vm.detail.collectAsStateWithLifecycle()
    val busy by vm.detailBusy.collectAsStateWithLifecycle()
    val watches by vm.watches.collectAsStateWithLifecycle()
    val progress by vm.episodeProgress.collectAsStateWithLifecycle()
    val item=c ?: return
    val d=detail ?: Detail()
    val watch=watches.find { it.kind==item.kind && it.id==item.id }
    var season by rememberSaveable(item.id) { mutableIntStateOf(-1) }
    var downloadSelection by remember(item.id) { mutableStateOf(emptySet<String>()) }
    val downloadBusy by vm.downloadBusy.collectAsStateWithLifecycle()
    val context=LocalContext.current
    val tv=LocalTv.current
    val playFocus=remember(item.account,item.kind,item.id) { FocusRequester() }
    var playFocused by remember(item.account,item.kind,item.id) { mutableStateOf(false) }
    val firstEpisode=d.episodes.minWithOrNull(compareBy<Episode> { it.season }.thenBy { it.number })
    val canPlay=item.kind=="FILM" || firstEpisode!=null
    val readyToFocus=canPlay && (item.kind=="FILM" || !busy)
    val listState=rememberLazyListState()
    LaunchedEffect(tv,readyToFocus,busy,item.account,item.kind,item.id) {
        if(tv && readyToFocus && !playFocused) {
            withFrameNanos { }
            // Long provider synopses can otherwise keep the action outside the composed items.
            if(listState.layoutInfo.visibleItemsInfo.none { it.key=="detail_actions" }) listState.scrollToItem(if(busy) 2 else 1)
        }
    }
    LazyColumn(state=listState,verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item(key="detail_info") {
            Box(Modifier.fillMaxWidth().heightIn(min=200.dp)) {
                if(d.backdrop.isNotEmpty()) AsyncImage(d.backdrop,null,Modifier.matchParentSize().alpha(0.28f),contentScale=ContentScale.Crop)
                Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.spacedBy(20.dp)) {
                    if(item.image.isNotEmpty()) AsyncImage(item.image,item.title,Modifier.width(if(LocalTv.current) 140.dp else 100.dp).height(if(LocalTv.current) 210.dp else 150.dp).clip(RoundedCornerShape(12.dp)),contentScale=ContentScale.Crop)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text(item.title,fontSize=28.sp,fontWeight=FontWeight.Bold)
                        Text(listOf(d.year,d.genre,d.duration,d.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString("  ·  "),color=Electric)
                        Text(d.plot.ifBlank { tr("Synopsis indisponible auprès du fournisseur.") })
                    }
                }
            }
        }
        if(busy) item(key="detail_loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        item(key="detail_actions") {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                item {
                    FlowButton("Regarder",{ vm.play(item,firstEpisode) },Modifier.focusRequester(playFocus),accent=true,enabled=canPlay)
                    LaunchedEffect(tv,readyToFocus,item.account,item.kind,item.id) {
                        if(tv && readyToFocus && !playFocused) {
                            withFrameNanos { }
                            playFocused=playFocus.requestFocus()
                        }
                    }
                }
                if(item.kind=="FILM") item { FlowButton("Télécharger",{ vm.prepareDownload(item) },enabled=!downloadBusy) }
                if(watch!=null && watch.position>0 && !watch.watched) item { FlowButton("Reprendre la lecture",{ vm.play(item,resume=true) },accent=true) }
                item { FlowButton(if(watch?.favorite==true) "Retirer des favoris" else "Ajouter aux favoris",{ vm.toggleFavorite(item) }) }
                if(d.trailer.isNotBlank()) item { FlowButton("Bande-annonce",{ vm.task {
                    val id=d.trailer.takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,30}")) }
                    val link=if(id!=null) "https://www.youtube.com/watch?v=$id" else d.trailer.takeIf { it.startsWith("https://www.youtube.com/") || it.startsWith("https://youtu.be/") }
                    if(link!=null) try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(link))) } catch(_:Exception) { vm.error.value="Aucune application ne permet d’ouvrir cette bande-annonce." }
                } }) }
            }
        }
        if(item.kind=="SERIES") {
            val seasons=d.episodes.map { it.season }.distinct().sorted()
            val active=season.takeIf { it in seasons } ?: seasons.firstOrNull() ?: 1
            item { LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) { items(seasons) { s -> FlowButton(tr("Saison")+" $s",{ season=s },accent=active==s) } } }
            item { LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                item { FlowButton("Télécharger la saison",{ vm.prepareDownload(item,episodes=d.episodes.filter { it.season==active }) },enabled=!downloadBusy && d.episodes.any { it.season==active }) }
                item { FlowButton("Sélectionner la saison",{ downloadSelection=downloadSelection+d.episodes.filter { it.season==active }.map { it.id } }) }
                if(downloadSelection.isNotEmpty()) {
                    item { FlowButton("Télécharger la sélection (${downloadSelection.size})",{ vm.prepareDownload(item,episodes=d.episodes.filter { it.id in downloadSelection }); downloadSelection=emptySet() },enabled=!downloadBusy) }
                    item { FlowButton("Désélectionner",{ downloadSelection=emptySet() }) }
                }
            } }
            if(!busy && d.episodes.isEmpty()) item { EmptyState("Aucun épisode disponible") }
            items(d.episodes.filter { it.season==active },key={ it.id }) { e ->
                val p=progress.find { it.episode==e.id }
                FocusCard(Modifier.fillMaxWidth(),Panel,{ vm.play(item,e,resume=p?.position?.let { it>0 }==true) }) {
                    Row(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically) {
                        FlowButton(if(e.id in downloadSelection) "✓" else "□",{ downloadSelection=if(e.id in downloadSelection) downloadSelection-e.id else downloadSelection+e.id },Modifier.semanticsLabel("Sélectionner ${e.title}"))
                        if(e.image.isNotEmpty()) AsyncImage(e.image,null,Modifier.width(100.dp).height(60.dp).clip(RoundedCornerShape(8.dp)),contentScale=ContentScale.Crop)
                        Column(Modifier.weight(1f)) { Text("${e.number}. ${e.title}",fontWeight=FontWeight.Bold,color=Color.White); Text(e.duration,fontSize=12.sp,color=Color.LightGray); if(e.plot.isNotBlank()) Text(e.plot,maxLines=2,fontSize=12.sp,color=Color.LightGray); if(p!=null && p.duration>0) LinearProgressIndicator(progress={ (p.position.toFloat()/p.duration).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth()) }
                        if(p?.watched==true) Icon(FlowIcons.Check,tr("Regardé"),tint=Electric)
                        FlowIcon(FlowIcons.Download,"Télécharger ${e.title}") { if(!downloadBusy) vm.prepareDownload(item,e) }
                    }
                }
            }
        }
    }
}

@Composable fun EpgScreen(vm: FlowViewModel) {
    val epg by vm.epg.collectAsStateWithLifecycle()
    val content by vm.selected.collectAsStateWithLifecycle()
    val now=System.currentTimeMillis()
    Column {
        Text(tr("Guide des programmes")+" · "+content?.title.orEmpty(),fontSize=24.sp,fontWeight=FontWeight.Bold)
        if(epg.isEmpty()) EmptyState("Guide indisponible auprès du fournisseur.")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(epg) { p -> Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(12.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(SimpleDateFormat("EEE dd/MM HH:mm",Locale.getDefault()).format(Date(p.start))+" – ${time(p.end)}",color=Electric)
                Text(p.title,fontWeight=FontWeight.Bold); if(p.description.isNotBlank()) Text(p.description)
                if(content!=null && content!!.catchup>0 && p.start<now && p.archive && p.start>now-content!!.catchup*86_400_000L) FlowButton("Regarder en rattrapage",{ vm.play(content!!,catchup=p) },accent=true)
            } }
        }
    }
}
@Composable fun SearchScreen(vm: FlowViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val watches by vm.watches.collectAsStateWithLifecycle()
    LaunchedEffect(query) { vm.globalSearch(query) }
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(tr("Recherche globale"),fontSize=24.sp,fontWeight=FontWeight.Bold)
        Field(query,{ query=it },"Rechercher TV, films et séries")
        Text(tr("Les groupes masqués sont exclus des résultats."),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(query.isNotBlank() && results.isEmpty()) EmptyState("Aucun résultat")
        LazyVerticalGrid(columns=GridCells.Adaptive(145.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            items(results,key={ it.kind+it.id }) { c -> ContentTile(c,watches.find { it.kind==c.kind && it.id==c.id },Modifier,{ vm.choose(c); if(c.kind=="TV") vm.task { val g=vm.repo.dao.groups(c.account,c.kind).find { it.id==c.category }; if(!vm.settings.value.parental || vm.parentalUnlocked.value || !GroupFilter.adult(c.title+" "+g?.name.orEmpty())) vm.play(c) } },{ vm.toggleFavorite(c) }) }
        }
    }
}
@Composable fun LibraryScreen(vm: FlowViewModel) {
    val section by vm.section.collectAsStateWithLifecycle()
    val watches by vm.watches.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf("ALL") }
    var clear by remember { mutableStateOf(false) }
    val list=watches.filter { (kind=="ALL" || it.kind==kind) && when(section) { "favorites"->it.favorite; "continue"->it.kind!="TV" && it.position>0 && !it.watched; else->it.time>0 } }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { listOf("favorites" to "Favoris","continue" to "Reprendre","history" to "Historique").forEach { (id,label) -> FlowButton(label,{ vm.section.value=id; if(id=="continue") kind="ALL" },accent=id==section) } }
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { item { FlowButton("Tous",{ kind="ALL" },accent=kind=="ALL") }; items(Kind.entries) { k -> FlowButton(k.label,{ kind=k.name },accent=kind==k.name) }; if(section=="history") item { FlowButton("Tout effacer",{ clear=true }) } }
        if(list.isEmpty()) EmptyState("Aucun élément")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(list,key={it.kind+it.id}) { w ->
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(12.dp)).padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(w.image.isNotEmpty()) AsyncImage(w.image,null,Modifier.size(52.dp),contentScale=ContentScale.Fit)
                Column(Modifier.weight(1f)) { Text(w.title,fontWeight=FontWeight.Bold); if(w.episodeTitle.isNotEmpty()) Text(w.episodeTitle,fontSize=12.sp); if(w.position>0 && w.duration>0) LinearProgressIndicator(progress={ (w.position.toFloat()/w.duration).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth()) }
                FlowButton("Ouvrir",{ vm.task { vm.repo.dao.content(w.account,w.kind,w.id)?.let { vm.choose(it); if(it.kind=="TV") { val g=vm.repo.dao.groups(it.account,it.kind).find { g -> g.id==it.category }; if(!vm.settings.value.parental || vm.parentalUnlocked.value || !GroupFilter.adult(it.title+" "+g?.name.orEmpty())) vm.play(it) } } } })
                if(section=="history") FlowButton("Supprimer",{ vm.clearHistory(w.id,w.kind) })
                if(section=="favorites") FlowButton("Retirer",{ vm.toggleFavorite(Content(w.account,w.kind,w.id,w.category,w.title,w.image)) })
            }
        } }
    }
    if(clear) AlertDialog(onDismissRequest={ clear=false },title={ Text(tr("Effacer tout l’historique ?")) },text={ Text(tr("Les favoris seront conservés.")) },confirmButton={ FlowButton("Effacer",{ vm.clearHistory(); clear=false }) },dismissButton={ FlowButton("Annuler",{ clear=false }) })
}

@Composable fun Toggle(label: String,value: Boolean,onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { Text(tr(label),Modifier.weight(1f)); if(LocalTv.current) FlowButton(if(value) "Activé" else "Désactivé",{ onChange(!value) },accent=value) else Switch(value,onChange) }
}
@Composable fun PinDialog(title: String,onDismiss: ()->Unit,onConfirm: (String)->Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=onDismiss,title={ Text(tr(title)) },text={ FlowTextField(pin,{ pin=it.filter(Char::isDigit).take(8) },label={ Text(tr("Code PIN (4 à 8 chiffres)")) },visualTransformation=PasswordVisualTransformation(),keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=KeyboardType.NumberPassword),singleLine=true) },confirmButton={ FlowButton("Valider",{ onConfirm(pin) },enabled=pin.length>=4) },dismissButton={ FlowButton("Annuler",onDismiss) })
}

@Composable fun SettingsScreen(vm: FlowViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val unlocked by vm.parentalUnlocked.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var setPin by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<Account?>(null) }
    var notice by remember { mutableStateOf("") }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if(uri!=null) vm.task {
        val a=account ?: return@task
        val text=vm.repo.exportPreferences(a.id)
        withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) } ?: error("Fichier inaccessible") }
        notice="Préférences sauvegardées. Aucun identifiant n’est inclus."
    } }
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) vm.task {
        val a=account ?: return@task
        val text=withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { stream -> val out=java.io.ByteArrayOutputStream(); val buffer=ByteArray(8192); while(true) { val n=stream.read(buffer); if(n<0) break; require(out.size()+n<=2_000_000); out.write(buffer,0,n) }; out.toString("UTF-8") } ?: error("Fichier inaccessible") }
        vm.repo.importPreferences(a.id,text); notice="Préférences restaurées pour l’abonnement actif."
    } }
    if(settings.parental && !unlocked) {
        PinDialog("Déverrouiller les réglages",{ vm.navigate("home") },{ value -> vm.task { if(vm.prefs.checkPin(value)) vm.parentalUnlocked.value=true else vm.error.value="Code PIN incorrect." } }); return
    }
    LazyColumn(verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Text(tr("Réglages"),fontSize=26.sp,fontWeight=FontWeight.Bold) }
        item { SharingSettings(vm) }
        item { Text(tr("Abonnements"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold) }
        items(accounts,key={it.id}) { a -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(a.name,fontWeight=FontWeight.Bold); Text(a.server,fontSize=12.sp); if(a.updated>0) Text(tr("Actualisé le")+" "+SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.getDefault()).format(Date(a.updated)),fontSize=12.sp) }
            FlowButton(if(account?.id==a.id) "Actif" else "Activer",{ vm.closePlayer(); vm.task { vm.prefs.active(a.id) } },accent=account?.id==a.id)
            FlowButton("Supprimer",{ delete=a })
        } }
        item { FlowButton("Ajouter un abonnement",{ vm.navigate("login") }) }
        item { Text(tr("Groupes"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { Kind.entries.forEach { k -> FlowButton(k.label,{ vm.kind.value=k; vm.navigate("groups") }) } } }
        item { Text(tr("Lecteur vidéo"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); Toggle("Épisode suivant automatique",settings.autoplay,{ vm.task { vm.prefs.bool("autoplay",it) } }) }
        item { FlowButton("Paramètres des téléchargements",{ vm.navigate("download_settings") }) }
        item { Text(tr("Tampon de lecture (secondes)")); LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { items(listOf(5,15,30,60)) { n -> FlowButton("$n",{ vm.task { vm.prefs.number("buffer",n) } },accent=settings.buffer==n) } } }
        item { Text(tr("Catalogue"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); FlowButton("Actualiser maintenant",{ vm.requestRefresh() }) }
        item { Text(tr("Actualisation automatique")); LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { items(listOf(0,6,12,24,48)) { h -> FlowButton(if(h==0) "Désactivée" else "$h h",{ vm.task { vm.prefs.number("refresh",h) } },accent=settings.refreshHours==h) } } }
        item { Toggle("Thème sombre",settings.dark,{ vm.task { vm.prefs.bool("dark",it) } }) }
        item { Text(tr("Langue")); Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) { FlowButton("Français",{ vm.task { vm.prefs.language("fr") } },accent=settings.language=="fr"); FlowButton("English",{ vm.task { vm.prefs.language("en") } },accent=settings.language=="en") } }
        item { Text(tr("Contrôle parental"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); Text(tr("Un code protège les contenus des groupes ADULT, XXX, PORN et EROTIC ainsi que les réglages."),fontSize=13.sp); FlowButton(if(settings.parental) "Modifier le code PIN" else "Activer le code PIN",{ setPin=true }); if(settings.parental) FlowButton("Désactiver le contrôle parental",{ vm.task { vm.prefs.removePin(); vm.parentalUnlocked.value=false } }) }
        item { Text(tr("Données locales"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); FlowButton("Effacer le cache des images",{ vm.task { withContext(Dispatchers.IO) { coil.Coil.imageLoader(context).memoryCache?.clear(); coil.Coil.imageLoader(context).diskCache?.clear() }; notice="Cache des images effacé." } }) }
        item { FlowButton("Sauvegarder les préférences",{ try { exporter.launch("IPTVFlow-preferences.json") } catch(_:Exception) { vm.error.value="Aucun sélecteur de fichiers disponible sur cet appareil." } }); FlowButton("Restaurer les préférences",{ try { importer.launch(arrayOf("application/json","text/plain")) } catch(_:Exception) { vm.error.value="Aucun sélecteur de fichiers disponible sur cet appareil." } }); Text(tr("La sauvegarde contient les réglages et les groupes de l’abonnement actif. Elle ne contient ni identifiants, ni PIN, ni catalogue."),fontSize=12.sp) }
        item { Text(tr("À propos"),color=Electric,fontSize=18.sp,fontWeight=FontWeight.Bold); Text("IPTV Flow · ${BuildConfig.VERSION_NAME}\nKotlin · Compose · Media3\n"+tr("Aucun abonnement ni flux fourni.")); if(notice.isNotBlank()) Text(tr(notice),color=Electric) }
    }
    if(setPin) PinDialog("Définir un code PIN",{ setPin=false },{ value -> vm.task { withContext(Dispatchers.IO) { vm.prefs.setPin(value) }; vm.parentalUnlocked.value=true; setPin=false } })
    delete?.let { a -> AlertDialog(onDismissRequest={ delete=null },title={ Text(tr("Supprimer l’abonnement ?")) },text={ Text(a.name+"\n"+tr("Ses données locales et ses identifiants seront effacés.")) },confirmButton={ FlowButton("Supprimer",{ vm.task { vm.repo.removeAccount(a.id) }; delete=null }) },dismissButton={ FlowButton("Annuler",{ delete=null }) }) }
}
