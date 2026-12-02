@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.datastore.preferences.core.*
import androidx.media3.common.*
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.*
import androidx.media3.datasource.cache.*
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.hls.HlsManifest
import androidx.media3.exoplayer.offline.*
import androidx.media3.exoplayer.scheduler.*
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DownloadOptions(val wifi: Boolean=true,val quality: Int=1080,val parallel: Int=2,val storage: String="",val autoDelete: Boolean=false,val autoNext: Boolean=false)
fun offlineOptions(p: androidx.datastore.preferences.core.Preferences)=DownloadOptions(
    p[booleanPreferencesKey("dl_wifi")] ?: true,p[intPreferencesKey("dl_quality")] ?: 1080,
    (p[intPreferencesKey("dl_parallel")] ?: 2).coerceIn(1,4),p[stringPreferencesKey("dl_storage")] ?: "",
    p[booleanPreferencesKey("dl_delete")] ?: false,p[booleanPreferencesKey("dl_next")] ?: false)

@Entity data class OfflineMeta(@PrimaryKey val id: String,val account: String,val kind: String,val contentId: String,
    val title: String,val contentJson: String,val episodeJson: String,val episodesJson: String,val plot: String,
    val image: String,val expected: Long,val quality: String,val adult: Boolean,val created: Long=System.currentTimeMillis())
@Dao interface OfflineDao {
    @Query("SELECT * FROM OfflineMeta ORDER BY created DESC") suspend fun all(): List<OfflineMeta>
    @Query("SELECT * FROM OfflineMeta WHERE id=:id") suspend fun get(id: String): OfflineMeta?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun put(meta: OfflineMeta)
    @Query("DELETE FROM OfflineMeta WHERE id=:id") suspend fun delete(id: String)
}
@Database(entities=[OfflineMeta::class],version=1,exportSchema=false)
abstract class OfflineDatabase: RoomDatabase() { abstract fun dao(): OfflineDao }
data class OfflineRow(val meta: OfflineMeta,val download: Download?,val available: Boolean,
    val speed: Double?=null,val bytes: Long=download?.bytesDownloaded ?: 0L) {
    val complete get() = download?.state==Download.STATE_COMPLETED
    // Capture progress as an immutable value: Media3 mutates DownloadProgress in place.
    val total get() = download?.contentLength?.takeIf { it>0 } ?: meta.expected
    val fraction get() = if(total>0) (bytes.toFloat()/total).coerceIn(0f,1f) else 0f
    val status get() = when {
        !available -> "Support de stockage déconnecté"
        download==null -> "Préparation"
        download.state==Download.STATE_COMPLETED -> "Disponible hors connexion"
        download.state==Download.STATE_STOPPED -> "En pause"
        download.state==Download.STATE_FAILED -> "Échec — réseau, espace ou accès fournisseur à vérifier"
        download.state==Download.STATE_REMOVING || download.state==Download.STATE_RESTARTING -> "Suppression en cours"
        download.state==Download.STATE_DOWNLOADING -> "Téléchargement"
        else -> "En attente du réseau ou d’une place disponible"
    }
}
data class OfflinePlan(val content: Content,val episode: Episode?,val detail: Detail,val url: String,val helper: DownloadHelper,
    val tracks: Boolean,val heights: List<Int>,val directSize: Long,val durationMs: Long,val bitrates: Map<Int,Int>) {
    fun selectedHeight(cap: Int)=if(heights.isEmpty()) 0 else heights.filter { cap<=0 || it<=cap }.maxOrNull() ?: heights.min()
    fun estimatedBytes(cap: Int)=if(directSize>0) directSize else (durationMs.toDouble()*(bitrates[selectedHeight(cap)] ?: 0)/8000).coerceIn(0.0,Long.MAX_VALUE.toDouble()).toLong()
}

