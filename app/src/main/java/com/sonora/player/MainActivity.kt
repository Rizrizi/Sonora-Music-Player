package com.sonora.player

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln

data class Track(val id: Long, val title: String, val artist: String, val album: String, val duration: Long, val uri: String, val folder: String)

class MainActivity : ComponentActivity() {
    private var player: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private val libraryStore by lazy { LibraryStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = Color(0xFF090A0F)
            var tracks by remember { mutableStateOf(emptyList<Track>()) }
            var current by remember { mutableIntStateOf(0) }
            var playing by remember { mutableStateOf(false) }
            var tab by remember { mutableStateOf("Listen") }
            var query by remember { mutableStateOf("") }
            var eqOn by remember { mutableStateOf(true) }
            var bassLevel by remember { mutableFloatStateOf(0.55f) }
            var surround by remember { mutableFloatStateOf(0.35f) }
            var bands by remember { mutableStateOf(List(10) { 0f }) }
            var position by remember { mutableLongStateOf(0L) }
            var favorites by remember { mutableStateOf(libraryStore.favorites()) }
            var playCounts by remember { mutableStateOf(libraryStore.playCounts()) }
            var playlists by remember { mutableStateOf(libraryStore.playlists()) }
            var selectedPlaylist by remember { mutableStateOf("") }
            var playlistName by remember { mutableStateOf("") }
            var libraryFilter by remember { mutableStateOf("Songs") }
            val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) tracks = loadTracks()
            }
            LaunchedEffect(Unit) {
                if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) tracks = loadTracks()
                else launcher.launch(permission)
            }
            LaunchedEffect(playing, current) {
                while (playing) {
                    position = player?.currentPosition ?: 0L
                    delay(500)
                }
            }
            MaterialTheme(colorScheme = darkColorScheme(
                background = dark, surface = Color(0xFF151720), primary = Color(0xFFFF6A3D),
                secondary = Color(0xFFFFB36B), onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7)
            )) {
                Scaffold(
                    containerColor = dark,
                    bottomBar = {
                        NavigationBar(containerColor = Color(0xFF11131A), contentColor = Color.White) {
                            listOf("Listen", "Library", "Folders", "Playlists", "Settings").forEach { item ->
                                NavigationBarItem(selected = tab == item, onClick = { tab = item },
                                    icon = { Icon(when(item) { "Listen" -> Icons.Default.GraphicEq; "Library" -> Icons.Default.LibraryMusic; "Folders" -> Icons.Default.Folder; "Playlists" -> Icons.Default.QueueMusic; else -> Icons.Default.Tune }, null) },
                                    label = { Text(item, fontSize = 10.sp) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFFFF744D), indicatorColor = Color(0xFF33221F), unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray))
                            }
                        }
                    }
                ) { pad ->
                    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
                        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("SONORA", color = Color(0xFFFF7952), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                                Text(when(tab) { "Listen" -> "Good evening"; "Library" -> "Your library"; else -> tab }, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF20232D)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Headphones, null, tint = Color(0xFFFF8B64)) }
                        }
                        Spacer(Modifier.height(18.dp))
                        when(tab) {
                            "Listen" -> {
                                Text("YOUR SOUND. YOUR WAY.", color = Color.Gray, fontSize = 10.sp, letterSpacing = 2.sp)
                                Spacer(Modifier.height(12.dp))
                                Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF693A32), Color(0xFF272B40), Color(0xFF171923))))) {
                                    Column(Modifier.align(Alignment.CenterStart).padding(22.dp)) {
                                        Text("OFFLINE, UNLIMITED", color = Color(0xFFFFB18E), fontSize = 10.sp, letterSpacing = 2.sp)
                                        Text("Feel every\nfrequency.", fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                                        Text("Your music, beautifully played.", color = Color.LightGray, fontSize = 12.sp)
                                    }
                                    Icon(Icons.Default.GraphicEq, null, Modifier.align(Alignment.BottomEnd).padding(22.dp).size(76.dp), tint = Color(0xFFFF906C))
                                }
                                Spacer(Modifier.height(20.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Most played", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    Text("${tracks.size} songs", color = Color.Gray, fontSize = 12.sp)
                                }
                                TrackList(tracks.sortedByDescending { playCounts[it.id] ?: 0 }.take(5), { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                            }
                            "Library", "Folders", "Playlists" -> {
                                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search your music") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
                                Spacer(Modifier.height(12.dp))
                                if (tab == "Folders") {
                                    if (query.isBlank()) tracks.groupBy { it.folder }.toSortedMap().forEach { (folder, songs) ->
                                        Row(Modifier.fillMaxWidth().clickable { query = folder }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Folder, null, tint = Color(0xFFFF8B64)); Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(folder, fontWeight = FontWeight.SemiBold); Text("${songs.size} tracks", color = Color.Gray, fontSize = 11.sp) }
                                            Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
                                        }
                                    }
                                    if (query.isNotBlank()) TrackList(tracks.filter { it.folder.contains(query, true) }, { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                } else if (tab == "Playlists") {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(playlistName, { playlistName = it }, Modifier.weight(1f), placeholder = { Text("New playlist name") }, singleLine = true)
                                        IconButton(onClick = { if (playlistName.isNotBlank()) { playlists = libraryStore.createPlaylist(playlistName); selectedPlaylist = playlistName.trim(); playlistName = "" } }) { Icon(Icons.Default.AddCircle, "Create playlist", tint = Color(0xFFFF8B64)) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { playlists.keys.forEach { name -> FilterChip(selected = selectedPlaylist == name, onClick = { selectedPlaylist = name }, label = { Text(name) }) } }
                                    val playlistTracks = tracks.filter { it.id in playlists[selectedPlaylist].orEmpty() }
                                    if (selectedPlaylist.isNotBlank()) Text("Tap + on a song to add it to $selectedPlaylist", color = Color.Gray, fontSize = 11.sp)
                                    TrackList(playlistTracks, { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                    Text("Add songs", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                                    TrackList(tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) }, { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) }, onAddToPlaylist = { if (selectedPlaylist.isNotBlank()) playlists = libraryStore.addToPlaylist(selectedPlaylist, it.id) })
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Songs", "Top trends", "Favorites").forEach { chip -> FilterChip(selected = libraryFilter == chip, onClick = { libraryFilter = chip }, label = { Text(chip) }) }
                                    }
                                    val filtered = when (libraryFilter) { "Top trends" -> tracks.sortedByDescending { playCounts[it.id] ?: 0 }; "Favorites" -> tracks.filter { it.id in favorites }; else -> tracks }
                                    TrackList(filtered.filter { it.title.contains(query, true) || it.artist.contains(query, true) }, { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                }
                            }
                            "Settings" -> {
                                Text("Audio experience", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171A24)), shape = RoundedCornerShape(22.dp)) {
                                    Column(Modifier.padding(18.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { Text("10-band equalizer", fontWeight = FontWeight.SemiBold); Switch(eqOn, { eqOn = it; applyEq(bands, bassLevel, surround, eqOn) }) }
                                        Text("Shape your sound from 31 Hz to 16 kHz", color = Color.Gray, fontSize = 12.sp)
                                        Spacer(Modifier.height(14.dp))
                                        val labels = listOf("31","62","125","250","500","1k","2k","4k","8k","16k")
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            bands.forEachIndexed { i, value ->
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                                    Slider(value, { v -> bands = bands.toMutableList().also { it[i] = v }; applyEq(bands, bassLevel, surround, eqOn) }, modifier = Modifier.height(150.dp).width(30.dp), valueRange = -1f..1f)
                                                    Text(labels[i], fontSize = 8.sp, color = Color.Gray)
                                                }
                                            }
                                        }
                                        Text("Bass enhancement", fontWeight = FontWeight.SemiBold)
                                        Slider(bassLevel, { bassLevel = it; applyEq(bands, bassLevel, surround, eqOn) })
                                        Text("3D spatial effect", fontWeight = FontWeight.SemiBold)
                                        Slider(surround, { surround = it; applyEq(bands, bassLevel, surround, eqOn) })
                                        Text("Effects are device-dependent. Licensed Dolby Atmos is not included.", color = Color.Gray, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (tracks.isNotEmpty()) MiniPlayer(tracks.getOrNull(current), playing, { if (playing) { player?.pause(); playing = false } else { if (player?.mediaItemCount == 0) play(current, tracks); player?.play(); playing = true } }, { current = (current + 1) % tracks.size; play(current, tracks); playing = true }, position, player?.duration ?: 0L, { target -> player?.seekTo(target) })
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try { player = future.get() } catch (_: Exception) { }
        }, androidx.core.content.ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        player = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    private fun loadTracks(): List<Track> {
        val list = mutableListOf<Track>()
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA)
        contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID); val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST); val album = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM); val duration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION); val data = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            while (c.moveToNext()) { val songId = c.getLong(id); val uri = android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
                val path = c.getString(data).orEmpty(); val folder = path.substringBeforeLast("/", "Music").substringAfterLast("/").ifBlank { "Music" }
                list.add(Track(songId, c.getString(title) ?: "Unknown", c.getString(artist) ?: "Unknown artist", c.getString(album) ?: "", c.getLong(duration), uri.toString(), folder)) }
        }
        return list
    }

    private fun play(index: Int, tracks: List<Track>) {
        val item = tracks.getOrNull(index) ?: return
        player?.setMediaItem(MediaItem.fromUri(item.uri)); player?.prepare(); player?.play()
        val session = 0
        try {
            equalizer?.release(); bass?.release(); virtualizer?.release()
            equalizer = Equalizer(0, session).apply { enabled = true }
            bass = BassBoost(0, session).apply { setStrength(650.toShort()); enabled = true }
            virtualizer = Virtualizer(0, session).apply { setStrength(400.toShort()); enabled = true }
        } catch (_: Exception) {}
    }

    private fun applyEq(bands: List<Float>, bassLevel: Float, surround: Float, enabled: Boolean) {
        try {
            equalizer?.let { eq ->
                eq.enabled = enabled
                val range = eq.bandLevelRange
                val uiFrequencies = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
                for (band in 0 until eq.numberOfBands.toInt()) {
                    val centerHz = (eq.getCenterFreq(band.toShort()) / 1000f).coerceAtLeast(1f)
                    val uiIndex = uiFrequencies.indices.minByOrNull { abs(ln(uiFrequencies[it] / centerHz)) } ?: continue
                    val normalized = bands.getOrElse(uiIndex) { 0f }.coerceIn(-1f, 1f)
                    val level = if (normalized < 0f) normalized * -range[0] else normalized * range[1]
                    eq.setBandLevel(band.toShort(), level.toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                }
            }
            bass?.let { it.setStrength((bassLevel * 1000).toInt().coerceIn(0, 1000).toShort()); it.enabled = enabled }
            virtualizer?.let { it.setStrength((surround * 1000).toInt().coerceIn(0, 1000).toShort()); it.enabled = enabled }
        } catch (_: Exception) {}
    }

    override fun onDestroy() { equalizer?.release(); bass?.release(); virtualizer?.release(); super.onDestroy() }
}

