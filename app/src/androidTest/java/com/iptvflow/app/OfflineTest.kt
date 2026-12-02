@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package com.iptvflow.app

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.offline.*
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.ui.PlayerView
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class OfflineTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val store get()=(instrumentation.targetContext.applicationContext as FlowApp).offline
    private fun shell(command: String) { instrumentation.uiAutomation.executeShellCommand(command).use { p -> java.io.FileInputStream(p.fileDescriptor).readBytes() } }
    private fun network() {
        shell("cmd connectivity airplane-mode disable"); shell("settings put global captive_portal_mode 0"); shell("svc wifi enable")
        rule.waitUntil(30000) { Requirements(Requirements.NETWORK).checkRequirements(rule.activity) }
        shell("pm grant com.iptvflow.app android.permission.POST_NOTIFICATIONS")
        runBlocking {
            rule.activity.vm.prefs.bool("dl_wifi",false); rule.activity.vm.prefs.bool("dl_delete",false); rule.activity.vm.prefs.bool("dl_next",false)
            rule.activity.vm.repo.dao.clearHistory("offline-fixture")
            rule.activity.vm.repo.dao.clearEpisodes("offline-fixture")
        }
        rule.waitUntil(10000) { !store.options.value.wifi }
    }
    private fun row(id: String)=runBlocking { store.snapshot().find { it.meta.id==id } }
    private fun waitComplete(id: String) { rule.waitUntil(60000) { row(id)?.complete==true } }
    private fun find(view: View): PlayerView? { if(view is PlayerView) return view; if(view is ViewGroup) for(i in 0 until view.childCount) find(view.getChildAt(i))?.let { return it }; return null }
    private fun assertOfflinePlayback(id: String) {
        val vm=rule.activity.vm
        rule.runOnUiThread { vm.navigate("downloads"); rule.activity.setContent { FlowRoot(vm,false,false) } }
        rule.waitUntil(10000) { rule.onAllNodesWithText("Regarder hors connexion").fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Regarder hors connexion").onFirst().performScrollTo().performClick()
        var decoded=false
        try {
            rule.waitUntil(30000) { rule.runOnUiThread { val p=find(rule.activity.window.decorView)?.player; decoded=p!=null && p.videoSize.width>0 && p.currentPosition>0 }; decoded }
        } catch(e: Throwable) {
            var state=""
            rule.runOnUiThread { val p=find(rule.activity.window.decorView)?.player; state="request=${vm.playback.value?.offlineId}, state=${p?.playbackState}, ready=${p?.playWhenReady}, position=${p?.currentPosition}, duration=${p?.duration}, video=${p?.videoSize}, error=${p?.playerError?.errorCodeName}, vmError=${vm.error.value}" }
            throw AssertionError("Offline playback failed: $state",e)
        }
        assertEquals(id,vm.playback.value?.offlineId)
        rule.runOnUiThread { vm.closePlayer() }
        rule.waitForIdle()
    }
    private fun remove(id: String) {
        rule.runOnUiThread { rule.activity.vm.task { store.remove(id) } }
        rule.waitUntil(30000) { runBlocking { store.dao.get(id)==null && store.index.getDownload(id)==null } }
    }
    @Test fun liveDownloadCountersSpeedPercentageAndEtaRefreshWithoutManualPolling() {
        network()
        val server=OfflineFixture(instrumentation.context).also { it.largeChunkDelayMs=20 }
        val c=Content("offline-fixture","FILM","progress","fixture","Progression réelle")
        var id=""
        try {
            val plan=runBlocking { store.prepare(c,null,Detail(),server.url+"/large.mp4") }
            try { id=runBlocking { store.enqueue(plan,0,false) } } finally { rule.runOnUiThread { plan.helper.release() } }
            rule.runOnUiThread { rule.activity.vm.navigate("downloads"); rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
            rule.waitUntil(15000) { store.rows.value.any { it.meta.id==id && (it.speed ?: 0.0)>0 && it.bytes>0 } }
            val before=store.rows.value.first { it.meta.id==id }
            val bytes=before.bytes
            rule.onNodeWithText("Ko/s",substring=true).assertIsDisplayed()
            rule.onNodeWithText("Temps restant : ≈",substring=true).assertIsDisplayed()
            fun percent()=rule.onNode(hasText(" %",substring=true)).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            val firstPercent=percent()
            rule.waitUntil(10000) { store.rows.value.any { it.meta.id==id && it.bytes>bytes+32768 } && percent()!=firstPercent }
            assertEquals("Previously emitted rows must not mutate behind StateFlow",bytes,before.bytes)
            assertNotEquals(before,store.rows.value.first { it.meta.id==id })
            rule.runOnUiThread { store.pause(id) }
            rule.waitUntil(10000) { store.rows.value.any { it.meta.id==id && it.download?.state==Download.STATE_STOPPED && it.speed==null } }
            rule.onNodeWithText("En pause").assertIsDisplayed()
            rule.onAllNodesWithText("Ko/s",substring=true).assertCountEquals(0)
            rule.onAllNodesWithText("Temps restant : ≈",substring=true).assertCountEquals(0)
        } finally { server.close(); if(id.isNotBlank() && row(id)!=null) remove(id) }
    }

    @Test fun directDownloadResumesAfterInterruptionPlaysInAirplaneAndDeletesFiles() {
        network()
        val server=OfflineFixture(instrumentation.context)
        val c=Content("offline-fixture","FILM","direct","fixture","Film hors ligne",server.url+"/poster.png")
        var id=""
        try {
            val plan=runBlocking { store.prepare(c,null,Detail(plot="Synopsis conservé"),server.url+"/large.mp4") }
            try { id=runBlocking { store.enqueue(plan,0,false) } } finally { rule.runOnUiThread { plan.helper.release() } }
            server.interruptOnce=true
            rule.waitUntil(30000) { server.dropped && (row(id)?.bytes ?: 0)>0 }
            rule.runOnUiThread { store.pause(id) }
            rule.waitUntil(10000) { row(id)?.download?.state==Download.STATE_STOPPED }
            val bytes=row(id)!!.bytes
            assertTrue(bytes>0)
            // Read a new index instance: paused state and stop reason are persisted on disk.
            val persisted=runBlocking(Dispatchers.IO) { DefaultDownloadIndex(StandaloneDatabaseProvider(rule.activity)).getDownload(id)!! }
            assertEquals(1,persisted.stopReason)
            assertTrue(persisted.bytesDownloaded>0)
            rule.runOnUiThread { rule.activity.vm.task { store.resume(id) } }
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            waitComplete(id)
            rule.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            assertTrue(server.ranges.any { it>0 })
            val meta=row(id)!!.meta
            assertEquals(server.large.size.toLong(),row(id)!!.bytes)
            assertTrue(File(meta.image).exists())
            server.close()
            shell("cmd connectivity airplane-mode enable"); shell("svc wifi disable"); shell("svc data disable")
            rule.waitUntil(10000) { !Requirements(Requirements.NETWORK).checkRequirements(rule.activity) }
            assertOfflinePlayback(id)
            remove(id)
            assertFalse(File(meta.image).exists())
            val root=store.locations().first().second
            assertEquals(0,root.walkTopDown().count { it.isFile && it.name.endsWith(".exo") })
        } finally { server.close(); if(id.isNotBlank() && row(id)!=null) remove(id); shell("cmd connectivity airplane-mode disable"); shell("svc wifi enable") }
    }
    @Test fun hlsDownloadsSelectedQualityAndPlaysWithoutServer() {
        network()
        val server=OfflineFixture(instrumentation.context)
        val e=Episode("episode-1","Épisode hors ligne",1,1,"m3u8","","Description conservée","")
        val c=Content("offline-fixture","SERIES","hls","fixture","Série hors ligne",server.url+"/poster.png",extension="m3u8")
        var id=""
        try {
            val plan=runBlocking { store.prepare(c,e,Detail(episodes=listOf(e)),server.url+"/master.m3u8") }
            assertTrue(plan.heights.size>=2)
            try { id=runBlocking { store.enqueue(plan,plan.heights.min(),false) } } finally { rule.runOnUiThread { plan.helper.release() } }
            waitComplete(id)
            assertTrue(row(id)!!.download!!.request.streamKeys.isNotEmpty())
            assertEquals(e.id,OfflineJson.episode(row(id)!!.meta.episodeJson)!!.id)
            server.close()
            shell("cmd connectivity airplane-mode enable"); shell("svc wifi disable")
            assertOfflinePlayback(id)
            // TV screen can also enter offline playback through D-pad without a server account.
            rule.runOnUiThread { rule.activity.setContent { FlowRoot(rule.activity.vm,true,false) } }
            rule.waitUntil(10000) { rule.onAllNodesWithText("Regarder hors connexion").fetchSemanticsNodes().isNotEmpty() }
            rule.onAllNodesWithText("Regarder hors connexion").onFirst().performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.RequestFocus)
            rule.onAllNodesWithText("Regarder hors connexion").onFirst().performKeyInput { keyDown(androidx.compose.ui.input.key.Key.DirectionCenter); keyUp(androidx.compose.ui.input.key.Key.DirectionCenter) }
            rule.waitUntil(10000) { rule.activity.vm.playback.value?.offlineId==id }
            rule.runOnUiThread { rule.activity.vm.closePlayer() }
            rule.waitForIdle()
            remove(id)
        } finally { server.close(); if(id.isNotBlank() && row(id)!=null) remove(id); shell("cmd connectivity airplane-mode disable"); shell("svc wifi enable") }
    }
    @Test fun insufficientSpaceIsRejectedAndWatchedDownloadIsAutomaticallyDeleted() {
        network()
        val server=OfflineFixture(instrumentation.context)
        val c=Content("offline-fixture","FILM","space","fixture","Vérification du stockage")
        var id=""
        try {
            val plan=runBlocking { store.prepare(c,null,Detail(),server.url+"/sample.mp4") }
            try {
                assertThrows(ProviderException::class.java) { runBlocking { store.enqueue(plan.copy(directSize=Long.MAX_VALUE),0,false) } }
                assertNull(runBlocking { store.dao.get(OfflineJson.id(c,null)) })
                id=runBlocking { store.enqueue(plan,0,false) }
            } finally { rule.runOnUiThread { plan.helper.release() } }
            waitComplete(id)
            runBlocking { rule.activity.vm.prefs.bool("dl_delete",true) }
            rule.waitUntil(5000) { store.options.value.autoDelete }
            rule.runOnUiThread { rule.activity.vm.playOffline(row(id)!!) }
            var ended=false
            rule.waitUntil(30000) { rule.runOnUiThread { ended=find(rule.activity.window.decorView)?.player?.playbackState==androidx.media3.common.Player.STATE_ENDED }; ended }
            rule.runOnUiThread { rule.activity.vm.closePlayer() }
            rule.waitUntil(30000) { runBlocking { store.dao.get(id)==null && store.index.getDownload(id)==null } }
        } finally { server.close(); runBlocking { rule.activity.vm.prefs.bool("dl_delete",false) }; if(id.isNotBlank() && row(id)!=null) remove(id) }
    }
    @Test fun startingAuthorisedOfflineEpisodeDownloadsTheNextEpisode() {
        network()
        val server=OfflineFixture(instrumentation.context)
        val account=Account("offline-auto-next","Test suivant",server.url)
        val c=Content(account.id,"SERIES","auto","fixture","Série autorisée")
        val episodes=listOf(Episode("1","Premier",1,1,"mp4","","",""),Episode("2","Suivant",1,2,"mp4","","",""))
        val ids=episodes.map { OfflineJson.id(c,it) }
        try {
            runBlocking { rule.activity.vm.repo.dao.putAccount(account); rule.activity.vm.prefs.saveCredentials(account.id,Credentials("fixture_user","fixture_password")) }
            val plan=runBlocking { store.prepare(c,episodes.first(),Detail(episodes=episodes),server.url+"/sample.mp4") }
            try { runBlocking { store.enqueue(plan,0,false) } } finally { rule.runOnUiThread { plan.helper.release() } }
            waitComplete(ids.first())
            runBlocking { rule.activity.vm.prefs.bool("dl_next",true) }
            rule.waitUntil(5000) { store.options.value.autoNext }
            val first=row(ids.first())!!
            rule.runOnUiThread { rule.activity.vm.playOffline(first,false) }
            waitComplete(ids.last())
            assertEquals("2",OfflineJson.episode(row(ids.last())!!.meta.episodeJson)!!.id)
            rule.runOnUiThread { rule.activity.vm.closePlayer() }; rule.waitForIdle()
        } finally {
            runBlocking { rule.activity.vm.prefs.bool("dl_next",false) }
            rule.runOnUiThread { rule.activity.vm.closePlayer() }; rule.waitForIdle()
            ids.forEach { if(row(it)!=null) remove(it) }
            runBlocking { rule.activity.vm.repo.removeAccount(account.id) }
            server.close()
        }
    }
    @Test fun failedDownloadCanBeRetriedWithoutRecreatingMetadata() {
        network()
        val server=OfflineFixture(instrumentation.context)
        val c=Content("offline-fixture","FILM","retry","fixture","Reprise après erreur")
        var id=""
        try {
            val plan=runBlocking { store.prepare(c,null,Detail(),server.url+"/large.mp4") }
            server.failLarge=true
            rule.runOnUiThread { store.manager().minRetryCount=0 }
            try { id=runBlocking { store.enqueue(plan,0,false) } } finally { rule.runOnUiThread { plan.helper.release() } }
            rule.waitUntil(30000) { row(id)?.download?.state==Download.STATE_FAILED }
            val created=row(id)!!.meta.created
            server.failLarge=false
            rule.runOnUiThread { rule.activity.vm.task { store.resume(id) } }
            waitComplete(id)
            assertEquals(created,row(id)!!.meta.created)
        } finally {
            rule.runOnUiThread { store.manager().minRetryCount=3 }
            if(id.isNotBlank() && row(id)!=null) remove(id)
            server.close()
        }
    }
}
