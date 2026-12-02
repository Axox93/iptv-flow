package com.iptvflow.app

import android.content.Context
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Test fixtures only: finite MP4 and HLS, range requests and one interrupted transfer. */
class OfflineFixture(context: Context): AutoCloseable {
    private val server=ServerSocket(0)
    val url="http://127.0.0.1:${server.localPort}"
    val requests=AtomicInteger()
    val ranges=CopyOnWriteArrayList<Long>()
    @Volatile var dropped=false
    @Volatile var interruptOnce=false
    @Volatile var failLarge=false
    @Volatile var largeChunkDelayMs=5L
    val mp4=context.assets.open("sample.mp4").use { it.readBytes() }
    val segment=context.assets.open("sample.ts").use { it.readBytes() }
    val large=mp4+ByteBuffer.allocate(8).putInt(8*1024*1024).put("free".toByteArray()).array()+ByteArray(8*1024*1024-8)
    val paths=CopyOnWriteArrayList<String>()
    private val worker=thread(isDaemon=true) { while(!server.isClosed) try { val socket=server.accept(); thread(isDaemon=true) { runCatching { serve(socket) } } } catch(_:Exception) {} }
    private fun serve(socket: Socket) { socket.use { s ->
        val input=s.getInputStream().bufferedReader()
        val line=input.readLine().orEmpty(); val parts=line.split(' '); val path=parts.getOrElse(1){"/"}; val headers=mutableMapOf<String,String>()
        while(true) { val h=input.readLine(); if(h.isNullOrEmpty()) break; val index=h.indexOf(':'); if(index>0) headers[h.substring(0,index).lowercase()]=h.substring(index+1).trim() }
        requests.incrementAndGet(); paths.add(path)
        val head=parts.firstOrNull()=="HEAD"
        if(path=="/large.mp4" && failLarge && !head) { s.getOutputStream().apply { write("HTTP/1.1 503 Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray()); flush() }; return }
        val payload=when {
            path=="/large.mp4" -> large
            path=="/sample.mp4" -> mp4
            path.endsWith(".mp4") -> mp4
            path=="/poster.png" -> android.util.Base64.decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6FNEAAAAASUVORK5CYII=",0)
            path=="/master.m3u8" -> "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=320x180,CODECS=\"avc1.42c01e,mp4a.40.2\"\nlow/index.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1280x720,CODECS=\"avc1.42c01e,mp4a.40.2\"\nhigh/index.m3u8\n".toByteArray()
            path.endsWith("index.m3u8") -> "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-TARGETDURATION:3\n#EXTINF:2.458,\nsegment.ts\n#EXT-X-ENDLIST\n".toByteArray()
            path.endsWith("segment.ts") -> segment
            else -> ByteArray(0)
        }
        val type=when { path.endsWith("m3u8") -> "application/vnd.apple.mpegurl"; path.endsWith("ts") -> "video/mp2t"; path.endsWith("png") -> "image/png"; else -> "video/mp4" }
        val range=headers["range"]?.let { Regex("bytes=(\\d+)-(\\d*)").find(it) }
        val start=range?.groupValues?.get(1)?.toLong() ?: 0L
        val end=range?.groupValues?.get(2)?.toLongOrNull()?.coerceAtMost(payload.size-1L) ?: (payload.size-1L)
        if(path=="/large.mp4" && !head) ranges.add(start)
        val out=s.getOutputStream()
        val status=if(range!=null) "206 Partial Content" else "200 OK"
        out.write(("HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${end-start+1}\r\nAccept-Ranges: bytes\r\n"+(if(range!=null) "Content-Range: bytes $start-$end/${payload.size}\r\n" else "")+"Connection: close\r\n\r\n").toByteArray())
        if(!head) {
            var at=start.toInt()
            while(at<=end) {
                val n=minOf(8192,(end-at+1).toInt()); out.write(payload,at,n); out.flush(); at+=n
                if(path=="/large.mp4") {
                    if(interruptOnce && !dropped && at-start>256*1024) { dropped=true; return }
                    Thread.sleep(largeChunkDelayMs)
                }
            }
        }
    } }
    override fun close() { server.close(); worker.interrupt() }
}
