package com.sfj3861.framerush

import android.app.Activity
import android.content.Intent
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
import kotlin.math.roundToInt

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
    var sourceFps by remember { mutableFloatStateOf(30f) }
    var targetFps by remember { mutableFloatStateOf(120f) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.message ?: "No se pudo reproducir el vídeo."
                }
            })
        }
    }

    fun loadVideo(uri: Uri) {
        videoUri = uri
        playbackError = null
        sourceFps = readSourceFrameRate(context, uri)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = false
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { }
            loadVideo(uri)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) result.data?.data?.let(::loadVideo)
    }

    val playbackSpeed = (targetFps / sourceFps.coerceAtLeast(1f)).coerceIn(0.05f, 16f)
    LaunchedEffect(playbackSpeed, videoUri) {
        if (videoUri != null) player.setPlaybackSpeed(playbackSpeed)
    }
    DisposableEffect(player) { onDispose { player.release() } }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("FrameRush", style = MaterialTheme.typography.headlineLarge)
                Text("Controla el tiempo de reproducción mediante FPS virtuales.")

                Card(Modifier.fillMaxWidth().height(220.dp)) {
                    if (videoUri != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { PlayerView(it).apply { this.player = player; useController = true } },
                            update = { it.player = player }
                        )
                    } else {
                        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center) {
                            Text("Todavía no hay ningún vídeo")
                            Text("Graba uno o importa un archivo para empezar.")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(Modifier.weight(1f), onClick = {
                        val intent = Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)
                        if (intent.resolveActivity(context.packageManager) != null) cameraLauncher.launch(intent)
                        else playbackError = "No se encontró una aplicación de cámara compatible."
                    }) { Text("Grabar") }
                    OutlinedButton(Modifier.weight(1f), onClick = { importLauncher.launch(arrayOf("video/*")) }) {
                        Text("Importar")
                    }
                }

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FPS virtuales", style = MaterialTheme.typography.titleLarge)
                        Text("${targetFps.roundToInt()} FPS", style = MaterialTheme.typography.headlineMedium)
                        Slider(value = targetFps, onValueChange = { targetFps = it }, valueRange = 3f..480f)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(3f, 24f, 30f, 60f, 120f, 144f, 240f, 360f, 480f).forEach { fps ->
                                OutlinedButton(
                                    onClick = { targetFps = fps },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) { Text(fps.roundToInt().toString(), style = MaterialTheme.typography.labelSmall) }
                            }
                        }
                    }
                }

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Procesamiento", style = MaterialTheme.typography.titleLarge)
                        InfoRow("FPS de origen", "${sourceFps.roundToInt()} FPS")
                        InfoRow("FPS virtuales", "${targetFps.roundToInt()} FPS")
                        InfoRow("Velocidad calculada", "${"%.2f".format(playbackSpeed)}×")
                        Text(
                            "Fórmula: FPS virtuales ÷ FPS de origen. El vídeo avanza más rápido o más lento; no se crean fotogramas nuevos.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = videoUri != null,
                        onClick = { if (player.isPlaying) player.pause() else player.play() }
                    ) { Text(if (isPlaying) "Pausar" else "Reproducir") }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = videoUri != null,
                        onClick = { player.seekTo(0); player.pause() }
                    ) { Text("Reiniciar") }
                }

                playbackError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    "Los FPS virtuales controlan la velocidad temporal. La pantalla mantiene su propia frecuencia de refresco.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value)
    }
}

private fun readSourceFrameRate(context: android.content.Context, uri: Uri): Float {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            ?.toFloatOrNull()?.takeIf { it > 0f } ?: 30f
    } catch (_: Exception) {
        30f
    } finally {
        retriever.release()
    }
}
