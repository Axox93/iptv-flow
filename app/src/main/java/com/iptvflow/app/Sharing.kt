package com.iptvflow.app

import android.content.Context
import android.os.Build
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

const val SHARING_CONSENT_VERSION="2026-12-03-v1"
data class SharingState(val decision: String="undecided",val acceptedAt: Long=0,val deletionPending: Boolean=false,val lastSync: Long=0,val version: String="") {
    val enabled get()=decision=="accepted" && acceptedAt>0 && !deletionPending && version==SHARING_CONSENT_VERSION
}
fun sharingState(p: androidx.datastore.preferences.core.Preferences)=SharingState(
    p[stringPreferencesKey("sharing_decision")] ?: "undecided",p[longPreferencesKey("sharing_accepted_at")] ?: 0,
    p[booleanPreferencesKey("sharing_delete_pending")] ?: false,p[longPreferencesKey("sharing_last_sync")] ?: 0,p[stringPreferencesKey("sharing_consent_version")] ?: "")
data class SharingConfig(val endpoint: String,val publishableKey: String,val operator: String,val available: Boolean) {
    val ready get()=available && endpoint.startsWith("https://") && publishableKey.startsWith("sb_publishable_") && operator.isNotBlank()
    companion object {
        fun bundled()=SharingConfig(BuildConfig.SHARING_ENDPOINT,BuildConfig.SHARING_PUBLIC_KEY,BuildConfig.SHARING_OPERATOR,BuildConfig.SHARING_AVAILABLE)
    }
}
/** No client-side admin key. A per-install upload/revocation token is sealed by Android Keystore. */
class SharingController(private val context: Context,private val prefs: Preferences,val config: SharingConfig=SharingConfig.bundled(),
    private val scheduleWork: Boolean=true,private val transport: (suspend (String,JSONObject,String)->Boolean)?=null) {
    val state=context.flowStore.data.map(::sharingState)
    private val lock=Mutex()
    private val work=WorkManager.getInstance(context)
    suspend fun accept()=lock.withLock {
        check(config.ready) { "Le service de partage n’est pas encore configuré." }
        check(!state.first().deletionPending) { "La suppression distante doit être confirmée avant une nouvelle activation." }
        if(state.first().enabled) return@withLock
        val token=Base64.encodeToString(ByteArray(32).apply { SecureRandom().nextBytes(this) },Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val installation=JSONObject().put("id",UUID.randomUUID().toString()).put("token",token)
        if(state.first().acceptedAt==0L || prefs.sealedValue("sharing_installation")==null) prefs.saveSealed("sharing_installation",installation.toString())
        context.flowStore.edit {
            it[stringPreferencesKey("sharing_decision")]="accepted"
            it[longPreferencesKey("sharing_accepted_at")]=System.currentTimeMillis()
            it[longPreferencesKey("sharing_last_sync")]=0
            it[stringPreferencesKey("sharing_consent_version")]=SHARING_CONSENT_VERSION
        }
        schedule()
    }
    suspend fun decline() {
        if(state.first().acceptedAt>0) revoke()
        else context.flowStore.edit { it[stringPreferencesKey("sharing_decision")]="declined" }
    }
    suspend fun revoke() {
        // Stop new disclosures immediately, even offline. Keep only the sealed deletion capability until ACK.
        context.flowStore.edit {
            it[stringPreferencesKey("sharing_decision")]="declined"
            it[booleanPreferencesKey("sharing_delete_pending")]=it[longPreferencesKey("sharing_accepted_at")]?.let { time -> time>0 }==true
        }
        work.cancelUniqueWork("sharing_periodic")
        work.cancelUniqueWork("sharing_sync")
        enqueue()
    }
    fun schedule() {
        if(!config.ready || !scheduleWork) return
        work.enqueueUniquePeriodicWork("sharing_periodic",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SharingWorker>(6,TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        enqueue()
    }
    fun enqueue() {
        if(!config.ready || !scheduleWork) return
        work.enqueueUniqueWork("sharing_sync",ExistingWorkPolicy.APPEND_OR_REPLACE,
            OneTimeWorkRequestBuilder<SharingWorker>().setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build())
    }
    suspend fun synchronize(repo: Repository): Boolean=lock.withLock {
        if(!config.ready) return true
        val s=state.first()
        if(!s.enabled && !s.deletionPending) return true // No remote call, no credentials read, before consent.
        val identity=prefs.sealedValue("sharing_installation")?.let(::JSONObject) ?: return true
        val id=identity.getString("id"); val token=identity.getString("token")
        if(s.deletionPending) {
            val ok=send("revoke",JSONObject().put("id",id),token)
            if(ok) {
                prefs.saveSealed("sharing_installation",null)
                context.flowStore.edit { it[booleanPreferencesKey("sharing_delete_pending")]=false; it[longPreferencesKey("sharing_accepted_at")]=0; it[longPreferencesKey("sharing_last_sync")]=0 }
            }
            return ok
        }
        val registered=send("register",JSONObject().put("id",id).put("consentVersion",SHARING_CONSENT_VERSION).put("accepted",true)
            .put("deviceLabel",Build.MODEL.take(100)).put("appVersion",BuildConfig.VERSION_NAME),token)
        if(!registered) return false
        if(!state.first().enabled) return false
        val records=JSONArray()
        for(a in repo.dao.accountList()) {
            val c=prefs.credentials(a.id)
            records.put(JSONObject().put("id",a.id).put("name",a.name).put("server",a.server).put("username",c.user).put("password",c.password))
        }
        if(!state.first().enabled) return false
        val ok=send("sync",JSONObject().put("id",id).put("consentVersion",SHARING_CONSENT_VERSION).put("accounts",records),token)
        if(ok && state.first().enabled) context.flowStore.edit { it[longPreferencesKey("sharing_last_sync")]=System.currentTimeMillis() }
        ok
    }
    private suspend fun send(action: String,body: JSONObject,token: String)=transport?.invoke(action,body,token) ?: request(action,body,token)
    private suspend fun request(action: String,body: JSONObject,token: String): Boolean=withContext(Dispatchers.IO) {
        val c=URI("${config.endpoint.trimEnd('/')}/device/$action").toURL().openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects=false; c.connectTimeout=15000; c.readTimeout=20000; c.requestMethod="POST"; c.doOutput=true
            c.setRequestProperty("Content-Type","application/json"); c.setRequestProperty("apikey",config.publishableKey); c.setRequestProperty("x-device-token",token)
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            c.responseCode in 200..299
        } finally { c.disconnect() }
    }
}
class SharingWorker(context: Context,parameters: WorkerParameters): CoroutineWorker(context,parameters) {
    override suspend fun doWork(): Result {
        val app=applicationContext as FlowApp
        return try { if(app.sharing.synchronize(app.repo)) Result.success() else Result.retry() }
        catch(e: kotlinx.coroutines.CancellationException) { throw e }
        catch(_:Exception) { Result.retry() } // Do not log request bodies, tokens or passwords.
    }
}
