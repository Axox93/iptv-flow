package com.iptvflow.app

import org.junit.Assert.*
import org.junit.Test

class DownloadSpeedTest {
    @Test fun rollingRateDecaysToZeroWhenTransferStalls() {
        val t=DownloadSpeedTracker()
        assertNull(t.sample("film",0,0,true))
        assertEquals(1024.0,t.sample("film",1024,1000,true)!!,0.01)
        for(i in 2..6) t.sample("film",1024,i*1000L,true)
        assertEquals(0.0,t.sample("film",1024,7000,true)!!,0.01)
    }
    @Test fun pauseResumeResetAndParallelTransfersDoNotShareHistory() {
        val t=DownloadSpeedTracker()
        t.sample("film",0,0,true); t.sample("episode",0,0,true)
        assertEquals(2000.0,t.sample("film",2000,1000,true)!!,0.01)
        assertEquals(500.0,t.sample("episode",500,1000,true)!!,0.01)
        assertNull(t.sample("film",2000,1500,false))
        assertNull(t.sample("film",2000,2000,true))
        assertEquals(1000.0,t.sample("film",3000,3000,true)!!,0.01)
        assertNull(t.sample("film",100,4000,true))
        assertNull(t.sample("episode",1000,10000,true))
        t.retain(emptySet())
        assertNull(t.sample("film",100,5000,true))
    }
    @Test fun rateUsesElapsedTimeAndIgnoresRapidDuplicateReads() {
        val t=DownloadSpeedTracker()
        t.sample("a",0,0,true)
        assertEquals(4000.0,t.sample("a",8000,2000,true)!!,0.01)
        assertEquals(4000.0,t.sample("a",8000,2010,true)!!,0.01)
        assertNull(t.sample("a",8000,1000,true))
    }
    @Test fun formatsRateAndEtaWithUnknownAndStoppedCases() {
        assertEquals("1,5 Mo/s",downloadSpeed(1.5*1024*1024))
        assertEquals("256 Ko/s",downloadSpeed(256.0*1024))
        assertEquals("0 o/s",downloadSpeed(0.0))
        assertEquals("Calcul du débit…",downloadSpeed(null))
        assertEquals("Temps restant : ≈ 1 min 30 s",remainingTime(1000,91000,1000.0))
        assertTrue(remainingTime(0,0,1000.0).contains("indisponible"))
        assertTrue(remainingTime(1000,9000,0.0).contains("indisponible"))
        assertTrue(remainingTime(0,9000,null).contains("indisponible"))
    }
}