object OfflineJson {
    fun content(c: Content)=JSONObject().put("account",c.account).put("kind",c.kind).put("id",c.id).put("category",c.category).put("title",c.title).put("image",c.image).put("extension",c.extension).toString()
    fun content(s: String): Content { val o=JSONObject(s); return Content(o.getString("account"),o.getString("kind"),o.getString("id"),o.getString("category"),o.getString("title"),o.optString("image"),o.optString("extension","mp4")) }
    fun episode(e: Episode?)=if(e==null) "" else JSONObject().put("id",e.id).put("title",e.title).put("season",e.season).put("number",e.number).put("extension",e.extension).put("duration",e.duration).put("plot",e.plot).put("image",e.image).toString()
    fun episode(s: String): Episode? { if(s.isBlank()) return null; val o=JSONObject(s); return Episode(o.getString("id"),o.getString("title"),o.getInt("season"),o.getInt("number"),o.getString("extension"),o.optString("duration"),o.optString("plot"),o.optString("image")) }
    fun episodes(list: List<Episode>)=JSONArray().apply { list.forEach { put(JSONObject(episode(it))) } }.toString()
    fun episodes(s: String): List<Episode> { val a=JSONArray(s); return (0 until a.length()).mapNotNull { episode(a.getJSONObject(it).toString()) } }
    fun id(c: Content,e: Episode?)=MessageDigest.getInstance("SHA-256").digest("${c.account}:${c.kind}:${c.id}:${e?.id.orEmpty()}".toByteArray()).joinToString("") { "%02x".format(it) }
}

