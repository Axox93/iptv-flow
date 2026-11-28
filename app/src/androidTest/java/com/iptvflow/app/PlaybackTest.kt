@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.runBlocking

class PlaybackTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private fun find(view: View): PlayerView? {
        if(view is PlayerView) return view
        if(view is ViewGroup) for(i in 0 until view.childCount) find(view.getChildAt(i))?.let { return it }
        return null
    }
    @Test fun nativePlayerDecodesMp4SeeksAndReachesEnd() {
        val file=java.io.File(rule.activity.cacheDir,"test-only-sample.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("sample.mp4").use { source -> file.outputStream().use { source.copyTo(it) } }
        val item=Content("playback-test","FILM","fixture","fixture","Test de lecture")
        val source=mutableStateOf(file.toURI().toString())
        // Preview avoids persisting a fictional test item in the app database.
        rule.runOnUiThread { rule.activity.setContent { FlowPlayer(rule.activity.vm,PlayRequest(item,preview=true),source.value,Modifier.fillMaxSize()) } }
        var player: Player?=null
        var decoded=false
        rule.waitUntil(30000) {
            rule.runOnUiThread { player=find(rule.activity.window.decorView)?.player; player?.let { decoded=it.videoSize.width>0 && it.currentPosition>0 } }
            decoded
        }
        var duration=0L
        rule.runOnUiThread { duration=player!!.duration; assertTrue(duration>0); player!!.pause(); player!!.seekTo(duration/2); player!!.play() }
        var ended=false
        rule.waitUntil(30000) { rule.runOnUiThread { ended=player!!.playbackState==Player.STATE_ENDED }; ended }
        assertTrue(decoded); assertTrue(ended)
        val previous=player
        val nextFile=java.io.File(rule.activity.cacheDir,"test-only-next.mp4")
        file.copyTo(nextFile,overwrite=true)
        rule.runOnUiThread { source.value=nextFile.toURI().toString() }
        var switched=false
        rule.waitUntil(30000) { rule.runOnUiThread { val next=find(rule.activity.window.decorView)?.player; switched=next!=null && next!==previous && next.videoSize.width>0 && next.currentPosition>0 }; switched }
        assertTrue(switched)
        rule.runOnUiThread { rule.activity.setContent {} }
        rule.waitForIdle()
        file.delete()
        nextFile.delete()
    }
    @Test fun dpadChangesFullscreenLiveChannel() {
        ProviderFixture().use { provider ->
            val vm=rule.activity.vm
            val a=runBlocking { vm.repo.login("Test lecteur TV",provider.url,"test_user","test_secret_827").also { vm.repo.refresh(it) } }
            try {
                rule.waitUntil(10000) { vm.account.value?.id==a.id }
                rule.waitForIdle()
                val channel=runBlocking { vm.repo.dao.content(a.id,"TV","1")!! }
                val file=java.io.File(rule.activity.cacheDir,"test-only-channel.mp4")
                InstrumentationRegistry.getInstrumentation().context.assets.open("sample.mp4").use { source -> file.outputStream().use { source.copyTo(it) } }
                rule.runOnUiThread { vm.playbackUrl.value=file.toURI().toString(); vm.playback.value=PlayRequest(channel,preview=true) }
                rule.waitForIdle()
                rule.runOnUiThread { assertFalse(rule.activity.playerFullscreen); vm.choose(channel) }
                rule.waitUntil(10000) { vm.playback.value?.preview==false && rule.activity.playerFullscreen }
                var view: PlayerView?=null
                rule.waitUntil(10000) { rule.runOnUiThread { view=find(rule.activity.window.decorView) }; view!=null }
                rule.runOnUiThread { view!!.player!!.repeatMode=Player.REPEAT_MODE_ONE; view!!.player!!.seekTo(0); view!!.player!!.play(); view!!.hideController() }
                var hidden=false
                rule.waitUntil(10000) { rule.runOnUiThread { hidden=view!!.findViewById<View>(androidx.media3.ui.R.id.exo_controller).visibility!=View.VISIBLE }; hidden }
                rule.runOnUiThread { assertTrue(view!!.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.KEYCODE_DPAD_UP))) }
                try { rule.waitUntil(10000) { vm.playback.value?.content?.id=="3" } }
                catch(e: Throwable) { throw AssertionError("Zapping: selected=${vm.selected.value?.id}, playing=${vm.playback.value?.content?.id}, error=${vm.error.value}, channels=${runBlocking { vm.repo.dao.channels(a.id,"1").map { it.id } }}",e) }
                rule.runOnUiThread { vm.closePlayer() }
                rule.waitForIdle()
                file.delete()
            } finally { runBlocking { vm.repo.removeAccount(a.id) } }
        }
    }
    @Test fun softwareAudioDecodesDolbyAndAacWithSoundEnabled() {
        assertTrue(androidx.media3.decoder.ffmpeg.FfmpegLibrary.isAvailable())
        for(asset in listOf("sample.eac3","sample.mp4")) {
            val file=java.io.File(rule.activity.cacheDir,"audio-$asset")
            InstrumentationRegistry.getInstrumentation().context.assets.open(asset).use { input -> file.outputStream().use { input.copyTo(it) } }
            val item=Content("audio-test","FILM","fixture","fixture","Audio")
            rule.runOnUiThread { rule.activity.setContent { FlowPlayer(rule.activity.vm,PlayRequest(item,preview=true),file.toURI().toString(),Modifier.fillMaxSize()) } }
            var decoded=false
            rule.waitUntil(30000) {
                rule.runOnUiThread {
                    val p=find(rule.activity.window.decorView)?.player as? androidx.media3.exoplayer.ExoPlayer
                    decoded=p!=null && p.volume==1f && p.currentTracks.isTypeSelected(androidx.media3.common.C.TRACK_TYPE_AUDIO) && (p.audioDecoderCounters?.renderedOutputBufferCount ?: 0)>0
                }
                decoded
            }
            rule.onNodeWithText("Couper le son").performClick()
            rule.waitForIdle()
            rule.runOnUiThread { assertEquals(0f,find(rule.activity.window.decorView)!!.player!!.volume) }
            rule.onNodeWithText("Activer le son").performClick()
            rule.waitForIdle()
            rule.runOnUiThread { assertEquals(1f,find(rule.activity.window.decorView)!!.player!!.volume); rule.activity.setContent {} }
            rule.waitForIdle()
            file.delete()
        }
    }
    @Test fun fullscreenHidesBarsAndRestoresThemOnExit() {
        val file=java.io.File(rule.activity.cacheDir,"fullscreen.mp4")
        InstrumentationRegistry.getInstrumentation().context.assets.open("sample.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        for(kind in listOf("TV","FILM","SERIES")) {
            val item=Content("fullscreen-test",kind,"fixture","fixture","Plein écran")
            rule.runOnUiThread { rule.activity.setContent { FlowPlayer(rule.activity.vm,PlayRequest(item),file.toURI().toString(),Modifier.fillMaxSize()) } }
            var hidden=false
            rule.waitUntil(10000) { rule.runOnUiThread { hidden=rule.activity.playerFullscreen && androidx.core.view.ViewCompat.getRootWindowInsets(rule.activity.window.decorView)?.isVisible(androidx.core.view.WindowInsetsCompat.Type.systemBars())==false }; hidden }
            rule.runOnUiThread { rule.activity.setContent {} }
            rule.waitForIdle()
            assertFalse(rule.activity.playerFullscreen)
        }
        file.delete()
    }
    @Test fun tabletTouchPausesAndResumesFilmsAndEpisodes() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val file=java.io.File(rule.activity.cacheDir,"touch-pause.mp4")
        instrumentation.context.assets.open("sample.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        fun tap(button: View) {
            val rect=android.graphics.Rect()
            rule.runOnUiThread { assertTrue(button.getGlobalVisibleRect(rect)) }
            val now=android.os.SystemClock.uptimeMillis()
            for(action in listOf(android.view.MotionEvent.ACTION_DOWN,android.view.MotionEvent.ACTION_UP)) {
                val event=android.view.MotionEvent.obtain(now,android.os.SystemClock.uptimeMillis(),action,rect.exactCenterX(),rect.exactCenterY(),0)
                event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                instrumentation.sendPointerSync(event)
                event.recycle()
            }
            instrumentation.waitForIdleSync()
        }
        try {
            for(kind in listOf("FILM","SERIES")) {
                val item=Content("touch-pause-test",kind,"fixture","fixture","Pause tactile")
                val episode=if(kind=="SERIES") Episode("episode","Épisode",1,1,"mp4","","","") else null
                rule.runOnUiThread { rule.activity.setContent { FlowPlayer(rule.activity.vm,PlayRequest(item,episode),file.toURI().toString(),Modifier.fillMaxSize()) } }
                var view: PlayerView?=null
                var playing=false
                rule.waitUntil(30000) { rule.runOnUiThread { view=find(rule.activity.window.decorView); playing=view?.player?.isPlaying==true }; playing }
                rule.runOnUiThread { view!!.player!!.repeatMode=Player.REPEAT_MODE_ONE; view!!.controllerShowTimeoutMs=0; view!!.showController() }
                rule.waitForIdle()
                val button=view!!.findViewById<View>(androidx.media3.ui.R.id.exo_play_pause)
                // Inject real screen touches: performClick() would bypass an overlapping Compose layer.
                tap(button)
                var paused=false
                rule.waitUntil(5000) { rule.runOnUiThread { paused=!view!!.player!!.playWhenReady && !view!!.player!!.isPlaying }; paused }
                var position=0L
                var previousPosition: Long?=null
                var stableSince=android.os.SystemClock.uptimeMillis()
                // Pause is asynchronous: allow the playback thread to acknowledge and settle its clock.
                rule.waitUntil(5000) {
                    var settled=false
                    rule.runOnUiThread {
                        val p=view!!.player!!
                        val now=android.os.SystemClock.uptimeMillis()
                        val current=p.currentPosition
                        val previous=previousPosition
                        if(previous==null || kotlin.math.abs(current-previous)>10 || p.playWhenReady || p.isPlaying) stableSince=now
                        previousPosition=current; position=current
                        settled=!p.playWhenReady && !p.isPlaying && now-stableSince>=200
                    }
                    settled
                }
                android.os.SystemClock.sleep(300)
                rule.runOnUiThread { val p=view!!.player!!; assertFalse(p.playWhenReady); assertFalse(p.isPlaying); assertTrue("Paused $kind still advances: $position -> ${p.currentPosition}",kotlin.math.abs(position-p.currentPosition)<20) }
                tap(button)
                // This 1.024 s sample loops; resumed progress may wrap below the paused position.
                try {
                    rule.waitUntil(5000) { rule.runOnUiThread { playing=view!!.player!!.isPlaying && view!!.player!!.currentPosition!=position }; playing }
                } catch(e: Throwable) {
                    var state=""
                    rule.runOnUiThread { val p=view!!.player!!; state="kind=$kind pausedAt=$position now=${p.currentPosition} duration=${p.duration} ready=${p.playWhenReady} playing=${p.isPlaying} state=${p.playbackState} button=${button.contentDescription}" }
                    throw AssertionError("Touch resume failed: $state",e)
                }
                rule.runOnUiThread {
                    val lp=rule.activity.window.attributes; lp.screenBrightness=0.5f; rule.activity.window.attributes=lp
                    view!!.hideController()
                }
                var hidden=false
                rule.waitUntil(10000) { rule.runOnUiThread { hidden=view!!.findViewById<View>(androidx.media3.ui.R.id.exo_controller).visibility!=View.VISIBLE }; hidden }
                val rect=android.graphics.Rect()
                rule.runOnUiThread { assertTrue(view!!.getGlobalVisibleRect(rect)) }
                val down=android.os.SystemClock.uptimeMillis()
                for(step in 0..10) {
                    val action=when(step) { 0 -> android.view.MotionEvent.ACTION_DOWN; 10 -> android.view.MotionEvent.ACTION_UP; else -> android.view.MotionEvent.ACTION_MOVE }
                    val event=android.view.MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,rect.left+rect.width()*0.25f,rect.top+rect.height()*(0.75f-step*0.04f),0)
                    event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                    instrumentation.sendPointerSync(event); event.recycle()
                    android.os.SystemClock.sleep(16)
                }
                rule.runOnUiThread { assertTrue("Brightness gesture stopped working",rule.activity.window.attributes.screenBrightness>0.6f) }
                rule.runOnUiThread { rule.activity.setContent {} }
                rule.waitForIdle()
            }
        } finally {
            rule.runOnUiThread { rule.activity.setContent {} }
            rule.waitForIdle()
            file.delete()
        }
    }
}
