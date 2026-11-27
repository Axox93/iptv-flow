package com.iptvflow.app

import android.util.Base64
import android.util.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

class ProviderException(message: String): Exception(message)
class Xtream {
    companion object {
        fun server(input: String): String {
            val text=input.trim().trimEnd('/')
            val uri=try { URI(if("://" in text) text else "http://$text") } catch (_:Exception) { throw ProviderException("Adresse du serveur invalide.") }
            require(uri.scheme in listOf("http","https") && !uri.host.isNullOrBlank() && uri.userInfo==null && uri.query==null && uri.fragment==null) { "Indiquez une adresse HTTP ou HTTPS, sans identifiant ni paramètres." }
            val path=uri.path.orEmpty().trimEnd('/').removeSuffix("/player_api.php").removeSuffix("/get.php")
            return URI(uri.scheme,null,uri.host,uri.port,path,null,null).toASCIIString().trimEnd('/')
        }
        fun enc(text: String): String = URLEncoder.encode(text,"UTF-8").replace("+","%20")
        fun safeImage(value: String): String = if(value.startsWith("https://") || value.startsWith("http://")) value else ""
    }
    private fun url(a: Account,c: Credentials,action: String="",params: String="") = "${a.server}/player_api.php?username=${enc(c.user)}&password=${enc(c.password)}${if(action.isEmpty()) "" else "&action=$action"}$params"
    private fun connect(url: String): HttpURLConnection {
        val connection=(URI(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout=15_000; readTimeout=60_000; instanceFollowRedirects=false
            setRequestProperty("User-Agent","IPTVFlow/1.0 Android")
            setRequestProperty("Accept","application/json")
        }
        try {
            val code=connection.responseCode
            if(code !in 200..299) throw ProviderException(when(code) { 401,403 -> "Accès refusé par le fournisseur. Vérifiez les identifiants et l’abonnement."; in 300..399 -> "Le serveur redirige la connexion. Utilisez son adresse finale dans l’abonnement."; else -> "Le serveur IPTV est indisponible (HTTP $code)." })
            return connection
        } catch(e:Exception) { connection.disconnect(); throw e }
    }
    private suspend fun json(url: String): JSONObject = withContext(Dispatchers.IO) {
        val connection=connect(url)
        try { val text=connection.inputStream.bufferedReader().use { it.readText() }; JSONObject(text) }
        catch(e:org.json.JSONException) { throw ProviderException("La réponse du fournisseur n’est pas une API Xtream valide.") }
        finally { connection.disconnect() }
    }
    suspend fun authenticate(a: Account,c: Credentials) {
        val info=json(url(a,c)).optJSONObject("user_info") ?: throw ProviderException("Le serveur n’a pas renvoyé d’abonnement Xtream.")
        if(info.optString("auth") != "1" || !info.optString("status","Active").equals("Active",true)) throw ProviderException("Identifiants incorrects ou abonnement expiré.")
    }
    private suspend fun <T> array(url: String,convert: (JSONObject)->T): List<T> = withContext(Dispatchers.IO) {
        val connection=connect(url)
        try {
            val result=ArrayList<T>()
            JsonReader(InputStreamReader(connection.inputStream,Charsets.UTF_8)).use { reader ->
                if(reader.peek() != android.util.JsonToken.BEGIN_ARRAY) throw ProviderException("Le catalogue renvoyé par le fournisseur est invalide.")
                reader.beginArray()
                while(reader.hasNext()) result.add(convert(readObject(reader)))
                reader.endArray()
            }
            result
        } finally { connection.disconnect() }
    }
    private fun readObject(reader: JsonReader): JSONObject {
        fun read(r: JsonReader): Any? = when(r.peek()) {
            android.util.JsonToken.BEGIN_OBJECT -> readObject(r)
            android.util.JsonToken.BEGIN_ARRAY -> JSONArray().also { a -> r.beginArray(); while(r.hasNext()) a.put(read(r)); r.endArray() }
            android.util.JsonToken.NULL -> { r.nextNull(); JSONObject.NULL }
            android.util.JsonToken.BOOLEAN -> r.nextBoolean()
            else -> r.nextString()
        }
        val o=JSONObject(); reader.beginObject(); while(reader.hasNext()) { val name=reader.nextName(); o.put(name,read(reader)) }; reader.endObject(); return o
    }
    suspend fun groups(a: Account,c: Credentials,k: Kind): List<Group> {
        val action=when(k) { Kind.TV->"get_live_categories"; Kind.FILM->"get_vod_categories"; Kind.SERIES->"get_series_categories" }
        return array(url(a,c,action)) { Group(a.id,k.name,it.optString("category_id"),it.optString("category_name","Sans groupe")) }.distinctBy { it.id }
    }
    suspend fun catalog(a: Account,c: Credentials,k: Kind): List<Content> {
        val action=when(k) { Kind.TV->"get_live_streams"; Kind.FILM->"get_vod_streams"; Kind.SERIES->"get_series" }
        return array(url(a,c,action)) { o -> Content(a.id,k.name,o.optString(if(k==Kind.SERIES) "series_id" else "stream_id"),o.optString("category_id","0"),o.optString("name","Sans titre"),safeImage(o.optString(if(k==Kind.SERIES) "cover" else "stream_icon")),o.optString("container_extension",if(k==Kind.TV) "ts" else "mp4"),o.optLong("added",o.optLong("last_modified")),o.optString("year").toIntOrNull() ?: Regex("(?:19|20)\\d{2}").find(o.optString("releaseDate"))?.value?.toIntOrNull() ?: 0,o.optDouble("rating",0.0).takeIf { it.isFinite() } ?: 0.0,if(o.optInt("tv_archive")==1) o.optInt("tv_archive_duration",1) else 0) }.distinctBy { it.id }
    }
    suspend fun detail(a: Account,c: Credentials,item: Content): Detail {
        val series=item.kind==Kind.SERIES.name
        val root=json(url(a,c,if(series) "get_series_info" else "get_vod_info",if(series) "&series_id=${enc(item.id)}" else "&vod_id=${enc(item.id)}"))
        val info=root.optJSONObject("info") ?: JSONObject()
        val episodes=mutableListOf<Episode>()
        root.optJSONObject("episodes")?.let { seasons -> seasons.keys().forEach { season ->
            val list=seasons.optJSONArray(season) ?: JSONArray()
            for(i in 0 until list.length()) { val e=list.optJSONObject(i) ?: continue; val ei=e.optJSONObject("info") ?: JSONObject(); episodes+=Episode(e.optString("id"),e.optString("title","Épisode ${i+1}"),e.optInt("season",season.toIntOrNull() ?: 1),e.optInt("episode_num",i+1),e.optString("container_extension","mp4"),ei.optString("duration"),ei.optString("plot"),safeImage(ei.optString("movie_image"))) }
        } }
        return Detail(info.optString("plot",info.optString("description")),info.optString("genre"),info.optString("releasedate",info.optString("releaseDate",item.year.takeIf { it>0 }?.toString() ?: "")),info.optString("duration"),info.optString("rating"),safeImage(info.optJSONArray("backdrop_path")?.optString(0).orEmpty()),info.optString("youtube_trailer"),episodes.sortedWith(compareBy({it.season},{it.number})))
    }
    suspend fun epg(a: Account,c: Credentials,id: String,full: Boolean=false): List<Programme> {
        val root=json(url(a,c,if(full) "get_simple_data_table" else "get_short_epg","&stream_id=${enc(id)}${if(full) "" else "&limit=4"}"))
        val list=root.optJSONArray("epg_listings") ?: return emptyList()
        fun decode(s: String): String = try { String(Base64.decode(s,Base64.DEFAULT),Charsets.UTF_8).takeUnless { '\uFFFD' in it } ?: s } catch(_:Exception) { s }
        fun timestamp(o: JSONObject,key: String,plain: String): Long {
            val value=o.optLong(key); if(value>0) return if(value>10_000_000_000) value else value*1000
            return try { SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).parse(o.optString(plain))?.time ?: 0 } catch(_:Exception) { 0 }
        }
        return (0 until list.length()).mapNotNull { i -> list.optJSONObject(i)?.let { Programme(decode(it.optString("title")),decode(it.optString("description")),timestamp(it,"start_timestamp","start"),timestamp(it,"stop_timestamp","end"),it.optInt("has_archive")==1) } }.sortedBy { it.start }
    }
    fun stream(a: Account,c: Credentials,request: PlayRequest): String {
        val item=request.content
        request.catchup?.let { p -> val date=SimpleDateFormat("yyyy-MM-dd:HH-mm",Locale.ROOT).format(java.util.Date(p.start)); return "${a.server}/timeshift/${enc(c.user)}/${enc(c.password)}/${((p.end-p.start)/60000).coerceAtLeast(1)}/$date/${enc(item.id)}.ts" }
        val path=when(item.kind) { "TV"->"live"; "FILM"->"movie"; else->"series" }
        val extension=(request.episode?.extension ?: item.extension).takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) } ?: "mp4"
        return "${a.server}/$path/${enc(c.user)}/${enc(c.password)}/${enc(request.episode?.id ?: item.id)}.$extension"
    }
}