@Composable
private fun TrackList(tracks: List<Track>, onPlay: (Track) -> Unit, favoriteIds: Set<Long> = emptySet(), onToggleFavorite: (Track) -> Unit = {}, onAddToPlaylist: ((Track) -> Unit)? = null) {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 310.dp)) {
        items(tracks) { track ->
            Row(Modifier.fillMaxWidth().clickable { onPlay(track) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF56352F), Color(0xFF252A3A)))), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Color(0xFFFFA17D)) }
                Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(track.title, maxLines = 1, fontWeight = FontWeight.SemiBold); Text(track.artist, maxLines = 1, color = Color.Gray, fontSize = 12.sp) }
                Text(formatTime(track.duration), color = Color.Gray, fontSize = 11.sp)
                IconButton(onClick = { onToggleFavorite(track) }, modifier = Modifier.size(34.dp)) { Icon(if (track.id in favoriteIds) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (track.id in favoriteIds) Color(0xFFFF7952) else Color.Gray, modifier = Modifier.size(18.dp)) }
                if (onAddToPlaylist != null) IconButton(onClick = { onAddToPlaylist(track) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.Add, "Add to playlist", tint = Color(0xFFFFA17D), modifier = Modifier.size(18.dp)) }
            }
        }
    }
}
@Composable
private fun MiniPlayer(track: Track?, playing: Boolean, toggle: () -> Unit, next: () -> Unit, position: Long, duration: Long, seek: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(Color(0xFF1B1E28)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF56352F)), contentAlignment = Alignment.Center) { Icon(Icons.Default.Album, null, tint = Color(0xFFFFA17D)) }
            Column(Modifier.weight(1f).padding(start = 10.dp)) { Text(track?.title ?: "Choose a song", maxLines = 1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(track?.artist ?: "Your offline library", color = Color.Gray, fontSize = 11.sp) }
            IconButton(onClick = toggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White) }
            IconButton(onClick = next) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
        }
        Slider(
            value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
            onValueChange = { seek(it.toLong()) },
            valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.fillMaxWidth().height(24.dp),
            colors = SliderDefaults.colors(thumbColor = Color(0xFFFF7952), activeTrackColor = Color(0xFFFF7952), inactiveTrackColor = Color(0xFF393C46))
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), color = Color.Gray, fontSize = 9.sp)
            Text(formatTime(duration), color = Color.Gray, fontSize = 9.sp)
        }
    }
}
private fun formatTime(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)
