package com.lumina.liquidgallery.feature.video

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class GestureHudType { NONE, BRIGHTNESS, VOLUME }

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun VideoPlayerScreen(
    media: MediaItem,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val activity = remember(context) { context.findActivity() }

    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(media.durationMs.coerceAtLeast(0L)) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isSeeking by remember { mutableStateOf(false) }

    // Double-tap ±10s seek indicator state
    var seekIndicatorDelta by remember { mutableIntStateOf(0) }
    var seekIndicatorSeq by remember { mutableIntStateOf(0) }

    // Vertical slide gesture state (left = brightness, right = volume)
    var playerSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHud by remember { mutableStateOf(GestureHudType.NONE) }
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness ?: -1f
        mutableFloatStateOf(if (current in 0f..1f) current else 0.5f)
    }
    var volumeLevel by remember {
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf((cur.toFloat() / maxVolume).coerceIn(0f, 1f))
    }

    val exoPlayer = remember(media.contentUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoMediaItem.fromUri(Uri.parse(media.contentUri)))
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }
        }
        exoPlayer.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isSeeking) {
        while (isPlaying && !isSeeking) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(media.durationMs)
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isSeeking, showSpeedMenu) {
        if (controlsVisible && isPlaying && !isSeeking && !showSpeedMenu) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekIndicatorSeq) {
        if (seekIndicatorDelta != 0) {
            delay(750L)
            seekIndicatorDelta = 0
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { playerSize = it }
            .pointerInput(exoPlayer) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        val w = playerSize.width.coerceAtLeast(1)
                        val dur = exoPlayer.duration.coerceAtLeast(0L)
                        when {
                            offset.x < w * 0.35f -> {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                positionMs = target
                                seekIndicatorDelta = -10
                                seekIndicatorSeq++
                            }
                            offset.x > w * 0.65f -> {
                                val target = (exoPlayer.currentPosition + 10_000L)
                                    .let { if (dur > 0L) it.coerceAtMost(dur) else it }
                                exoPlayer.seekTo(target)
                                positionMs = target
                                seekIndicatorDelta = 10
                                seekIndicatorSeq++
                            }
                            else -> {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        val width = playerSize.width.coerceAtLeast(1)
                        activeHud = when {
                            startOffset.x < width * 0.45f -> {
                                val current = activity?.window?.attributes?.screenBrightness ?: -1f
                                if (current in 0f..1f) brightnessLevel = current
                                GestureHudType.BRIGHTNESS
                            }
                            startOffset.x > width * 0.55f -> {
                                val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                volumeLevel = (cur.toFloat() / maxVolume).coerceIn(0f, 1f)
                                GestureHudType.VOLUME
                            }
                            else -> GestureHudType.NONE
                        }
                    },
                    onDragEnd = { activeHud = GestureHudType.NONE },
                    onDragCancel = { activeHud = GestureHudType.NONE },
                    onVerticalDrag = { change, dragAmount ->
                        val h = playerSize.height.coerceAtLeast(1).toFloat()
                        val delta = -dragAmount / (h * 0.65f)
                        when (activeHud) {
                            GestureHudType.BRIGHTNESS -> {
                                change.consume()
                                brightnessLevel = (brightnessLevel + delta).coerceIn(0.02f, 1f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = brightnessLevel
                                    win.attributes = lp
                                }
                            }
                            GestureHudType.VOLUME -> {
                                change.consume()
                                volumeLevel = (volumeLevel + delta).coerceIn(0f, 1f)
                                val targetStep = (volumeLevel * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                isMuted = targetStep == 0
                                exoPlayer.volume = if (isMuted) 0f else 1f
                            }
                            GestureHudType.NONE -> Unit
                        }
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { it.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        // Double-tap ±10s seek feedback pill
        AnimatedVisibility(
            visible = seekIndicatorDelta != 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(
                    if (seekIndicatorDelta < 0) Alignment.CenterStart else Alignment.CenterEnd
                )
                .padding(horizontal = 42.dp)
        ) {
            Column(
                modifier = Modifier
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        isDark = true,
                        blurRadius = 20.dp,
                        cornerRadiusDp = 28.dp
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (seekIndicatorDelta < 0) Icons.Rounded.Replay10 else Icons.Rounded.Forward10,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = if (seekIndicatorDelta < 0) "-10s" else "+10s",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Brightness / Volume slide HUD
        AnimatedVisibility(
            visible = activeHud != GestureHudType.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(
                    if (activeHud == GestureHudType.BRIGHTNESS) Alignment.CenterStart
                    else Alignment.CenterEnd
                )
                .padding(horizontal = 28.dp)
        ) {
            val isBrightness = activeHud == GestureHudType.BRIGHTNESS
            val level = if (isBrightness) brightnessLevel else volumeLevel
            Column(
                modifier = Modifier
                    .width(58.dp)
                    .height(190.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(30.dp),
                        isDark = true,
                        blurRadius = 22.dp,
                        cornerRadiusDp = 30.dp
                    )
                    .padding(vertical = 14.dp, horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = when {
                        isBrightness -> Icons.Rounded.Brightness6
                        level <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .weight(1f)
                        .padding(vertical = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(level.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF7CD4FD))
                    )
                }
                Text(
                    text = "${(level * 100).roundToInt()}%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Top floating bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassCircleControl(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )

                Text(
                    text = media.displayName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCircleControl(
                        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
                        else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        }
                    )

                    Box {
                        GlassCircleControl(
                            icon = Icons.Rounded.Speed,
                            contentDescription = "Playback speed",
                            onClick = { showSpeedMenu = true }
                        )
                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false }
                        ) {
                            listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${speed}x",
                                            fontWeight = if (speed == playbackSpeed) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        playbackSpeed = speed
                                        exoPlayer.setPlaybackSpeed(speed)
                                        showSpeedMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Center transport controls (-10s, Play/Pause, +10s)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleControl(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Back 10 seconds",
                    onClick = {
                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                        exoPlayer.seekTo(target)
                        positionMs = target
                        seekIndicatorDelta = -10
                        seekIndicatorSeq++
                    }
                )
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            isDark = true,
                            blurRadius = 22.dp,
                            cornerRadiusDp = 38.dp
                        )
                        .clip(CircleShape)
                        .clickable {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
                GlassCircleControl(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    onClick = {
                        val dur = exoPlayer.duration.coerceAtLeast(0L)
                        val target = (exoPlayer.currentPosition + 10_000L)
                            .let { if (dur > 0L) it.coerceAtMost(dur) else it }
                        exoPlayer.seekTo(target)
                        positionMs = target
                        seekIndicatorDelta = 10
                        seekIndicatorSeq++
                    }
                )
            }
        }

        // Bottom seek panel
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        isDark = true,
                        blurRadius = 24.dp,
                        cornerRadiusDp = 28.dp
                    )
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                    onValueChange = {
                        isSeeking = true
                        positionMs = it.toLong()
                    },
                    onValueChangeFinished = {
                        exoPlayer.seekTo(positionMs)
                        isSeeking = false
                    },
                    valueRange = 0f..sliderMax,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color(0xFF7CD4FD),
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Formatters.formatDuration(positionMs),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${playbackSpeed}x",
                            color = Color(0xFF7CD4FD),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = Formatters.formatDuration(durationMs),
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCircleControl(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .liquidGlassSurface(
                shape = CircleShape,
                isDark = true,
                blurRadius = 18.dp,
                cornerRadiusDp = 22.dp
            )
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(21.dp)
        )
    }
}
