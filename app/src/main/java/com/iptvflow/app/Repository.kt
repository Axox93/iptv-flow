@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import android.os.SystemClock

data class RefreshReport(val added: Int,val changed: Int,val removed: Int,val networkMs: Long,val storageMs: Long) {
    fun summary(): String = "Catalogue à jour : $added ajout(s), $changed modification(s), $removed suppression(s). Réseau : ${seconds(networkMs)} s · Stockage : ${seconds(storageMs)} s"
    private fun seconds(ms: Long)=String.format(java.util.Locale.FRANCE,"%.1f",ms/1000.0)
}

open class FlowApp: Application() {
    val database by lazy { Room.databaseBuilder(this,FlowDatabase::class.java,"iptv_flow.db").build() }
    val prefs by lazy { Preferences(this) }
    open val sharing: SharingController by lazy { SharingController(this,prefs) }
    val repo by lazy { Repository(database,prefs) { sharing.enqueue() } }
    val offline by lazy { OfflineStore(this,prefs) }
    override fun onCreate() { super.onCreate(); androidx.media3.common.util.Log.setLogLevel(androidx.media3.common.util.Log.LOG_LEVEL_OFF) }
    fun schedule(hours: Int) {
        val manager=WorkManager.getInstance(this)
        if(hours==0) { manager.cancelUniqueWork("catalog_refresh"); return }
        manager.enqueueUniquePeriodicWork("catalog_refresh",ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<CatalogWorker>(hours.toLong(),TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }
}
class CatalogWorker(context: android.content.Context,params: WorkerParameters): CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val repo=(applicationContext as FlowApp).repo
        return try { for(account in repo.dao.accountList()) repo.refresh(account); Result.success() } catch(_:CancellationException) { throw CancellationException() } catch(_:Exception) { Result.retry() }
    }
}
class Repository(val db: FlowDatabase,val prefs: Preferences,private val accountsChanged: ()->Unit = {}) {
    val dao=db.dao()
    val api=Xtream()
    private val catalogMutex=Mutex()
    suspend fun login(name: String,server: String,user: String,password: String): Account {
        require(name.isNotBlank() && user.isNotBlank() && password.isNotBlank()) { "Renseignez tous les champs." }
        val account=Account(UUID.randomUUID().toString(),name.trim(),Xtream.server(server))
        val credentials=Credentials(user.trim(),password)
        api.authenticate(account,credentials)
        prefs.saveCredentials(account.id,credentials)
        dao.putAccount(account)
        prefs.active(account.id)
        accountsChanged()
        return account
    }
    suspend fun refresh(account: Account,kinds: Set<Kind> = Kind.entries.toSet(),progress: (String)->Unit = {}): RefreshReport = catalogMutex.withLock {
        require(kinds.isNotEmpty()) { "Sélectionnez une catégorie à actualiser." }
        // Parsing, comparisons and index preparation must never occupy the UI thread.
        withContext(Dispatchers.IO) {
        val networkStart=SystemClock.elapsedRealtime()
        val credentials=prefs.credentials(account.id)
        progress("Vérification de l’abonnement…")
        api.authenticate(account,credentials)
        val data=coroutineScope { Kind.entries.filter { it in kinds }.map { k -> async {
            progress("Récupération : ${k.label}")
            // Keep at most three simultaneous category requests, as before.
            val groups=api.groups(account,credentials,k)
            val content=api.catalog(account,credentials,k)
            progress("${k.label} : ${content.size} contenus reçus")
            Triple(k,groups,content)
        } }.awaitAll() }
        val networkMs=SystemClock.elapsedRealtime()-networkStart
        val storageStart=SystemClock.elapsedRealtime()
        var added=0; var changed=0; var removed=0
        // Download all selected categories before committing: any server error keeps the old catalogue.
        db.withTransaction {
            for((index,entry) in data.withIndex()) {
                val (k,groups,content)=entry
                progress("Enregistrement : ${k.label} (${index+1}/${data.size}) · ${content.size} contenus")
                val prefs=dao.prefs(account.id,k.name).associateBy { it.id }
                val rule=dao.rule(account.id,k.name) ?: GroupRule(account.id,k.name)
                val previousGroups=dao.groups(account.id,k.name).associateBy { it.id }
                val all=groups.toMutableList()
                val missing=content.map { it.category }.toSet()-groups.map { it.id }.toSet()
                all+=missing.map { Group(account.id,k.name,it,"Sans groupe ($it)") }
                val nextGroups=all.map { it.copy(visible=GroupFilter.visible(it.name,rule,prefs[it.id]?.shown)) }
                val groupIds=nextGroups.mapTo(HashSet()) { it.id }
                (previousGroups.keys-groupIds).toList().chunked(400).forEach { dao.deleteGroupIds(account.id,k.name,it) }
                nextGroups.filter { previousGroups[it.id]!=it }.chunked(400).forEach { dao.putGroups(it) }
                val previous=dao.catalog(account.id,k.name).associateBy { it.id }
                val nextIds=content.mapTo(HashSet()) { it.id }
                val deleted=(previous.keys-nextIds).toList()
                val updates=content.filter { previous[it.id]!=it }
                added+=updates.count { it.id !in previous }
                changed+=updates.count { it.id in previous }
                removed+=deleted.size
                deleted.chunked(400).forEach { dao.deleteContentIds(account.id,k.name,it) }
                updates.chunked(400).forEach { dao.putContent(it) }
                // Only additions, removals and changed titles affect the FTS index.
                val titles=updates.filter { previous[it.id]?.title!=it.title }
                val prefix="${account.id}:${k.name}:"
                (deleted+titles.map { it.id }).map { prefix+it }.chunked(400).forEach { dao.deleteSearchKeys(it) }
                titles.map { ContentSearch(key=prefix+it.id,title=it.title) }.chunked(400).forEach { dao.putSearch(it) }
            }
            // Preserve edits to account metadata while a network request is in flight.
            if(kinds==Kind.entries.toSet()) dao.accountList().find { it.id==account.id }?.let { dao.putAccount(it.copy(updated=System.currentTimeMillis())) }
        }
        RefreshReport(added,changed,removed,networkMs,SystemClock.elapsedRealtime()-storageStart).also { progress(it.summary()) }
        }
    }
    suspend fun recalc(a: String,k: String) {
        val rule=dao.rule(a,k) ?: GroupRule(a,k)
        val pref=dao.prefs(a,k).associateBy { it.id }
        dao.putGroups(dao.groups(a,k).map { it.copy(visible=GroupFilter.visible(it.name,rule,pref[it.id]?.shown)) })
    }
    suspend fun setGroup(a: String,k: String,id: String,change: (GroupPref)->GroupPref) = catalogMutex.withLock {
        db.withTransaction { dao.putPref(change(dao.prefs(a,k).find { it.id==id } ?: GroupPref(a,k,id))); recalc(a,k) }
    }
    suspend fun bulk(a: String,k: String,ids: Set<String>,shown: Boolean?) = catalogMutex.withLock {
        db.withTransaction { val current=dao.prefs(a,k).associateBy { it.id }; ids.forEach { dao.putPref((current[it] ?: GroupPref(a,k,it)).copy(shown=shown)) }; recalc(a,k) }
    }
    suspend fun saveRule(rule: GroupRule,resetManual: Boolean) = catalogMutex.withLock {
        db.withTransaction { dao.putRule(rule); if(resetManual) dao.prefs(rule.account,rule.kind).forEach { dao.putPref(it.copy(shown=null)) }; recalc(rule.account,rule.kind) }
    }
    suspend fun reorder(a: String,k: String,ids: List<String>) = catalogMutex.withLock {
        db.withTransaction { val prefs=dao.prefs(a,k).associateBy { it.id }; ids.forEachIndexed { index,id -> dao.putPref((prefs[id] ?: GroupPref(a,k,id)).copy(rank=index)) } }
    }
    suspend fun favorite(item: Content) = db.withTransaction {
        val old=dao.watch(item.account,item.kind,item.id) ?: watchFor(item).copy(time=0)
        dao.putWatch(old.copy(favorite=!old.favorite))
    }
    fun watchFor(c: Content) = Watch(c.account,c.kind,c.id,c.title,c.image,c.category,extension=c.extension)
    suspend fun record(request: PlayRequest,position: Long,duration: Long) = db.withTransaction {
        if(request.preview || request.catchup!=null) return@withTransaction
        val c=request.content
        val old=dao.watch(c.account,c.kind,c.id) ?: watchFor(c)
        val validDuration=duration.coerceAtLeast(0)
        val watched=validDuration>0 && position>=validDuration*0.95
        dao.putWatch(old.copy(position=position.coerceAtLeast(0),duration=validDuration,time=System.currentTimeMillis(),episode=request.episode?.id.orEmpty(),episodeTitle=request.episode?.title.orEmpty(),watched=watched))
        request.episode?.let { dao.putEpisode(EpisodeProgress(c.account,c.id,it.id,position.coerceAtLeast(0),validDuration,watched)) }
    }
    suspend fun removeAccount(a: String) = catalogMutex.withLock {
        db.withTransaction { for(k in Kind.entries) { dao.deleteContent(a,k.name); dao.deleteGroups(a,k.name) }; dao.clearIndex("$a:"); dao.deletePrefs(a); dao.deleteRules(a); dao.deleteWatches(a); dao.clearEpisodes(a); dao.deleteAccount(a) }
        prefs.deleteCredentials(a)
        prefs.active(dao.accountList().firstOrNull()?.id.orEmpty())
        accountsChanged()
    }
    suspend fun exportPreferences(a: String): String {
        val root=JSONObject().put("format","IPTVFlow-preferences-v1")
        val groups=JSONArray(); val rules=JSONArray()
        for(k in Kind.entries) {
            dao.prefs(a,k.name).forEach { groups.put(JSONObject().put("kind",it.kind).put("id",it.id).put("alias",it.alias ?: JSONObject.NULL).put("shown",it.shown ?: JSONObject.NULL).put("rank",it.rank).put("pinned",it.pinned)) }
            dao.rule(a,k.name)?.let { rules.put(JSONObject().put("kind",it.kind).put("include",it.include).put("exclude",it.exclude).put("onlyMatches",it.onlyMatches)) }
        }
        val s=prefs.settings.first()
        val downloads=prefs.downloads.first()
        root.put("downloads",JSONObject().put("wifi",downloads.wifi).put("quality",downloads.quality).put("parallel",downloads.parallel).put("delete",downloads.autoDelete).put("next",downloads.autoNext))
        return root.put("groups",groups).put("rules",rules).put("settings",JSONObject().put("dark",s.dark).put("autoplay",s.autoplay).put("buffer",s.buffer).put("refresh",s.refreshHours).put("language",s.language)).toString(2)
    }
    suspend fun importPreferences(a: String,text: String) = catalogMutex.withLock {
        require(text.length<=2_000_000) { "Fichier trop volumineux." }
        val root=JSONObject(text)
        require(root.optString("format")=="IPTVFlow-preferences-v1") { "Sauvegarde IPTV Flow non reconnue." }
        db.withTransaction {
            val groups=root.getJSONArray("groups")
            for(i in 0 until groups.length()) { val o=groups.getJSONObject(i); require(o.getString("kind") in Kind.entries.map { it.name }); dao.putPref(GroupPref(a,o.getString("kind"),o.getString("id"),if(o.isNull("alias")) null else o.getString("alias"),if(o.isNull("shown")) null else o.getBoolean("shown"),o.optInt("rank"),o.optBoolean("pinned"))) }
            val rules=root.getJSONArray("rules")
            for(i in 0 until rules.length()) { val o=rules.getJSONObject(i); require(o.getString("kind") in Kind.entries.map { it.name }); dao.putRule(GroupRule(a,o.getString("kind"),o.optString("include"),o.optString("exclude"),o.optBoolean("onlyMatches"))) }
            for(k in Kind.entries) recalc(a,k.name)
        }
        root.optJSONObject("settings")?.let { s -> prefs.bool("dark",s.optBoolean("dark",true)); prefs.bool("autoplay",s.optBoolean("autoplay",true)); prefs.number("buffer",s.optInt("buffer",15).coerceIn(5,60)); prefs.number("refresh",s.optInt("refresh",24).let { if(it in listOf(0,6,12,24,48)) it else 24 }); prefs.language(s.optString("language","fr").let { if(it in listOf("fr","en")) it else "fr" }) }
        root.optJSONObject("downloads")?.let { s -> prefs.bool("dl_wifi",s.optBoolean("wifi",true)); prefs.number("dl_quality",s.optInt("quality",1080).let { if(it in listOf(0,480,720,1080,2160)) it else 1080 }); prefs.number("dl_parallel",s.optInt("parallel",2).coerceIn(1,4)); prefs.bool("dl_delete",s.optBoolean("delete")); prefs.bool("dl_next",s.optBoolean("next")) }
    }
}
