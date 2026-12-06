package com.audiopro.player

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.lifecycle.lifecycleScope
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder

private val Bg = Color(0xFF090B12)
private val Panel = Color(0xFF171B27)
private val Accent = Color(0xFFB48CFF)
private val Muted = Color(0xFF9AA3B8)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var equalizer: Equalizer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            mediaController = controllerFuture?.get()
        }, mainExecutor)

        setContent {
            AudioProScreen(
                onPickAudio = { uri -> playUri(uri) },
                onPlayStream = { url, title -> playStream(url, title) },
                onToggle = { mediaController?.let { if (it.isPlaying) it.pause() else it.play() } },
                onNext = { mediaController?.seekToNextMediaItem() },
                onPrevious = { mediaController?.seekToPreviousMediaItem() },
                onLyrics = { title, callback -> fetchLyrics(title, callback) },
                onEqualizer = { enabled -> setEqualizer(enabled) },
                isPlaying = { mediaController?.isPlaying == true },
                currentTitle = { mediaController?.mediaMetadata?.title?.toString() ?: "Nada reproduciéndose" }
            )
        }
    }

    private fun playUri(uri: Uri) {
        mediaController?.let { player ->
            val item = MediaItem.Builder().setUri(uri).build()
            player.setMediaItem(item)
            player.prepare()
            player.play()
        }
    }

    private fun playStream(url: String, title: String) {
        mediaController?.let { player ->
            val metadata = MediaMetadata.Builder().setTitle(title.ifBlank { "Audio online" }).build()
            player.setMediaItem(MediaItem.Builder().setUri(url.trim()).setMediaMetadata(metadata).build())
            player.prepare()
            player.play()
        }
    }

    private fun setEqualizer(enabled: Boolean) {
        try {
            if (enabled) {
                // Session 0 targets the global output mix on devices that support it.
                if (equalizer == null) equalizer = Equalizer(0, 0).apply { this.enabled = true }
            } else {
                equalizer?.release()
                equalizer = null
            }
        } catch (_: Exception) { }
    }

    private fun fetchLyrics(title: String, callback: (String) -> Unit) {
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val result = try {
                val query = URLEncoder.encode(title, "UTF-8")
                val request = Request.Builder()
                    .url("https://lrclib.net/api/search?q=$query")
                    .header("User-Agent", "AudioPro/1.0 Android")
                    .build()
                OkHttpClient().newCall(request).execute().use { response ->
                    if (!response.isSuccessful) "No se encontraron letras."
                    else {
                        val arr = JSONArray(response.body?.string() ?: "[]")
                        if (arr.length() == 0) "No se encontraron letras."
                        else {
                            val obj = arr.getJSONObject(0)
                            obj.optString("syncedLyrics").takeIf { it.isNotBlank() }
                                ?: obj.optString("plainLyrics").ifBlank { "No hay letras disponibles." }
                        }
                    }
                }
            } catch (_: Exception) { "No se pudieron cargar las letras. Comprueba tu conexión." }
            launch(kotlinx.coroutines.Dispatchers.Main) { callback(result) }
        }
    }

    override fun onDestroy() {
        equalizer?.release()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioProScreen(
    onPickAudio: (Uri) -> Unit,
    onPlayStream: (String, String) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onLyrics: (String, (String) -> Unit) -> Unit,
    onEqualizer: (Boolean) -> Unit,
    isPlaying: () -> Boolean,
    currentTitle: () -> String
) {
    var tab by remember { mutableStateOf(0) }
    var streamUrl by remember { mutableStateOf("") }
    var streamTitle by remember { mutableStateOf("Mi streaming") }
    var playing by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Nada reproduciéndose") }
    var lyrics by remember { mutableStateOf("Pulsa «Buscar letras» para consultar letras disponibles.") }
    var equalizerEnabled by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickAudio(uri)
    }

    LaunchedEffect(Unit) {
        while (true) {
            playing = isPlaying()
            title = currentTitle()
            kotlinx.coroutines.delay(500)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Biblioteca") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Wifi, null) }, label = { Text("Online") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Equalizer, null) }, label = { Text("Sonido") })
            }
        }) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("AUDIO PRO", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text(when (tab) { 1 -> "Escucha online"; 2 -> "Tu sonido, a tu manera"; else -> "Tu música. Tu espacio." }, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.size(46.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Headphones, null, tint = Accent)
                        }
                    }
                }

                if (tab == 0) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(
                                    Modifier.fillMaxWidth().height(190.dp)
                                        .background(Brush.linearGradient(listOf(Color(0xFF3B285D), Color(0xFF171B27))), RoundedCornerShape(18.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Album, null, tint = Accent, modifier = Modifier.size(88.dp))
                                }
                                Text("REPRODUCIENDO AHORA", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, modifier = Modifier.size(34.dp)) }
                                    FilledIconButton(onClick = onToggle, modifier = Modifier.size(62.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Accent)) {
                                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Bg, modifier = Modifier.size(34.dp))
                                    }
                                    IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, modifier = Modifier.size(34.dp)) }
                                }
                            }
                        }
                    }
                    item {
                        Button(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Elegir música del teléfono")
                        }
                        Text("Selecciona una canción o archivo de audio. Android te pedirá permiso para abrirlo.", color = Muted, fontSize = 12.sp)
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Letras de canciones", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(lyrics, color = Muted, fontSize = 13.sp)
                                OutlinedButton(onClick = { onLyrics(title) { lyrics = it } }) {
                                    Icon(Icons.Default.MusicNote, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buscar letras")
                                }
                            }
                        }
                    }
                } else if (tab == 1) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Añadir una fuente de audio", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text("Pega un enlace directo HTTPS a un archivo o flujo de audio compatible.", color = Muted, fontSize = 13.sp)
                                OutlinedTextField(value = streamTitle, onValueChange = { streamTitle = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = streamUrl, onValueChange = { streamUrl = it }, label = { Text("URL del audio") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Button(
                                    onClick = { if (streamUrl.startsWith("https://")) onPlayStream(streamUrl, streamTitle) },
                                    enabled = streamUrl.startsWith("https://"),
                                    modifier = Modifier.fillMaxWidth()
                                ) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Reproducir streaming") }
                            }
                        }
                    }
                    item { Text("Nota: no todos los sitios permiten reproducción externa. Usa emisoras y enlaces que autoricen este uso.", color = Muted, fontSize = 12.sp) }
                } else {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Ecualizador", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                Text("Activa el efecto de ecualización del dispositivo. La disponibilidad de bandas depende del hardware y del fabricante.", color = Muted, fontSize = 13.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Ecualizador activo", modifier = Modifier.weight(1f))
                                    Switch(checked = equalizerEnabled, onCheckedChange = {
                                        equalizerEnabled = it
                                        onEqualizer(it)
                                    })
                                }
                                listOf("Graves", "Medios", "Agudos").forEach { band ->
                                    Text(band, color = Muted, fontSize = 13.sp)
                                    LinearProgressIndicator(progress = { if (equalizerEnabled) 0.72f else 0.42f }, modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Color(0xFF303648))
                                }
                            }
                        }
                    }
                    item { Text("El control avanzado de bandas y presets se puede ampliar en una siguiente versión según el ecualizador compatible del teléfono.", color = Muted, fontSize = 12.sp) }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, tint = Accent, contentDescription = null)
                        Text("La reproducción continúa en segundo plano con controles multimedia del sistema.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