class OfflineStore(val context: Context,private val prefs: Preferences) {
    val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    val options=context.flowStore.data.map(::offlineOptions).stateIn(scope,SharingStarted.Eagerly,DownloadOptions())
    val dao=Room.databaseBuilder(context,OfflineDatabase::class.java,"offline_metadata.db").build().dao()
    private val provider=StandaloneDatabaseProvider(context)
    val index=DefaultDownloadIndex(provider)
    private var engine: DownloadManager?=null
    private var mediaCache: SimpleCache?=null
    private var root: File?=null
    private val enqueueMutex=Mutex()
    private val speeds=DownloadSpeedTracker()
    private val http get()=DefaultHttpDataSource.Factory().setUserAgent("IPTVFlow/1.1 Android").setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000).setAllowCrossProtocolRedirects(false)
    val rows=flow { while(currentCoroutineContext().isActive) { emit(snapshot()); delay(1000) } }.stateIn(scope,SharingStarted.WhileSubscribed(5000),emptyList())
    init { scope.launch { options.collect { s -> engine?.let { it.maxParallelDownloads=s.parallel; it.requirements=requirements(s) } } } }
    fun locations(): List<Pair<String,File>> = buildList {
        add("Mémoire interne" to File(context.filesDir,"offline_media"))
        context.getExternalFilesDirs(null).filterNotNull().forEachIndexed { i,dir ->
            if(Environment.getExternalStorageState(dir)==Environment.MEDIA_MOUNTED) add((if(Environment.isExternalStorageRemovable(dir)) "Carte SD / USB ${i+1}" else "Stockage partagé interne") to File(dir,"offline_media"))
        }
    }
    private fun selectedRoot(s: DownloadOptions)=locations().firstOrNull { it.second.absolutePath==s.storage || s.storage.isBlank() && it==locations().first() }?.second
        ?: throw ProviderException("Le support de téléchargement est déconnecté. Reconnectez-le pour accéder aux fichiers.")
    fun available()=runCatching { selectedRoot(options.value).parentFile?.canWrite()==true }.getOrDefault(false)
    fun freeBytes(): Long=runCatching { selectedRoot(options.value).let { if(it.exists()) it.usableSpace else it.parentFile!!.usableSpace } }.getOrDefault(0)
    private fun requirements(s: DownloadOptions)=Requirements(Requirements.NETWORK or if(s.wifi) Requirements.NETWORK_UNMETERED else 0)
    fun manager(): DownloadManager {
        check(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())
        engine?.let { return it }
        val s=runBlocking(Dispatchers.IO) { context.flowStore.data.map(::offlineOptions).first() }
        val directory=selectedRoot(s)
        check(directory.exists() || directory.mkdirs()) { "Stockage indisponible" }
        root=directory
        val cache=SimpleCache(directory,NoOpCacheEvictor(),provider).also { mediaCache=it }
        val sink=CacheDataSink.Factory().setCache(cache)
        val guarded=DataSink.Factory { object: DataSink {
            val delegate=sink.createDataSink(); var written=0
            fun checkSpace() { if(directory.usableSpace<64L*1024*1024) throw IOException("Insufficient download space") }
            override fun open(dataSpec: DataSpec) { checkSpace(); delegate.open(dataSpec) }
            override fun write(buffer: ByteArray,offset: Int,length: Int) { written+=length; if(written>=1024*1024) { checkSpace(); written=0 }; delegate.write(buffer,offset,length) }
            override fun close()=delegate.close()
        } }
        val factory=CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(http).setCacheWriteDataSinkFactory(guarded)
        return DownloadManager(context,index,DefaultDownloaderFactory(factory,Executor { it.run() })).also { m ->
            engine=m; m.maxParallelDownloads=s.parallel; m.requirements=requirements(s); m.minRetryCount=3
            m.addListener(object: DownloadManager.Listener {
                override fun onDownloadRemoved(manager: DownloadManager,download: Download) { scope.launch { val old=dao.get(download.request.id); old?.image?.takeIf { it.startsWith(context.filesDir.absolutePath) }?.let { withContext(Dispatchers.IO) { File(it).delete() } }; dao.delete(download.request.id) } }
            })
        }
    }
    suspend fun snapshot(): List<OfflineRow> {
        val active=withContext(Dispatchers.Main.immediate) { engine?.currentDownloads?.associateBy { it.request.id }.orEmpty() }
        return withContext(Dispatchers.IO) {
            val metadata=dao.all()
            speeds.retain(metadata.mapTo(HashSet()) { it.id })
            val now=android.os.SystemClock.elapsedRealtime()
            metadata.map { meta ->
                val download=active[meta.id] ?: index.getDownload(meta.id)
                val bytes=download?.bytesDownloaded ?: 0L
                val accessible=available()
                val speed=speeds.sample(meta.id,bytes,now,accessible && download?.state==Download.STATE_DOWNLOADING)
                OfflineRow(meta,download,accessible,speed,bytes)
            }
        }
    }
    fun offlineFactory(): DataSource.Factory { manager(); if(!available()) throw ProviderException("Support de stockage déconnecté."); return CacheDataSource.Factory().setCache(mediaCache!!).setUpstreamDataSourceFactory(null).setCacheWriteDataSinkFactory(null) }
    suspend fun mediaItem(id: String): MediaItem=withContext(Dispatchers.IO) { index.getDownload(id)?.takeIf { it.state==Download.STATE_COMPLETED }?.request?.toMediaItem() ?: throw ProviderException("Ce téléchargement n’est pas encore disponible hors connexion.") }
    suspend fun prepare(c: Content,e: Episode?,detail: Detail,url: String): OfflinePlan=withContext(Dispatchers.Main.immediate) {
        require(c.kind!="TV") { "Le téléchargement est réservé aux films et aux épisodes." }
        if(!requirements(options.value).checkRequirements(context)) throw ProviderException("Connectez un réseau autorisé par les réglages de téléchargement avant la préparation.")
        val helper=DownloadHelper.Factory().setDataSourceFactory(http).setRenderersFactory(DefaultRenderersFactory(context).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)).create(MediaItem.fromUri(url))
        try {
            val tracks=withTimeout(45_000) { suspendCancellableCoroutine<Boolean> { cont ->
                helper.prepare(object: DownloadHelper.Callback {
                    override fun onPrepared(helper: DownloadHelper,tracksInfoAvailable: Boolean) { if(cont.isActive) cont.resume(tracksInfoAvailable) }
                    override fun onPrepareError(helper: DownloadHelper,e: IOException) { if(cont.isActive) cont.resumeWithException(ProviderException("Téléchargement indisponible : vérifiez les droits, le réseau et que le flux est une vidéo à la demande compatible.")) }
                })
            } }
            val formats=if(tracks) (0 until helper.periodCount).flatMap { p -> val groups=helper.getTrackGroups(p); (0 until groups.length).flatMap { g -> (0 until groups[g].length).map { groups[g].getFormat(it) } } } else emptyList()
            if(formats.any { it.drmInitData!=null }) throw ProviderException("Ce contenu est protégé par DRM. Une licence hors ligne du fournisseur est nécessaire ; téléchargement non pris en charge.")
            val heights=formats.map { it.height }.filter { it>0 }.distinct().sortedDescending()
            val manifest=helper.manifest as? HlsManifest
            if(manifest?.mediaPlaylist?.hasEndTag==false) throw ProviderException("Le téléchargement est réservé aux flux HLS à la demande terminés.")
            val size=if(manifest==null) withContext(Dispatchers.IO) { val ds=http.createDataSource(); try { ds.open(DataSpec.Builder().setUri(url).setHttpMethod(DataSpec.HTTP_METHOD_HEAD).build()).coerceAtLeast(0) } catch(_:IOException) { 0L } finally { ds.close() } } else 0L
            val audio=formats.filter { it.height<=0 }.maxOfOrNull { it.bitrate.coerceAtLeast(0) } ?: 128_000
            val bitrates=formats.filter { it.height>0 }.groupBy { it.height }.mapValues { (_,f) -> (f.maxOfOrNull { it.bitrate.coerceAtLeast(0) } ?: 0)+audio }
            OfflinePlan(c,e,detail,url,helper,tracks,heights,size,manifest?.mediaPlaylist?.durationUs?.div(1000) ?: 0L,bitrates)
        } catch(t: Throwable) {
            helper.release()
            if(t is TimeoutCancellationException) throw ProviderException("Le délai de préparation du téléchargement est dépassé. Vérifiez le réseau et réessayez.")
            throw t
        }
    }
    suspend fun enqueue(plan: OfflinePlan,height: Int,adult: Boolean): String=enqueueMutex.withLock {
        withContext(Dispatchers.Main.immediate) {
            val id=OfflineJson.id(plan.content,plan.episode)
            val existing=withContext(Dispatchers.IO) { index.getDownload(id) }
            if(existing!=null && existing.state!=Download.STATE_FAILED) return@withContext id
            val actualHeight=plan.selectedHeight(height)
            if(plan.tracks) for(p in 0 until plan.helper.periodCount) plan.helper.replaceTrackSelections(p,DownloadHelper.DEFAULT_TRACK_SELECTOR_PARAMETERS.buildUpon().setMaxVideoSize(Int.MAX_VALUE,if(actualHeight<=0) Int.MAX_VALUE else actualHeight).setPreferredAudioLanguage("fr").build())
            val request=plan.helper.getDownloadRequest(id,null)
            val estimate=plan.estimatedBytes(height)
            val reserved=withContext(Dispatchers.IO) { dao.all().filter { it.id!=id }.sumOf { m -> val d=index.getDownload(m.id); if(d?.state==Download.STATE_COMPLETED) 0L else (m.expected-(d?.bytesDownloaded ?: 0L)).coerceAtLeast(0) } }
            if(freeBytes().toDouble()<reserved.toDouble()+(if(estimate>0) estimate.toDouble() else 256.0*1024*1024)+64.0*1024*1024) throw ProviderException("Espace insuffisant pour ce téléchargement et la file d’attente. Libérez de la place ou choisissez un autre support.")
            val image=savePoster(id,plan.content.image)
            val meta=OfflineMeta(id,plan.content.account,plan.content.kind,plan.content.id,
                plan.content.title+(plan.episode?.let { " · S${it.season} E${it.number} — ${it.title}" } ?: ""),OfflineJson.content(plan.content),OfflineJson.episode(plan.episode),OfflineJson.episodes(plan.detail.episodes),plan.episode?.plot?.ifBlank { plan.detail.plot } ?: plan.detail.plot,image,estimate,if(actualHeight>0) "${actualHeight}p" else "Original",adult)
            withContext(Dispatchers.IO) { dao.put(meta) }
            try { manager(); DownloadService.sendAddDownload(context,FlowDownloadService::class.java,request,true) }
            catch(e: Exception) { withContext(Dispatchers.IO) { dao.delete(id); if(image.isNotBlank()) File(image).delete() }; throw ProviderException("Impossible de lancer le téléchargement. Vérifiez le stockage et les autorisations Android.") }
            id
        }
    }
    private suspend fun savePoster(id: String,url: String): String=withContext(Dispatchers.IO) {
        if(!url.startsWith("http://") && !url.startsWith("https://")) return@withContext ""
        val file=File(context.filesDir,"offline_posters/$id.image"); file.parentFile!!.mkdirs()
        val ds=http.createDataSource()
        try { ds.open(DataSpec(Uri.parse(url))); file.outputStream().use { out -> val b=ByteArray(8192); var total=0; while(true){ val n=ds.read(b,0,b.size); if(n<0) break; total+=n; if(total>8*1024*1024) throw IOException("Poster too large"); out.write(b,0,n) } }; file.absolutePath }
        catch(_:IOException) { file.delete(); "" } finally { ds.close() }
    }
    fun pause(id: String) { manager(); DownloadService.sendSetStopReason(context,FlowDownloadService::class.java,id,1,false) }
    suspend fun resume(id: String)=withContext(Dispatchers.Main.immediate) {
        manager()
        val entry=withContext(Dispatchers.IO) { index.getDownload(id) } ?: throw ProviderException("Préparation interrompue. Annulez cette entrée puis relancez son téléchargement depuis la fiche.")
        if(entry.state==Download.STATE_FAILED) DownloadService.sendAddDownload(context,FlowDownloadService::class.java,entry.request,true)
        else DownloadService.sendSetStopReason(context,FlowDownloadService::class.java,id,0,true)
        DownloadService.sendResumeDownloads(context,FlowDownloadService::class.java,true)
    }
    suspend fun remove(id: String) = withContext(Dispatchers.Main.immediate) {
        val entry=withContext(Dispatchers.IO) { index.getDownload(id) }
        if(entry==null) { val old=dao.get(id); withContext(Dispatchers.IO) { old?.image?.takeIf { it.startsWith(File(context.filesDir,"offline_posters").absolutePath+File.separator) }?.let { File(it).delete() } }; dao.delete(id) }
        else {
            manager()
            try { DownloadService.sendRemoveDownload(context,FlowDownloadService::class.java,id,true) }
            catch(_:IllegalStateException) { manager().removeDownload(id) }
        }
    }
    fun startExisting() { if(engine==null && available()) { manager(); DownloadService.start(context,FlowDownloadService::class.java) } }
    suspend fun setStorage(path: String) {
        if(withContext(Dispatchers.IO) { dao.all().isNotEmpty() }) throw ProviderException("Supprimez les téléchargements avant de changer de support. Les fichiers existants ne sont jamais déplacés automatiquement.")
        withContext(Dispatchers.Main.immediate) {
            if(engine!=null) { context.stopService(Intent(context,FlowDownloadService::class.java)); engine!!.release(); engine=null; withContext(Dispatchers.IO) { mediaCache?.release() }; mediaCache=null; root=null; DownloadService.clearDownloadManagerHelpers() }
            context.flowStore.edit { it[stringPreferencesKey("dl_storage")]=path }
        }
    }
    suspend fun onClosed(request: PlayRequest,position: Long,duration: Long) {
        if(request.offlineId.isNotBlank() && options.value.autoDelete && duration>0 && position>=duration*0.95) withContext(Dispatchers.Main.immediate) { remove(request.offlineId) }
    }
}

class FlowDownloadService: DownloadService(110,1000,"iptv_downloads",R.string.download_channel,0) {
    private val store get()=(application as FlowApp).offline
    override fun getDownloadManager()=store.manager()
    override fun getScheduler(): Scheduler?=PlatformScheduler(this,111)
    override fun onTimeout(startId: Int,fgsType: Int) { store.manager().pauseDownloads(); stopSelf() }
    override fun getForegroundNotification(downloads: MutableList<Download>,notMetRequirements: Int): Notification {
        val intent=PendingIntent.getActivity(this,110,Intent(this,MainActivity::class.java).putExtra("downloads",true),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification=DownloadNotificationHelper(this,"iptv_downloads").buildProgressNotification(this,R.drawable.ic_flow,intent,"Téléchargements IPTV Flow",downloads,notMetRequirements)
        return notification
    }
}
