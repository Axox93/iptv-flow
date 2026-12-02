package com.iptvflow.app

import java.util.Locale

/** Short rolling average, independent for each transfer; time must be monotonic. */
class DownloadSpeedTracker(private val windowMs: Long=5000) {
    private data class Sample(val time: Long,val bytes: Long)
    private data class Track(val samples: ArrayDeque<Sample> = ArrayDeque(),var rate: Double?=null)
    private val tracks=mutableMapOf<String,Track>()
    @Synchronized fun sample(id: String,bytes: Long,now: Long,active: Boolean): Double? {
        if(!active) { tracks.remove(id); return null }
        var track=tracks.getOrPut(id) { Track() }
        val last=track.samples.lastOrNull()
        if(last!=null && (bytes<last.bytes || now<last.time || now-last.time>windowMs)) {
            track=Track(); tracks[id]=track
        } else if(last!=null && now-last.time<250) return track.rate
        track.samples.addLast(Sample(now,bytes))
        while(track.samples.size>2 && track.samples[1].time<=now-windowMs) track.samples.removeFirst()
        val first=track.samples.first()
        track.rate=if(now-first.time>=500) (bytes-first.bytes).toDouble()*1000/(now-first.time) else null
        return track.rate
    }
    @Synchronized fun retain(ids: Set<String>) { tracks.keys.retainAll(ids) }
}

fun downloadSpeed(bytesPerSecond: Double?): String = when {
    bytesPerSecond==null -> "Calcul du débit…"
    bytesPerSecond>=1024*1024 -> String.format(Locale.FRANCE,"%.1f Mo/s",bytesPerSecond/(1024*1024))
    bytesPerSecond>=1024 -> String.format(Locale.FRANCE,"%.0f Ko/s",bytesPerSecond/1024)
    else -> String.format(Locale.FRANCE,"%.0f o/s",bytesPerSecond.coerceAtLeast(0.0))
}

fun remainingTime(bytes: Long,total: Long,speed: Double?): String {
    if(total<=0 || bytes>=total || speed==null || speed<=0 || !speed.isFinite()) return "Temps restant : estimation indisponible"
    val seconds=kotlin.math.ceil((total-bytes).toDouble()/speed).coerceAtMost(Long.MAX_VALUE.toDouble()).toLong()
    val duration=when {
        seconds<60 -> "$seconds s"
        seconds<3600 -> "${seconds/60} min ${seconds%60} s"
        else -> "${seconds/3600} h ${(seconds%3600)/60} min"
    }
    return "Temps restant : ≈ $duration"
}
