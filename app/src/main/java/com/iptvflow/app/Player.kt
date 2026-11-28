@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package com.iptvflow.app

import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.*
import androidx.media3.exoplayer.*
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder
import kotlinx.coroutines.*
import kotlin.math.abs

@Composable fun FlowPlayer(vm: FlowViewModel,request: PlayRequest,url: String,modifier: Modifier=Modifier,inPip: Boolean=false) {
    val context=LocalContext.current
    val activity=context as MainActivity
    val settings by vm.settings.collectAsState()
    val scope=rememberCoroutineScope()
    var message by remember(url) { mutableStateOf("") }
    var retryCount by remember(url) { mutableIntStateOf(0) }
    var retryJob by remember { mutableStateOf<Job?>(null) }
    var resolution by remember(url) { mutableStateOf("") }
    var locked by remember { mutableStateOf(false) }
    var aspect by remember { mutableIntStateOf(0) }
    var controls by remember { mutableStateOf(true) }
    var intendedPlay by remember(url) { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var audioNotice by remember(url) { mutableStateOf("") }
    var hasAudioTracks by remember(url) { mutableStateOf(false) }
    val audioTitle=tr("Pistes audio")
    val player=remember(url,request.offlineId) {
        val http=DefaultHttpDataSource.Factory().setUserAgent("IPTVFlow/1.0 Android").setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000).setAllowCrossProtocolRedirects(false)
        ExoPlayer.Builder(context).setRenderersFactory(DefaultRenderersFactory(context).setEnableDecoderFallback(true).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER))
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(if(request.offlineId.isNotBlank()) vm.offline.offlineFactory() else DefaultDataSource.Factory(context,http)))
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(settings.buffer*1000,(settings.buffer*3000).coerceAtLeast(30_000),1500,3000).build())
            .build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true)
                setHandleAudioBecomingNoisy(true)
                trackSelectionParameters=trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,false).build()
                volume=if(muted) 0f else 1f
                setMediaItem(request.downloadedMedia ?: MediaItem.fromUri(url)); if(request.resume>0) seekTo(request.resume); playWhenReady=true; prepare()
            }
    }
    // Keep disposal/progress callbacks bound to their own stream when zapping.
    val currentRequest by key(player) { rememberUpdatedState(request) }
    val currentInPip by rememberUpdatedState(inPip)
    val view=remember(player) { object: PlayerView(context) {
        private var allowDrag=false
        private var dragging=false
        private var startX=0f
        private var startY=0f
        private var lastY=0f
        private var volumeDelta=0f
        private val touchSlop=ViewConfiguration.get(context).scaledTouchSlop
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if(event.actionMasked==MotionEvent.ACTION_DOWN) {
                // Native controls receive every tap. Gestures start only on unobstructed video.
                allowDrag=!activity.isTv && !locked && !currentRequest.preview && !currentInPip && !isControllerFullyVisible
                dragging=false
                startX=event.x; startY=event.y; lastY=event.y; volumeDelta=0f
            }
            if(allowDrag && event.actionMasked==MotionEvent.ACTION_MOVE) {
                val dx=event.x-startX
                val dy=event.y-startY
                if(!dragging && abs(dy)>touchSlop && abs(dy)>abs(dx)) {
                    dragging=true
                    val cancel=MotionEvent.obtain(event)
                    cancel.action=MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                }
                if(dragging) {
                    val delta=event.y-lastY
                    val gestureHeight=height.coerceAtLeast(1)
                    if(startX<width/2f) {
                        val lp=activity.window.attributes
                        val base=lp.screenBrightness.takeIf { it>=0 } ?: 0.5f
                        lp.screenBrightness=(base-delta/gestureHeight).coerceIn(0.02f,1f)
                        activity.window.attributes=lp
                    } else {
                        volumeDelta+=delta
                        if(abs(volumeDelta)>gestureHeight/15f) {
                            val audio=context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
                            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,if(volumeDelta<0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI)
                            volumeDelta=0f
                        }
                    }
                    lastY=event.y
                    return true
                }
            }
            if(event.actionMasked==MotionEvent.ACTION_UP || event.actionMasked==MotionEvent.ACTION_CANCEL) {
                allowDrag=false
                if(dragging) { dragging=false; return true }
            }
            return super.dispatchTouchEvent(event)
        }
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val r=currentRequest
            // Handle channel keys before PlayerView consumes D-pad to reveal controls.
            if(event.action==KeyEvent.ACTION_DOWN && !isControllerFullyVisible && r.content.kind=="TV" && !r.preview) when(event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_CHANNEL_UP -> { vm.zap(1); return true }
                KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_CHANNEL_DOWN -> { vm.zap(-1); return true }
            }
            return super.dispatchKeyEvent(event)
        }
    }.apply { this.player=player; setShowSubtitleButton(true); setShowNextButton(false); setShowPreviousButton(false); setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { controls=it==android.view.View.VISIBLE }); controllerAutoShow=true; controllerShowTimeoutMs=4000; keepScreenOn=true } }
    LaunchedEffect(view,request.preview) { controls=view.isControllerFullyVisible; if(activity.isTv && !request.preview) { view.requestFocus(); view.showController() } }
    DisposableEffect(player) {
        fun updateAudio(tracks: Tracks) {
            hasAudioTracks=tracks.containsType(C.TRACK_TYPE_AUDIO)
            audioNotice=when {
                tracks.groups.isNotEmpty() && !hasAudioTracks -> "Ce flux ne contient pas de piste audio."
                hasAudioTracks && !tracks.isTypeSupported(C.TRACK_TYPE_AUDIO,true) -> "Piste audio non prise en charge par cet appareil. Essayez une autre piste audio ou un lecteur externe."
                else -> ""
            }
        }
        val listener=object: Player.Listener {
            override fun onTracksChanged(tracks: Tracks) { updateAudio(tracks) }
            override fun onVideoSizeChanged(videoSize: VideoSize) { resolution="${videoSize.width} × ${videoSize.height}" }
            override fun onPlaybackStateChanged(state: Int) {
                if(state==Player.STATE_READY) { message=""; retryCount=0 }
                if(state==Player.STATE_ENDED && settings.autoplay && currentRequest.episode!=null) vm.nextEpisode()
            }
            override fun onPlayerError(error: PlaybackException) {
                val retryable=error.errorCode in 2000..2009 || error.errorCode==PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                message=when {
                    currentRequest.offlineId.isNotBlank() -> "Lecture hors connexion impossible. Vérifiez que le téléchargement est complet et que son support est connecté."
                    error.errorCode in 4000..4999 -> "Format ou codec non pris en charge par cet appareil. Essayez un lecteur externe."
                    error.errorCode in 5000..5999 -> "Sortie audio indisponible. Essayez une autre piste audio ou un lecteur externe."
                    error.errorCode==PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Flux refusé ou indisponible auprès du fournisseur."
                    else -> "Lecture interrompue. Vérifiez votre connexion."
                }
                if(retryable && currentRequest.offlineId.isBlank() && retryCount<5) { retryCount++; retryJob?.cancel(); retryJob=scope.launch { delay((1000L shl retryCount.coerceAtMost(4))); message="Reconnexion $retryCount/5…"; if(currentRequest.content.kind=="TV") player.seekToDefaultPosition(); player.prepare(); player.playWhenReady=intendedPlay } }
            }
        }
        player.addListener(listener)
        updateAudio(player.currentTracks)
        onDispose {
            retryJob?.cancel()
            val pos=player.currentPosition; val dur=player.duration
            vm.task { vm.repo.record(currentRequest,pos,dur); yield(); vm.offline.onClosed(currentRequest,pos,dur) }
            view.player=null; player.removeListener(listener); player.release()
        }
    }
    DisposableEffect(activity,request.preview) {
        activity.setPlayerFullscreen(!request.preview)
        onDispose { activity.setPlayerFullscreen(false) }
    }
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner,player) {
        val observer=LifecycleEventObserver { _,event ->
            when(event) {
                Lifecycle.Event.ON_STOP -> if(!activity.isInPictureInPictureMode) { intendedPlay=player.playWhenReady; player.pause(); vm.task { vm.repo.record(currentRequest,player.currentPosition,player.duration) } }
                Lifecycle.Event.ON_START -> if(intendedPlay) player.play()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(observer)
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { owner.lifecycle.removeObserver(observer); activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    LaunchedEffect(player,muted) { player.volume=if(muted) 0f else 1f }
    LaunchedEffect(player) { if(!request.preview) vm.autoDownloadNext(currentRequest) }
    LaunchedEffect(player) { while(true) { delay(5000); vm.repo.record(currentRequest,player.currentPosition,player.duration) } }
    Box(modifier.background(Color.Black)) {
        key(player) { AndroidView(factory={ view },modifier=Modifier.fillMaxSize(),update={ v ->
            v.useController=!request.preview && !locked && !inPip
            v.resizeMode=if(aspect==3) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            if(aspect==1 || aspect==2) { val ratio=if(aspect==1) 16f/9 else 4f/3; v.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)?.setAspectRatio(ratio) }
        }) }
        if(request.preview) Box(Modifier.matchParentSize().semanticsLabel(tr("Afficher en plein écran")).clickable { vm.fullscreen() })
        if(!request.preview && !inPip && (controls || locked || message.isNotEmpty() || audioNotice.isNotEmpty())) Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha=0.65f)).padding(10.dp)) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FlowButton("Retour",onClick={ vm.closePlayer() })
                Text(request.episode?.title ?: request.content.title,modifier=Modifier.weight(1f).padding(8.dp),color=Color.White,maxLines=1)
                if(!activity.isTv) FlowButton(if(locked) "Déverrouiller" else "Verrouiller",onClick={ locked=!locked })
            }
            if(!locked) LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                item { FlowButton("Plein écran",onClick={ activity.setPlayerFullscreen(true); view.hideController(); controls=false }) }
                item { FlowButton(if(muted) "Activer le son" else "Couper le son",onClick={ muted=!muted }) }
                item { FlowButton("Pistes audio",onClick={ TrackSelectionDialogBuilder(context,audioTitle,player,C.TRACK_TYPE_AUDIO).setShowDisableOption(false).build().show() },enabled=hasAudioTracks) }
                item { FlowButton(listOf("Original","16:9","4:3","Zoom")[aspect],onClick={ aspect=(aspect+1)%4 }) }
                if(request.offlineId.isBlank()) item { FlowButton("Externe",onClick={ vm.task {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url),"video/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); player.pause() }
                    catch(_:android.content.ActivityNotFoundException) { vm.error.value="Installez un lecteur vidéo compatible, par exemple VLC." }
                } }) }
                if(!activity.isTv) item { FlowButton("Fenêtre",onClick={ activity.pip() }) }
                if(request.content.kind=="TV") { item { FlowButton("Chaîne −",onClick={ vm.zap(-1) }) }; item { FlowButton("Chaîne +",onClick={ vm.zap(1) }) } }
                item { Text(resolution,color=Color.White,modifier=Modifier.padding(8.dp)) }
            }
            if(audioNotice.isNotEmpty()) Text(tr(audioNotice),color=Color.White)
            if(message.isNotEmpty()) { Text(tr(message),color=Color.White); FlowButton("Réessayer",onClick={ retryCount=0; player.prepare(); player.playWhenReady=true }) }
        }
        if(request.preview) LazyRow(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha=0.5f)).padding(6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            item { FlowButton("Plein écran",onClick={ vm.fullscreen() }) }
            item { FlowButton(if(muted) "Activer le son" else "Couper le son",onClick={ muted=!muted }) }
        }
    }
}
