@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.*
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class,FlowPreview::class)
class FlowViewModel(app: Application): AndroidViewModel(app) {
    val repo=(app as FlowApp).repo
    val prefs=repo.prefs
    val offline=(app as FlowApp).offline
    val sharing=(app as FlowApp).sharing
    val sharingState=sharing.state.stateIn(viewModelScope,SharingStarted.Eagerly,SharingState())
    val sharingPrompt=MutableStateFlow(false)
    val downloadPlan=MutableStateFlow<OfflinePlan?>(null)
    val downloadBatch=MutableStateFlow<List<Episode>>(emptyList())
    val downloadBusy=MutableStateFlow(false)
    val downloadNotice=MutableStateFlow("")
    val pendingOffline=MutableStateFlow<OfflineRow?>(null)
    val settings=prefs.settings.stateIn(viewModelScope,SharingStarted.Eagerly,Settings())
    val accounts=repo.dao.accounts().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val account=combine(settings,accounts) { s,a -> a.find { it.id==s.active } }.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    val kind=MutableStateFlow(Kind.TV)
    val category=MutableStateFlow("")
    val query=MutableStateFlow("")
    val sort=MutableStateFlow("alpha")
    val busy=MutableStateFlow(false)
    val status=MutableStateFlow("")
    val refreshChoice=MutableStateFlow(false)
    val refreshSummary=MutableStateFlow("")
    val error=MutableStateFlow<String?>(null)
    val screen=MutableStateFlow("home")
    val section=MutableStateFlow("favorites")
    val selected=MutableStateFlow<Content?>(null)
    val detail=MutableStateFlow<Detail?>(null)
    val detailBusy=MutableStateFlow(false)
    val epg=MutableStateFlow<List<Programme>>(emptyList())
    val searchResults=MutableStateFlow<List<Content>>(emptyList())
    val playback=MutableStateFlow<PlayRequest?>(null)
    val playbackUrl=MutableStateFlow("")
    val parentalUnlocked=MutableStateFlow(false)
    val pendingProtected=MutableStateFlow<Content?>(null)
    val groups=combine(account,kind) { a,k -> a?.id.orEmpty() to k.name }.flatMapLatest { (a,k) -> repo.dao.groupRows(a,k) }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val watches=account.flatMapLatest { repo.dao.watches(it?.id.orEmpty()) }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val episodeProgress=selected.flatMapLatest { repo.dao.episodes(it?.account.orEmpty(),it?.id.orEmpty()) }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val contents=combine(account,kind,category,query.debounce(250),sort) { a,k,c,q,s -> arrayOf(a?.id.orEmpty(),k.name,c,q,s) }.flatMapLatest { args -> Pager(PagingConfig(pageSize=60,prefetchDistance=20,enablePlaceholders=false)) { repo.dao.page(args[0],args[1],args[2],escapeLike(args[3]),args[4]) }.flow }.cachedIn(viewModelScope)
    private var detailJob: Job?=null
    private val backStack=ArrayDeque<String>()
    init {
        viewModelScope.launch {
            val s=sharing.state.first()
            if(s.enabled) sharing.schedule() else if(s.deletionPending) sharing.enqueue()
        }
        viewModelScope.launch { settings.map { it.refreshHours }.distinctUntilChanged().collect { (app as FlowApp).schedule(it) } }
        viewModelScope.launch { account.map { it?.id }.distinctUntilChanged().collect { if(playback.value?.offlineId.isNullOrBlank()) closePlayer(); parentalUnlocked.value=false; selected.value=null; detail.value=null; category.value=""; query.value="" } }
        viewModelScope.launch { combine(accounts,sharingState) { a,s -> a.isNotEmpty() && (s.decision=="undecided" || s.decision=="accepted" && s.version!=SHARING_CONSENT_VERSION && !s.deletionPending) }.collect { ask ->
            if(ask && sharing.config.ready) sharingPrompt.value=true
        } }
    }
    fun task(block: suspend ()->Unit) = viewModelScope.launch { try { block() } catch(e:CancellationException) { throw e } catch(e:Exception) { error.value=friendly(e) } }
    fun login(name: String,server: String,user: String,password: String) { if(busy.value) return; task { busy.value=true; status.value="Vérification de l’abonnement…"; try { val a=repo.login(name,server,user,password); backStack.clear(); screen.value="home"; repo.refresh(a) { status.value=it } } finally { busy.value=false; status.value="" } } }
    fun requestRefresh() { if(!busy.value && account.value!=null) refreshChoice.value=true }
    fun refresh(kinds: Set<Kind> = Kind.entries.toSet()) {
        if(busy.value) return
        val a=account.value ?: return
        busy.value=true; refreshChoice.value=false; refreshSummary.value=""
        task { try {
            val report=repo.refresh(a,kinds) { status.value=it }
            if(account.value?.id==a.id) refreshSummary.value=report.summary()
        } finally { busy.value=false; status.value="" } }
    }
    fun navigate(value: String) { if(value==screen.value) return; if(value=="home") backStack.clear() else backStack.addLast(screen.value); if(playback.value?.preview==true) closePlayer(); screen.value=value; error.value=null }
    fun open(k: Kind) { closePlayer(); backStack.clear(); backStack.addLast("home"); kind.value=k; category.value=""; query.value=""; selected.value=null; detail.value=null; screen.value="catalog" }
    fun choose(c: Content) {
        val current=playback.value
        if(c.kind=="TV" && current?.preview==true && current.content.account==c.account && current.content.id==c.id) {
            fullscreen()
            return
        }
        task {
        val g=repo.dao.groups(c.account,c.kind).find { it.id==c.category }
        if(settings.value.parental && !parentalUnlocked.value && GroupFilter.adult(c.title+" "+g?.name.orEmpty())) { pendingProtected.value=c; return@task }
        select(c)
    } }
    private fun select(c: Content) {
        selected.value=c; detail.value=null; epg.value=emptyList(); detailJob?.cancel()
        detailJob=viewModelScope.launch {
            detailBusy.value=true
            try { val a=account.value ?: return@launch; val credentials=prefs.credentials(a.id)
                if(c.kind=="TV") { if(screen.value=="catalog") play(c,preview=true); epg.value=repo.api.epg(a,credentials,c.id) }
                else { navigate("detail"); detail.value=repo.api.detail(a,credentials,c) }
            } catch(e:CancellationException) { throw e } catch(e:Exception) { error.value=friendly(e); if(c.kind!="TV") detail.value=Detail() } finally { detailBusy.value=false }
        }
    }
    fun checkProtected(pin: String) { task { if(prefs.checkPin(pin)) { parentalUnlocked.value=true; pendingProtected.value?.let { select(it); if(it.kind=="TV" && screen.value!="catalog") play(it) }; pendingProtected.value=null } else error.value="Code PIN incorrect." } }
    fun play(c: Content,episode: Episode?=null,resume: Boolean=false,preview: Boolean=false,catchup: Programme?=null) { task {
        if(c.kind!="TV" && catchup==null) {
            val existing=offline.snapshot().find { it.meta.id==OfflineJson.id(c,episode) && it.complete && it.available }
            if(existing!=null) { playOffline(existing,resume); return@task }
        }
        val a=account.value ?: return@task
        val group=repo.dao.groups(c.account,c.kind).find { it.id==c.category }
        if(group?.visible!=true) { error.value="Ce contenu appartient à un groupe masqué ou indisponible."; return@task }
        if(settings.value.parental && !parentalUnlocked.value && GroupFilter.adult(c.title+" "+group.name)) { pendingProtected.value=c; return@task }
        val old=repo.dao.watch(c.account,c.kind,c.id)
        val ep=episode ?: if(resume && c.kind=="SERIES") detail.value?.episodes?.find { it.id==old?.episode } else null
        if(c.kind=="SERIES" && ep==null) { error.value="Sélectionnez un épisode disponible."; return@task }
        val episodeSaved=if(ep!=null && resume) repo.dao.episodes(c.account,c.id).first().find { it.episode==ep.id } else null
        val position=if(!resume) 0L else if(ep!=null) { if(episodeSaved?.watched==true) 0 else episodeSaved?.position ?: 0 } else if(old?.watched!=true) old?.position ?: 0 else 0
        val request=PlayRequest(c,ep,position,catchup,preview)
        playbackUrl.value=repo.api.stream(a,prefs.credentials(a.id),request)
        playback.value=request
    } }
    fun fullscreen() { playback.value?.let { playback.value=it.copy(preview=false) } }
    fun closePlayer() { playback.value=null; playbackUrl.value="" }
    fun zap(delta: Int) { task {
        val current=playback.value?.content ?: return@task
        val list=repo.dao.channels(current.account,current.category).filter { !settings.value.parental || parentalUnlocked.value || !GroupFilter.adult(it.title) }
        if(list.isEmpty()) return@task
        val next=list[Math.floorMod(list.indexOfFirst { it.id==current.id }+delta,list.size)]
        selected.value=next; play(next)
        val a=account.value ?: return@task; try { epg.value=repo.api.epg(a,prefs.credentials(a.id),next.id) } catch(_:Exception) { epg.value=emptyList() }
    } }
    fun nextEpisode() { task {
        val now=playback.value ?: return@task
        val metadata=if(now.offlineId.isNotBlank()) offline.dao.get(now.offlineId) else null
        val episodes=metadata?.let { OfflineJson.episodes(it.episodesJson) } ?: detail.value?.episodes ?: return@task
        val index=episodes.indexOfFirst { it.id==now.episode?.id }
        if(index>=0 && index+1<episodes.size) {
            if(now.offlineId.isNotBlank()) { offline.snapshot().find { it.meta.id==OfflineJson.id(now.content,episodes[index+1]) && it.complete && it.available }?.let { playOffline(it) } }
            else play(now.content,episodes[index+1])
        }
    } }
    fun prepareDownload(c: Content,e: Episode?=null,episodes: List<Episode> = emptyList()) { if(downloadBusy.value) return; task {
        downloadBusy.value=true
        try {
            val a=repo.dao.accountList().find { it.id==c.account } ?: throw ProviderException("Reconnectez cet abonnement pour préparer un téléchargement.")
            val group=repo.dao.groups(c.account,c.kind).find { it.id==c.category }
            if(group?.visible!=true) throw ProviderException("Ce contenu appartient à un groupe masqué ou indisponible.")
            if(settings.value.parental && !parentalUnlocked.value && GroupFilter.adult(c.title+group.name)) { pendingProtected.value=c; return@task }
            downloadBatch.value=episodes
            val first=e ?: episodes.firstOrNull()
            downloadPlan.value?.helper?.release()
            downloadPlan.value=offline.prepare(c,first,detail.value ?: Detail(),repo.api.stream(a,prefs.credentials(a.id),PlayRequest(c,first)))
        } finally { downloadBusy.value=false }
    } }
    fun dismissDownload() { downloadPlan.value?.helper?.release(); downloadPlan.value=null; downloadBatch.value=emptyList() }
    fun confirmDownload(height: Int) { val plan=downloadPlan.value ?: return; val batch=downloadBatch.value; downloadPlan.value=null; downloadBatch.value=emptyList(); task {
        downloadBusy.value=true
        var count=0
        try {
            val group=repo.dao.groups(plan.content.account,plan.content.kind).find { it.id==plan.content.category }
            val adult=GroupFilter.adult(plan.content.title+group?.name.orEmpty())
            try { offline.enqueue(plan,height,adult); count++ } finally { plan.helper.release() }
            for(e in batch.filter { it.id!=plan.episode?.id }) {
                val a=repo.dao.accountList().find { it.id==plan.content.account } ?: break
                val next=offline.prepare(plan.content,e,plan.detail,repo.api.stream(a,prefs.credentials(a.id),PlayRequest(plan.content,e)))
                try { offline.enqueue(next,height,adult); count++ } finally { next.helper.release() }
            }
            downloadNotice.value="$count téléchargement(s) ajouté(s) à la file"
        } finally { downloadBusy.value=false }
    } }
    fun playOffline(row: OfflineRow,resume: Boolean=true) { task {
        if(!row.complete || !row.available) throw ProviderException("Ce téléchargement n’est pas disponible sur le stockage connecté.")
        if(settings.value.parental && !parentalUnlocked.value && row.meta.adult) { pendingOffline.value=row; return@task }
        val c=OfflineJson.content(row.meta.contentJson); val e=OfflineJson.episode(row.meta.episodeJson)
        val saved=if(e!=null) repo.dao.episodes(c.account,c.id).first().find { it.episode==e.id }?.let { if(it.watched) 0 else it.position } else repo.dao.watch(c.account,c.kind,c.id)?.let { if(it.watched) 0 else it.position }
        val media=offline.mediaItem(row.meta.id)
        playbackUrl.value=media.localConfiguration!!.uri.toString()
        playback.value=PlayRequest(c,e,if(resume) saved ?: 0 else 0,offlineId=row.meta.id,downloadedMedia=media)
    } }
    fun unlockOffline(pin: String) { task { if(prefs.checkPin(pin)) { parentalUnlocked.value=true; val row=pendingOffline.value; pendingOffline.value=null; row?.let { playOffline(it) } } else error.value="Code PIN incorrect." } }
    fun autoDownloadNext(request: PlayRequest) { if(!offline.options.value.autoNext || request.episode==null) return; task {
        val meta=if(request.offlineId.isNotBlank()) offline.dao.get(request.offlineId) else null
        // Automatic downloading is limited to a series for which the user already authorised a download.
        val known=meta ?: offline.dao.all().firstOrNull { it.account==request.content.account && it.contentId==request.content.id && it.kind=="SERIES" } ?: return@task
        val episodes=OfflineJson.episodes(known.episodesJson)
        val index=episodes.indexOfFirst { it.id==request.episode.id }
        if(index<0 || index+1>=episodes.size) return@task
        val next=episodes[index+1]
        if(offline.snapshot().any { it.meta.id==OfflineJson.id(request.content,next) }) return@task
        val a=repo.dao.accountList().find { it.id==request.content.account } ?: return@task
        try {
            val plan=offline.prepare(request.content,next,Detail(episodes=episodes),repo.api.stream(a,prefs.credentials(a.id),PlayRequest(request.content,next)))
            try { offline.enqueue(plan,offline.options.value.quality,known.adult) } finally { plan.helper.release() }
        } catch(_:ProviderException) { /* Keep offline playback independent of network availability. */ }
    } }
    fun guide() { val c=selected.value ?: return; task { val a=account.value ?: return@task; epg.value=repo.api.epg(a,prefs.credentials(a.id),c.id,true); navigate("epg") } }
    fun search(value: String) { query.value=value }
    private var searchJob: Job?=null
    fun globalSearch(q: String) { searchJob?.cancel(); searchJob=task { delay(250); val a=account.value ?: return@task; if(q.isBlank()) searchResults.value=emptyList() else {
        val tokens=Regex("[\\p{L}\\p{N}]+").findAll(q).map { it.value }.toList()
        val indexed=if(tokens.isEmpty()) emptyList() else repo.dao.indexedSearch(a.id,tokens.joinToString(" ") { "\"$it*\"" })
        searchResults.value=if(indexed.isEmpty()) repo.dao.search(a.id,escapeLike(q)) else indexed
    } } }
    fun group(id: String,change: (GroupPref)->GroupPref) { task { repo.setGroup(account.value?.id ?: return@task,kind.value.name,id,change) } }
    fun bulk(ids: Set<String>,shown: Boolean?) { task { repo.bulk(account.value?.id ?: return@task,kind.value.name,ids,shown) } }
    fun saveRule(include: String,exclude: String,only: Boolean) { task { repo.saveRule(GroupRule(account.value?.id ?: return@task,kind.value.name,include,exclude,only),true) } }
    fun moveGroup(id: String,delta: Int) { task { val list=groups.value.map { it.id }.toMutableList(); val at=list.indexOf(id); val to=(at+delta).coerceIn(0,list.lastIndex); if(at>=0 && at!=to) { list.removeAt(at); list.add(to,id); repo.reorder(account.value?.id ?: return@task,kind.value.name,list) } } }
    fun toggleFavorite(c: Content) { task { repo.favorite(c) } }
    fun clearHistory(id: String="",k: String="") { task { val a=account.value ?: return@task; repo.db.withTransaction { repo.dao.clearHistory(a.id,id,k); if(k=="SERIES" || id.isEmpty()) repo.dao.clearEpisodes(a.id,id) } } }
    fun lastChannel() { task { watches.value.firstOrNull { it.kind=="TV" && it.time>0 }?.let { repo.dao.content(it.account,it.kind,it.id) }?.let { selected.value=it; play(it) } } }
    fun back() {
        when { playback.value?.preview==false -> closePlayer(); backStack.isNotEmpty() -> { closePlayer(); screen.value=backStack.removeLast() }; screen.value!="home" -> { closePlayer(); screen.value="home" }; else -> {} }
    }
    override fun onCleared() { downloadPlan.value?.helper?.release(); super.onCleared() }
    companion object {
        fun escapeLike(value: String) = value.replace("\\","\\\\").replace("%","\\%").replace("_","\\_")
        fun friendly(e: Exception): String = when(e) {
            is ProviderException -> e.message ?: "Le fournisseur n’a pas répondu."
            is java.net.SocketTimeoutException -> "Le serveur met trop de temps à répondre. Réessayez."
            is java.net.UnknownHostException -> "Serveur introuvable. Vérifiez l’adresse et votre connexion."
            is javax.net.ssl.SSLException -> "Connexion sécurisée impossible. Vérifiez le certificat du serveur."
            is java.io.IOException -> "Connexion interrompue. Vérifiez votre réseau, puis réessayez."
            is IllegalArgumentException -> "Saisie ou sauvegarde invalide. Vérifiez les champs et le format du fichier."
            is java.security.GeneralSecurityException -> "Impossible de déverrouiller les identifiants. Reconnectez l’abonnement."
            else -> "L’opération n’a pas abouti. Réessayez ou reconnectez l’abonnement."
        }
    }
}
