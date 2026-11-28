@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.ui.PlayerView
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

/** Run separately with offlinePhase=queue/resume/offline, force-stopping between each phase. */
class OfflineRestartTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun processRestartProbe() {
        val args=InstrumentationRegistry.getArguments()
        val phase=args.getString("offlinePhase").orEmpty()
        Assume.assumeTrue("External fixture and three process phases are required",phase in listOf("queue","resume","offline"))
        val vm=rule.activity.vm
        val store=vm.offline
        val state=rule.activity.getSharedPreferences("offline_restart_probe",0)
        fun snapshot(id: String)=runBlocking { store.snapshot().firstOrNull { it.meta.id==id } }
        fun player(view: View): PlayerView? { if(view is PlayerView) return view; if(view is ViewGroup) for(i in 0 until view.childCount) player(view.getChildAt(i))?.let { return it }; return null }
        when(phase) {
            "queue" -> {
                runBlocking { vm.prefs.bool("dl_wifi",false); vm.prefs.bool("dl_delete",false) }
                rule.waitUntil(10000) { !store.options.value.wifi }
                rule.waitUntil(30000) { Requirements(Requirements.NETWORK).checkRequirements(rule.activity) }
                val c=Content("offline-restart","FILM","persist","fixture","Téléchargement persistant")
                val url=args.getString("fixtureUrl")!!+"/large.mp4"
                val plan=runBlocking { store.prepare(c,null,Detail(),url) }
                val id=try { runBlocking { store.enqueue(plan,0,false) } } finally { rule.runOnUiThread { plan.helper.release() } }
                state.edit().putString("id",id).commit()
                rule.waitUntil(30000) { (snapshot(id)?.bytes ?: 0)>128*1024 }
                rule.runOnUiThread { store.pause(id) }
                rule.waitUntil(10000) { snapshot(id)?.download?.state==Download.STATE_STOPPED }
                assertTrue(snapshot(id)!!.bytes>0)
                state.edit().putLong("bytes",snapshot(id)!!.bytes).commit()
            }
            "resume" -> {
                val id=state.getString("id",null)!!
                val persisted=runBlocking { store.index.getDownload(id)!! }
                assertEquals(1,persisted.stopReason)
                assertTrue(persisted.bytesDownloaded>0)
                assertNotNull(runBlocking { store.dao.get(id) })
                rule.runOnUiThread { vm.task { store.resume(id) } }
                rule.waitUntil(60000) { snapshot(id)?.complete==true }
                assertTrue(snapshot(id)!!.bytes>state.getLong("bytes",0))
            }
            "offline" -> {
                val id=state.getString("id",null)!!
                assertFalse(Requirements(Requirements.NETWORK).checkRequirements(rule.activity))
                assertTrue(snapshot(id)!!.complete)
                rule.runOnUiThread { vm.navigate("downloads"); rule.activity.setContent { FlowRoot(vm,false,false) } }
                rule.waitUntil(10000) { rule.onAllNodesWithText("Regarder hors connexion").fetchSemanticsNodes().isNotEmpty() }
                rule.onNodeWithText("Regarder hors connexion").performScrollTo().performClick()
                var decoded=false
                rule.waitUntil(30000) { rule.runOnUiThread { val p=player(rule.activity.window.decorView)?.player; decoded=p!=null && p.videoSize.width>0 && p.currentPosition>0 }; decoded }
                assertEquals(id,vm.playback.value?.offlineId)
                rule.runOnUiThread { vm.closePlayer() }; rule.waitForIdle()
                rule.runOnUiThread { vm.task { store.remove(id) } }
                rule.waitUntil(30000) { runBlocking { store.index.getDownload(id)==null && store.dao.get(id)==null } }
                state.edit().clear().commit()
            }
        }
    }
}
