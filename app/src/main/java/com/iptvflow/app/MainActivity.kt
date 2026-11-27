package com.iptvflow.app

import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat

class MainActivity: ComponentActivity() {
    val vm: FlowViewModel by viewModels()
    var inPip by mutableStateOf(false)
    val isTv: Boolean get() = (getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType==Configuration.UI_MODE_TYPE_TELEVISION
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        setContent { FlowRoot(vm,isTv,inPip) }
    }
    fun pip() {
        if(!isTv && packageManager.hasSystemFeature("android.software.picture_in_picture"))
            try { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16,9)).build()) } catch(_:Exception) { vm.error.value="Le mode fenêtre flottante est indisponible." }
    }
    override fun onUserLeaveHint() { super.onUserLeaveHint(); if(vm.playback.value?.preview==false) pip() }
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean,newConfig: Configuration) { super.onPictureInPictureModeChanged(isInPictureInPictureMode,newConfig); inPip=isInPictureInPictureMode }
}
