package com.iptvflow.app

import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** Test-only HTTP provider. No fixture is packaged in the application APK. */
class ProviderFixture: AutoCloseable {
    private val server=ServerSocket(0)
    val url="http://127.0.0.1:${server.localPort}"
    @Volatile var newGroups=false
    @Volatile var failCatalog=false
    @Volatile var requests=0
    @Volatile var longSynopsis=false
    val actions=java.util.concurrent.ConcurrentLinkedQueue<String>()
    @Volatile var vodOverride: String?=null
    @Volatile var blockSeries=false
    val seriesStarted=java.util.concurrent.CountDownLatch(1)
    val seriesRelease=java.util.concurrent.CountDownLatch(1)
    private val worker=thread(isDaemon=true) { while(!server.isClosed) try { val socket=server.accept(); thread(isDaemon=true) { serve(socket) } } catch(_:Exception) {} }
    private fun serve(socket: Socket) { socket.use { s ->
        val input=s.getInputStream().bufferedReader(); val line=input.readLine().orEmpty(); while(!input.readLine().isNullOrEmpty()) {}
        requests++
        val action=Regex("action=([^& ]+)").find(line)?.groupValues?.get(1).orEmpty()
        actions.add(action)
        if(action=="get_series" && blockSeries) { seriesStarted.countDown(); seriesRelease.await(20,java.util.concurrent.TimeUnit.SECONDS) }
        val (status,body)=when {
            action.isEmpty() -> "200 OK" to """{"user_info":{"auth":1,"status":"Active"}}"""
            failCatalog && action=="get_vod_streams" -> "503 Unavailable" to "{}"
            action.endsWith("categories") -> "200 OK" to ("""[{"category_id":"1","category_name":"FR | Action"},{"category_id":"2","category_name":"EN | Movies"},{"category_id":"3","category_name":"FR | XXX"}"""+(if(newGroups) """,{"category_id":"4","category_name":"FR | Nouveautés"},{"category_id":"5","category_name":"AR | Cinema"}""" else "")+"]")
            action=="get_live_streams" -> "200 OK" to """[{"stream_id":1,"category_id":"1","name":"Chaîne française","tv_archive":1,"tv_archive_duration":7},{"stream_id":2,"category_id":"2","name":"English channel"},{"stream_id":3,"category_id":"1","name":"Deuxième chaîne française"}]"""
            action=="get_vod_streams" -> "200 OK" to (vodOverride ?: """[{"stream_id":10,"category_id":"1","name":"Film français","container_extension":"mp4","added":100,"rating":"8.2"},{"stream_id":20,"category_id":"2","name":"English movie"}]""")
            action=="get_series" -> "200 OK" to """[{"series_id":100,"category_id":"1","name":"Série française"}]"""
            action=="get_series_info" -> "200 OK" to """{"info":{"plot":"Synopsis de test","genre":"Drame"},"episodes":{"1":[{"id":"101","season":1,"episode_num":1,"title":"Épisode un","container_extension":"mp4","info":{"duration":"00:01:00","plot":"Description"}},{"id":"102","season":1,"episode_num":2,"title":"Épisode deux","container_extension":"mp4","info":{}}]}}"""
            action=="get_vod_info" -> "200 OK" to """{"info":{"plot":"Synopsis de test","duration":"00:02:00","rating":"8.2"}}"""
            action.contains("epg") || action=="get_simple_data_table" -> "200 OK" to """{"epg_listings":[{"title":"Sm91cm5hbA==","description":"RGVzY3JpcHRpb24=","start_timestamp":"1700000000","stop_timestamp":"1700003600","has_archive":1}]}"""
            else -> "404 Not Found" to "{}"
        }
        val bytes=(if(longSynopsis) body.replace("Synopsis de test","Description détaillée du fournisseur. ".repeat(200)) else body).toByteArray(Charsets.UTF_8); s.getOutputStream().apply { write("HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray()); write(bytes); flush() }
    } }
    override fun close() { seriesRelease.countDown(); server.close(); worker.interrupt() }
}
