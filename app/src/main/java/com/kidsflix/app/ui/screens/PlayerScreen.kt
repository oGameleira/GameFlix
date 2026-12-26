package com.kidsflix.app.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    videoUri: Uri,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showControls by remember { mutableStateOf(true) }
    var interactionCounter by remember { mutableIntStateOf(0) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }

    // Atualiza o estado do isPlaying quando o exoPlayer muda
    DisposableEffect(exoPlayer) {
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        exoPlayer.addListener(listener)
        isPlaying = exoPlayer.isPlaying
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Mantém a tela acesa enquanto o vídeo estiver sendo reproduzido
    val view = LocalView.current
    DisposableEffect(view, isPlaying) {
        view.keepScreenOn = isPlaying
        onDispose {
            view.keepScreenOn = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    // Escuta eventos do sistema para detectar quando a tela do dispositivo é desligada (Botão Power/Sleep)
    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == android.content.Intent.ACTION_SCREEN_OFF) {
                    // Pausa a reprodução do vídeo e disponibiliza os botões ao religar a tela
                    exoPlayer.pause()
                    showControls = true
                }
            }
        }
        val filter = android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF)
        context.registerReceiver(receiver, filter)

        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: Exception) {
                // Previne exceções se já tiver sido desregistrado
            }
        }
    }

    // Temporizador para esconder os controles após 3.5s sem interação durante a reprodução
    LaunchedEffect(showControls, isPlaying, interactionCounter) {
        if (showControls && isPlaying) {
            delay(3500L)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        // Revela os botões ao tocar em áreas livres da tela
                        showControls = !showControls
                    }
                )
            }
    ) {
        // Player de Vídeo Nativo ExoPlayer (Interface 100% personalizada sem controles nativos duplos)
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                }
            },
            update = { playerView ->
                playerView.useController = false
            },
            modifier = Modifier.fillMaxSize()
        )

        // Botão Voltar (Aumentado para 80dp)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .padding(24.dp)
                .align(Alignment.TopStart)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF7B1FA2).copy(alpha = 0.8f)) // Roxo claro semitransparente
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp) // Ícone aumentado em +25%
                )
            }
        }

        // Botão de Play/Pause Centralizado (Mesmo padrão de tamanho 80dp e cor Roxo 0xFF7B1FA2)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            IconButton(
                onClick = {
                    interactionCounter++
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        exoPlayer.play()
                        showControls = false
                    }
                },
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF7B1FA2).copy(alpha = 0.85f)) // Roxo padrão dos botões
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
            }
        }

        // =========================================================================
        // BARRA DE PROGRESSO E TEMPO DO VÍDEO (SLIDER HORIZONTAL ESTILIZADO)
        // =========================================================================
        var currentPositionMs by remember { mutableStateOf(0L) }
        var durationMs by remember { mutableStateOf(0L) }

        // Loop contínuo para atualizar a posição do tempo atual durante a reprodução
        LaunchedEffect(exoPlayer) {
            while (true) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                delay(300L)
            }
        }

        fun formatTime(ms: Long): String {
            val totalSeconds = (ms / 1000).coerceAtLeast(0L)
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            val hours = minutes / 60
            return if (hours > 0) {
                String.format("%d:%02d:%02d", hours, minutes % 60, seconds)
            } else {
                String.format("%02d:%02d", minutes, seconds)
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp, start = 32.dp, end = 110.dp)
                .align(Alignment.BottomStart)
        ) {
            Surface(
                color = Color(0xFF7B1FA2).copy(alpha = 0.85f), // Roxo padrão dos botões
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    // Tempo Atual
                    Text(
                        text = formatTime(currentPositionMs),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Slider Horizontal do Filme
                    val currentFraction = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

                    Slider(
                        value = currentFraction,
                        onValueChange = { newFraction ->
                            interactionCounter++
                            if (durationMs > 0L) {
                                val targetMs = (newFraction * durationMs).toLong()
                                currentPositionMs = targetMs
                                exoPlayer.seekTo(targetMs)
                            }
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    // Duração Total
                    Text(
                        text = formatTime(durationMs),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Controle de Volume com AudioManager nativo do sistema Android + ExoPlayer
        val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
        val maxVolume = remember { audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC) }
        var volumeLevel by remember {
            val sysVol = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat()
            val maxVolFloat = if (maxVolume > 0) maxVolume.toFloat() else 1f
            mutableStateOf(sysVol / maxVolFloat)
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .padding(end = 24.dp)
                .fillMaxHeight(0.7f)
                .align(Alignment.CenterEnd)
        ) {
            Surface(
                color = Color(0xFF7B1FA2).copy(alpha = 0.85f), // Roxo padrão dos botões
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .width(72.dp)
                    .padding(vertical = 4.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 16.dp)
                ) {
                    IconButton(
                        onClick = {
                            interactionCounter++
                            if (volumeLevel > 0f) {
                                volumeLevel = 0f
                                audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 0, 0)
                                exoPlayer.volume = 0f
                            } else {
                                volumeLevel = 0.5f
                                val targetVol = (0.5f * maxVolume).toInt()
                                audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, targetVol, 0)
                                exoPlayer.volume = 1f
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (volumeLevel == 0f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Volume",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Slider vertical de preenchimento total de 70% da tela
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        val sliderWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxHeight.toPx() }.toInt()
                        
                        androidx.compose.ui.layout.Layout(
                            content = {
                                Slider(
                                    value = volumeLevel,
                                    onValueChange = { newVolume ->
                                        interactionCounter++
                                        volumeLevel = newVolume
                                        val targetSystemVol = (newVolume * maxVolume).toInt()
                                        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, targetSystemVol, 0)
                                        exoPlayer.volume = if (newVolume > 0f) 1f else 0f
                                    },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                    )
                                )
                            }
                        ) { measurables, constraints ->
                            val placeable = measurables.first().measure(
                                androidx.compose.ui.unit.Constraints.fixed(
                                    width = sliderWidthPx,
                                    height = constraints.maxWidth
                                )
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeWithLayer(
                                    x = (constraints.maxWidth - placeable.width) / 2,
                                    y = (constraints.maxHeight - placeable.height) / 2
                                ) {
                                    rotationZ = -90f
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
