package com.iptvflow.app

import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity: ComponentActivity() {
    val vm: FlowViewModel by viewModels()
    var inPip by mutableStateOf(false)
    var playerFullscreen: Boolean = false
        private set
    val isTv: Boolean get() = (getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType==Configuration.UI_MODE_TYPE_TELEVISION
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        volumeControlStream=AudioManager.STREAM_MUSIC
        setContent { FlowRoot(vm,isTv,inPip) }
        if(intent.getBooleanExtra("downloads",false)) { vm.closePlayer(); vm.navigate("downloads") }
    }
    override fun onStart() {
        super.onStart()
        vm.task { if(vm.offline.snapshot().any { !it.complete }) vm.offline.startExisting() }
    }
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.getBooleanExtra("downloads",false)) { vm.closePlayer(); vm.navigate("downloads") }
    }
    fun setPlayerFullscreen(enabled: Boolean) {
        playerFullscreen=enabled
        applyPlayerWindowMode()
    }
    private fun applyPlayerWindowMode() {
        if(inPip) return
        WindowCompat.getInsetsController(window,window.decorView).apply {
            systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if(playerFullscreen) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) applyPlayerWindowMode()
    }
    fun pip() {
        if(!isTv && packageManager.hasSystemFeature("android.software.picture_in_picture"))
            try { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16,9)).build()) } catch(_:Exception) { vm.error.value="Le mode fenêtre flottante est indisponible." }
    }
    override fun onUserLeaveHint() { super.onUserLeaveHint(); if(vm.playback.value?.preview==false) pip() }
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean,newConfig: Configuration) { super.onPictureInPictureModeChanged(isInPictureInPictureMode,newConfig); inPip=isInPictureInPictureMode; applyPlayerWindowMode() }
}
