package com.sfj3861.framerush

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlin.math.roundToInt

private const val MIN_VIRTUAL_FPS = 3f
private const val MAX_VIRTUAL_FPS = 480f
private const val FALLBACK_SOURCE_FPS = 30f

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FrameRushScreen() }
    }
}

@Composable
private fun FrameRushScreen() {
    val context = LocalContext.current
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var sourceInfo by remember { mutableStateOf(SourceFrameRate(FALLBACK_SOURCE_FPS, true)) }
    var targetFps by remember { mutableFloatStateOf(120f) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.message ?: "No se pudo reproducir el vídeo."
                    isPlaying = false
                }
            })
        }
    }

    fun loadVideo(uri: Uri) {
        videoUri = uri
        playbackError = null
        sourceInfo = readSourceFrameRate(context, uri)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.pause()
        player.seekTo(0)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            loadVideo(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let(::loadVideo)
                ?: run { playbackError = "La cámara no devolvió un vídeo. Prueba a importarlo." }
        }
    }

    val requestedSpeed = targetFps / sourceInfo.fps.coerceAtLeast(1f)
    // Media3 accepts positive playback speeds. The upper bound avoids extreme decoder/audio load.
    val playbackSpeed = requestedSpeed.coerceIn(0.05f, 32f)
    val effectiveFps = sourceInfo.fps * playbackSpeed

    LaunchedEffect(playbackSpeed, videoUri) {
        if (videoUri != null) {
            player.setPlaybackSpeed(playbackSpeed)
        }
    }

    DisposableEffect(player) {
        onDispose { player.release() }
    }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("FrameRush", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Graba o importa un vídeo y controla su velocidad con FPS virtuales.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    if (videoUri != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { viewContext ->
                                PlayerView(viewContext).apply {
                                    this.player = player
                                    useController = true
                                }
                            },
                            update = { it.player = player }
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Sin vídeo seleccionado")
                            Text(
                                "Graba un vídeo o importa uno para empezar.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val intent = Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)
                            if (intent.resolveActivity(context.packageManager) != null) {
                                cameraLauncher.launch(intent)
                            } else {
                                playbackError = "No se encontró una aplicación de cámara."
                            }
                        }
                    ) {
                        Text("Grabar")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { importLauncher.launch(arrayOf("video/*")) }
                    ) {
                        Text("Importar")
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Velocidad por FPS", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${targetFps.roundToInt()} FPS",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Slider(
                            value = targetFps,
                            onValueChange = { targetFps = it },
                            valueRange = MIN_VIRTUAL_FPS..MAX_VIRTUAL_FPS
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(listOf(3f, 30f, 60f), listOf(120f, 240f, 480f)).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { fps ->
                                        FilterChip(
                                            selected = targetFps.roundToInt() == fps.roundToInt(),
                                            onClick = { targetFps = fps },
                                            label = { Text(fps.roundToInt().toString()) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Resultado", style = MaterialTheme.typography.titleLarge)
                        InfoRow(
                            "FPS del vídeo",
                            "${formatFps(sourceInfo.fps)}" + if (sourceInfo.isEstimated) " (estimados)" else ""
                        )
                        InfoRow("FPS virtuales solicitados", "${targetFps.roundToInt()}")
                        InfoRow("Velocidad", "${String.format(Locale.getDefault(), "%.2f", playbackSpeed)}×")
                        if (kotlin.math.abs(effectiveFps - targetFps) > 0.5f) {
                            Text(
                                "La velocidad máxima limita el resultado a unos ${formatFps(effectiveFps)} FPS virtuales.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = videoUri != null,
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                    ) {
                        Text(if (isPlaying) "Pausar" else "Reproducir")
                    }

                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = videoUri != null,
                        onClick = {
                            player.pause()
                            player.seekTo(0)
                        }
                    ) {
                        Text("Reiniciar")
                    }
                }

                playbackError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }

                Text(
                    "Los FPS virtuales cambian el avance del tiempo del vídeo. No aumentan los Hz físicos de la pantalla ni generan fotogramas nuevos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private data class SourceFrameRate(
    val fps: Float,
    val isEstimated: Boolean
)

private fun readSourceFrameRate(context: Context, uri: Uri): SourceFrameRate {
    // First try the video track's nominal frame-rate metadata.
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(context, uri, null)
        for (index in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                val fps = format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                if (fps in 1f..1000f) return SourceFrameRate(fps, false)
            }
        }
    } catch (_: Exception) {
        // Continue with the metadata retriever fallback.
    } finally {
        extractor.release()
    }

    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val captureRate = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            ?.toFloatOrNull()
        if (captureRate != null && captureRate in 1f..1000f) {
            return SourceFrameRate(captureRate, false)
        }
    } catch (_: Exception) {
        // Use the documented fallback below.
    } finally {
        retriever.release()
    }

    return SourceFrameRate(FALLBACK_SOURCE_FPS, true)
}

private fun formatFps(value: Float): String =
    String.format(Locale.getDefault(), "%.1f", value)
