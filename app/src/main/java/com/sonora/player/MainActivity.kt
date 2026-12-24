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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln

data class Track(val id: Long, val title: String, val artist: String, val album: String, val duration: Long, val uri: String, val folder: String, val artworkUri: String?)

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
            val dark = Color(0xFF08090D)
            var tracks by remember { mutableStateOf(emptyList<Track>()) }
            var current by remember { mutableIntStateOf(0) }
            var showNowPlaying by remember { mutableStateOf(false) }
            var playing by remember { mutableStateOf(false) }
            var tab by remember { mutableStateOf("Listen") }
            var query by remember { mutableStateOf("") }
            var downloadUrl by remember { mutableStateOf("") }
            var downloadName by remember { mutableStateOf("") }
            var downloadMessage by remember { mutableStateOf("") }
            var playlistUrl by remember { mutableStateOf("") }
            var eqOn by remember { mutableStateOf(true) }
            var bassLevel by remember { mutableFloatStateOf(0.55f) }
            var surround by remember { mutableFloatStateOf(0.35f) }
            var bands by remember { mutableStateOf(List(10) { 0f }) }
            var eqPreset by remember { mutableStateOf("Flat") }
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
                background = dark, surface = Color(0xFF171923), primary = Color(0xFFFF375F),
                secondary = Color(0xFFFF8FA3), onBackground = Color(0xFFF5F5F7), onSurface = Color(0xFFF5F5F7)
            )) {
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(76.dp).clip(RoundedCornerShape(26.dp)).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(26.dp))) {
                            val navArt = tracks.getOrNull(current)?.artworkUri
                            if (!navArt.isNullOrBlank()) AsyncImage(model = navArt, contentDescription = null, modifier = Modifier.fillMaxSize().blur(24.dp), contentScale = ContentScale.Crop)
                            Box(Modifier.fillMaxSize().background(Color(0xD9161720)))
                            NavigationBar(modifier = Modifier.fillMaxSize(), containerColor = Color.Transparent, contentColor = Color.White) {
                                listOf("Listen", "Library", "Folders", "Playlists", "Settings").forEach { item ->
                                    NavigationBarItem(selected = tab == item, onClick = { tab = item },
                                        icon = { Icon(when(item) { "Listen" -> Icons.Default.GraphicEq; "Library" -> Icons.Default.LibraryMusic; "Folders" -> Icons.Default.Folder; "Playlists" -> Icons.Default.QueueMusic; else -> Icons.Default.Tune }, null) },
                                        label = { Text(item, fontSize = 9.sp, maxLines = 1) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFFFF744D), indicatorColor = Color(0x55FF744D), unselectedIconColor = Color.Gray, unselectedTextColor = Color.Gray))
                                }
                            }
                        }
                    }
                ) { pad ->
                    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF25202A), Color(0xFF101116), Color(0xFF08090D)))).padding(pad).padding(horizontal = 18.dp)) {
                        Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("SONORA", color = Color(0xFFFF5577), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.5.sp)
                                Text(when(tab) { "Listen" -> "Listen now"; "Library" -> "Your library"; else -> tab }, fontSize = 29.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconButton(onClick = { tab = "Search"; query = "" }, modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)) {
                                    Icon(Icons.Default.Search, "Search music", tint = Color.White)
                                }
                                Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Default.Headphones, null, tint = Color(0xFFFF8B64)) }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                        when(tab) {
                            "Listen" -> {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column {
                                            Text("MADE FOR YOUR MOMENTS", color = Color(0xFFFF7892), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                                            Text("Your music", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Surface(color = Color.White.copy(alpha = 0.08f), shape = CircleShape, modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)) {
                                            Icon(Icons.Default.Headphones, null, Modifier.padding(11.dp), tint = Color(0xFFFF7892))
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Box(Modifier.fillMaxWidth().height(238.dp).clip(RoundedCornerShape(30.dp)).border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(30.dp))) {
                                        val heroArt = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri
                                        if (heroArt != null) AsyncImage(model = heroArt, contentDescription = "Featured album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        else Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF653849), Color(0xFF35324E), Color(0xFF151722)))))
                                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33101118), Color(0xDD090A10)))))
                                        Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                                            Text("SONORA • OFFLINE LISTENING", color = Color(0xFFFFB4C2), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                            Spacer(Modifier.height(8.dp))
                                            Text("Every track.\nYour own soundtrack.", fontSize = 29.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            Spacer(Modifier.height(14.dp))
                                            Surface(onClick = { if (tracks.isNotEmpty()) { current = 0; play(current, tracks); playCounts = libraryStore.recordPlay(tracks[0].id); playing = true; showNowPlaying = true } }, color = Color.White.copy(alpha = 0.18f), shape = RoundedCornerShape(30.dp), modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(30.dp))) {
                                                Row(Modifier.padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White)
                                                    Spacer(Modifier.width(5.dp))
                                                    Text("Play your music", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(24.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Recently added", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        Text("${tracks.size} songs", color = Color.Gray, fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 4.dp)) {
                                        items(tracks.take(12)) { track ->
                                            Column(Modifier.width(132.dp).clickable {
                                                current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true; showNowPlaying = true
                                            }) {
                                                Box(Modifier.size(132.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF583746), Color(0xFF252B40))))) {
                                                    if (!track.artworkUri.isNullOrBlank()) AsyncImage(model = track.artworkUri, contentDescription = track.album, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                                    else Icon(Icons.Default.Album, null, Modifier.align(Alignment.Center).size(48.dp), tint = Color.White.copy(alpha = 0.65f))
                                                }
                                                Spacer(Modifier.height(8.dp))
                                                Text(track.title, maxLines = 1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                                Text(track.artist, maxLines = 1, color = Color.Gray, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(24.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Most played", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        Text("TOP TRACKS", color = Color(0xFFFF7892), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    TrackList(tracks.sortedByDescending { playCounts[it.id] ?: 0 }.take(5), { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                    Spacer(Modifier.height(16.dp))
                                }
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
                            "Search" -> {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                    Button(
                                        onClick = {
                                            val target = query.ifBlank { "" }
                                            val url = "https://music.youtube.com/search?q=" + android.net.Uri.encode(target)
                                            startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28232D))
                                    ) {
                                        Icon(Icons.Default.OpenInNew, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Open in YouTube Music")
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Card(
                                        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(22.dp)),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xAA252630)),
                                        shape = RoundedCornerShape(22.dp)
                                    ) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("Import a playlist", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            Text("Paste a Spotify or YouTube Music playlist link to open it in its official app. Sonora can add tracks from audio files you own or are licensed to download.", color = Color.Gray, fontSize = 11.sp)
                                            OutlinedTextField(
                                                value = playlistUrl, onValueChange = { playlistUrl = it },
                                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                                placeholder = { Text("Paste playlist link") },
                                                leadingIcon = { Icon(Icons.Default.Link, null) },
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            Button(
                                                onClick = {
                                                    val parsed = runCatching { android.net.Uri.parse(playlistUrl.trim()) }.getOrNull()
                                                    val host = parsed?.host.orEmpty().lowercase()
                                                    if (parsed?.scheme in listOf("https", "http") && (host.contains("spotify.com") || host.contains("youtube.com") || host == "youtu.be")) {
                                                        startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, parsed))
                                                    } else downloadMessage = "Enter a valid Spotify or YouTube Music playlist link."
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF39313E))
                                            ) {
                                                Icon(Icons.Default.OpenInNew, null)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Open playlist")
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Card(
                                        modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(22.dp)),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xAA252630)),
                                        shape = RoundedCornerShape(22.dp)
                                    ) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Download, null, tint = Color(0xFFFF8B64))
                                                Spacer(Modifier.width(8.dp))
                                                Text("Download audio you can use", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text("Paste a direct audio-file URL from a source that permits downloading. Files are saved to your phone's Music folder. Protected Spotify and YouTube Music streams are not extracted.", color = Color.Gray, fontSize = 11.sp)
                                            OutlinedTextField(
                                                value = downloadUrl, onValueChange = { downloadUrl = it },
                                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                                placeholder = { Text("https://example.com/track.mp3") },
                                                leadingIcon = { Icon(Icons.Default.Link, null) },
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            OutlinedTextField(
                                                value = downloadName, onValueChange = { downloadName = it },
                                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                                placeholder = { Text("File name (optional)") },
                                                leadingIcon = { Icon(Icons.Default.MusicNote, null) },
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            Button(
                                                onClick = {
                                                    val result = AudioDownload.enqueue(this@MainActivity, downloadUrl, downloadName)
                                                    downloadMessage = result.fold(
                                                        onSuccess = { "Download queued. Check your Android download notification." },
                                                        onFailure = { it.message ?: "Could not queue this download." }
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5577))
                                            ) {
                                                Icon(Icons.Default.Download, null)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Save to Music folder")
                                            }
                                            if (downloadMessage.isNotBlank()) Text(downloadMessage, color = Color(0xFFFFB4C2), fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    OutlinedTextField(
                                        value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text("Artists, songs, albums") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } },
                                        singleLine = true, shape = RoundedCornerShape(24.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color.White.copy(alpha = 0.09f),
                                            unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                                            focusedBorderColor = Color.White.copy(alpha = 0.28f),
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.12f)
                                        )
                                    )
                                    Spacer(Modifier.height(22.dp))
                                    if (query.isBlank()) {
                                        Text("Browse your library", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(12.dp))
                                        val artists = tracks.map { it.artist }.filter { it.isNotBlank() && it != "Unknown artist" }.distinct().take(12)
                                        val albums = tracks.map { it.album }.filter { it.isNotBlank() }.distinct().take(12)
                                        Text("Artists", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(8.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(artists) { artist ->
                                                Column(Modifier.width(112.dp).clickable { query = artist }) {
                                                    Box(Modifier.size(112.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6B3855), Color(0xFF293B58)))), contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Default.Person, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(42.dp))
                                                    }
                                                    Spacer(Modifier.height(7.dp))
                                                    Text(artist, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        Text("Albums", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(8.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            items(albums) { album ->
                                                val albumTrack = tracks.firstOrNull { it.album == album }
                                                Column(Modifier.width(126.dp).clickable { query = album }) {
                                                    Box(Modifier.size(126.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color(0xFF624052), Color(0xFF26354A))))) {
                                                        if (!albumTrack?.artworkUri.isNullOrBlank()) AsyncImage(model = albumTrack?.artworkUri, contentDescription = album, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                                        else Icon(Icons.Default.Album, null, Modifier.align(Alignment.Center).size(42.dp), tint = Color.White)
                                                    }
                                                    Spacer(Modifier.height(7.dp))
                                                    Text(album, maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        Text("Recently added", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        TrackList(tracks.take(8), { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true; showNowPlaying = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                    } else {
                                        val results = tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) || it.folder.contains(query, true) }
                                        Text("${results.size} RESULTS", color = Color(0xFFFF9CAF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                                        Spacer(Modifier.height(8.dp))
                                        if (results.isEmpty()) Text("No matches found", color = Color.Gray, modifier = Modifier.padding(vertical = 28.dp))
                                        else TrackList(results, { track -> current = tracks.indexOf(track); play(current, tracks); playCounts = libraryStore.recordPlay(track.id); playing = true; showNowPlaying = true }, favorites, onToggleFavorite = { favorites = libraryStore.toggleFavorite(it.id) })
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                            }
                            "Settings" -> {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                Text("Audio experience", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                Card(modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)), colors = CardDefaults.cardColors(containerColor = Color(0xAA252630)), shape = RoundedCornerShape(24.dp)) {
                                    Column(Modifier.padding(18.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { Text("10-band equalizer", fontWeight = FontWeight.SemiBold); Switch(eqOn, { eqOn = it; applyEq(bands, bassLevel, surround, eqOn) }) }
                                        Text("Shape your sound from 31 Hz to 16 kHz", color = Color.Gray, fontSize = 12.sp)
                                        Spacer(Modifier.height(10.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            items(listOf("Flat", "Bass", "Vocal", "Acoustic", "Treble")) { preset ->
                                                FilterChip(
                                                    selected = eqPreset == preset,
                                                    onClick = {
                                                        eqPreset = preset
                                                        bands = when (preset) {
                                                            "Bass" -> listOf(0.85f, 0.75f, 0.55f, 0.25f, 0f, -0.05f, 0.05f, 0.1f, 0.15f, 0.2f)
                                                            "Vocal" -> listOf(-0.15f, -0.1f, 0.05f, 0.25f, 0.45f, 0.5f, 0.35f, 0.15f, 0.05f, 0f)
                                                            "Acoustic" -> listOf(0.2f, 0.15f, 0.05f, 0.15f, 0.25f, 0.2f, 0.25f, 0.3f, 0.2f, 0.15f)
                                                            "Treble" -> listOf(-0.2f, -0.1f, 0f, 0.05f, 0.1f, 0.15f, 0.25f, 0.45f, 0.55f, 0.5f)
                                                            else -> List(10) { 0f }
                                                        }
                                                        applyEq(bands, bassLevel, surround, eqOn)
                                                    },
                                                    label = { Text(preset) }
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        val labels = listOf("31","62","125","250","500","1k","2k","4k","8k","16k")
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            for (rowIndex in 0..1) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    for (columnIndex in 0..4) {
                                                        val bandIndex = rowIndex * 5 + columnIndex
                                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(labels[bandIndex], fontSize = 10.sp, color = Color.Gray)
                                                            Slider(
                                                                value = bands[bandIndex],
                                                                onValueChange = { v -> bands = bands.toMutableList().also { it[bandIndex] = v }; applyEq(bands, bassLevel, surround, eqOn) },
                                                                valueRange = -1f..1f,
                                                                modifier = Modifier.fillMaxWidth(),
                                                                colors = SliderDefaults.colors(thumbColor = Color(0xFFFF7952), activeTrackColor = Color(0xFFFF7952))
                                                            )
                                                        }
                                                    }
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
                        }
                        }

                        if (tracks.isNotEmpty()) MiniPlayer(tracks.getOrNull(current), playing, { if (playing) { player?.pause(); playing = false } else { if (player?.mediaItemCount == 0) play(current, tracks); player?.play(); playing = true } }, { current = (current + 1) % tracks.size; play(current, tracks); playing = true }, position, player?.duration ?: 0L, { target -> player?.seekTo(target) }, { showNowPlaying = true })
                        if (showNowPlaying && tracks.isNotEmpty()) {
                            Dialog(onDismissRequest = { showNowPlaying = false }) {
                                Surface(Modifier.fillMaxWidth().fillMaxHeight(0.92f).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(30.dp)), shape = RoundedCornerShape(30.dp), color = Color(0xFF171820)) {
                                    NowPlayingSheet(
                                        track = tracks.getOrNull(current), tracks = tracks, playing = playing,
                                        position = position, duration = player?.duration ?: 0L,
                                        onToggle = { if (playing) { player?.pause(); playing = false } else { if (player?.mediaItemCount == 0) play(current, tracks); player?.play(); playing = true } },
                                        onNext = { current = (current + 1) % tracks.size; play(current, tracks); playing = true },
                                        onSeek = { player?.seekTo(it) },
                                        onSelect = { selected -> current = tracks.indexOf(selected).coerceAtLeast(0); play(current, tracks); playCounts = libraryStore.recordPlay(selected.id); playing = true }
                                    )
                                }
                            }
                        }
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
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.ALBUM_ID)
        contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID); val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST); val album = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM); val duration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION); val data = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA); val albumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            while (c.moveToNext()) { val songId = c.getLong(id); val uri = android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
                val path = c.getString(data).orEmpty(); val folder = path.substringBeforeLast("/", "Music").substringAfterLast("/").ifBlank { "Music" }
                val artUri = "content://media/external/audio/albumart/" + c.getLong(albumId)
                list.add(Track(songId, c.getString(title) ?: "Unknown", c.getString(artist) ?: "Unknown artist", c.getString(album) ?: "", c.getLong(duration), uri.toString(), folder, artUri)) }
        }
        return list
    }

    private fun play(index: Int, tracks: List<Track>) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        val queue = tracks.map { item ->
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.artist)
                .setAlbumTitle(item.album)
            item.artworkUri?.let { metadataBuilder.setArtworkUri(android.net.Uri.parse(it)) }
            val metadata = metadataBuilder.build()
            MediaItem.Builder().setUri(item.uri).setMediaMetadata(metadata).build()
        }
        player?.setMediaItems(queue, index, 0L)
        player?.prepare()
        player?.play()
    }

    private fun applyEq(bands: List<Float>, bassLevel: Float, surround: Float, enabled: Boolean) {
        PlaybackService.instance?.applyAudioEffects(bands, bassLevel, surround, enabled)
    }

    override fun onDestroy() { equalizer?.release(); bass?.release(); virtualizer?.release(); super.onDestroy() }
}

@Composable
private fun TrackList(tracks: List<Track>, onPlay: (Track) -> Unit, favoriteIds: Set<Long> = emptySet(), onToggleFavorite: (Track) -> Unit = {}, onAddToPlaylist: ((Track) -> Unit)? = null) {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 310.dp)) {
        items(tracks) { track ->
            Row(Modifier.fillMaxWidth().clickable { onPlay(track) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!track.artworkUri.isNullOrBlank()) {
                    AsyncImage(model = track.artworkUri, contentDescription = null, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                } else {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF56352F), Color(0xFF252A3A)))), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Color(0xFFFFA17D)) }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(track.title, maxLines = 1, fontWeight = FontWeight.SemiBold); Text(track.artist, maxLines = 1, color = Color.Gray, fontSize = 12.sp) }
                Text(formatTime(track.duration), color = Color.Gray, fontSize = 11.sp)
                IconButton(onClick = { onToggleFavorite(track) }, modifier = Modifier.size(34.dp)) { Icon(if (track.id in favoriteIds) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (track.id in favoriteIds) Color(0xFFFF7952) else Color.Gray, modifier = Modifier.size(18.dp)) }
                if (onAddToPlaylist != null) IconButton(onClick = { onAddToPlaylist(track) }, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.Add, "Add to playlist", tint = Color(0xFFFFA17D), modifier = Modifier.size(18.dp)) }
            }
        }
    }
}
@Composable
private fun MiniPlayer(track: Track?, playing: Boolean, toggle: () -> Unit, next: () -> Unit, position: Long, duration: Long, seek: (Long) -> Unit, open: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(22.dp))) {
        if (!track?.artworkUri.isNullOrBlank()) AsyncImage(model = track?.artworkUri, contentDescription = null, modifier = Modifier.fillMaxWidth().height(108.dp).blur(26.dp), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color(0xD9161720)))
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable { open() }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF75483D), Color(0xFF292E43)))), contentAlignment = Alignment.Center) {
                    if (!track?.artworkUri.isNullOrBlank()) AsyncImage(model = track?.artworkUri, contentDescription = "Current album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon(Icons.Default.Album, null, tint = Color(0xFFFFA17D))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) { Text(track?.title ?: "Choose a song", maxLines = 1, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(track?.artist ?: "Your offline library", color = Color.Gray, fontSize = 11.sp) }
            }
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
}
private fun formatTime(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)


@Composable
private fun NowPlayingSheet(
    track: Track?,
    tracks: List<Track>,
    playing: Boolean,
    position: Long,
    duration: Long,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onSelect: (Track) -> Unit
) {
    var showQueue by remember { mutableStateOf(false) }
    var lyrics by remember(track?.id) { mutableStateOf<String?>(null) }
    var lyricsLoading by remember(track?.id) { mutableStateOf(false) }
    var showLyrics by remember(track?.id) { mutableStateOf(false) }
    LaunchedEffect(track?.id) {
        if (track != null) {
            lyricsLoading = true
            lyrics = LyricsRepository.fetch(track)
            lyricsLoading = false
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF090A10))) {
        if (!track?.artworkUri.isNullOrBlank()) {
            AsyncImage(model = track?.artworkUri, contentDescription = null, modifier = Modifier.fillMaxWidth().height(440.dp), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxWidth().height(440.dp).background(Brush.linearGradient(listOf(Color(0xFF653849), Color(0xFF34324A), Color(0xFF11131C)))))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x55101016), Color(0xCC090A10), Color(0xFF090A10)))))
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("NOW PLAYING", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                IconButton(onClick = { showQueue = !showQueue }) { Icon(Icons.Default.QueueMusic, "Show queue", tint = Color.White) }
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.05f))) {
                if (!track?.artworkUri.isNullOrBlank()) AsyncImage(model = track?.artworkUri, contentDescription = "Album artwork", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Album, null, Modifier.size(104.dp), tint = Color(0xFFFFB4C2))
                    Text("SONORA", color = Color.White.copy(alpha = 0.7f), letterSpacing = 5.sp, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(track?.title ?: "Choose a song", fontSize = 25.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = Color.White)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(track?.artist ?: "Your offline library", color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1)
                Icon(Icons.Default.FavoriteBorder, "Favorite", tint = Color(0xFFFF8FA3))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(Icons.Default.Lyrics, null, tint = Color(0xFFFF9CAF))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showLyrics) "Hide lyrics" else "Lyrics")
                }
                if (lyricsLoading) {
                    Text("Finding lyrics…", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
            if (showLyrics) {
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp),
                    color = Color.White.copy(alpha = 0.07f),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        lyrics ?: if (lyricsLoading) "Searching online lyrics…" else "Lyrics not found for this track.",
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        lineHeight = 21.sp
                    )
                }
            }
            Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f, onValueChange = { onSeek(it.toLong()) }, valueRange = 0f..duration.coerceAtLeast(1L).toFloat(), colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.25f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position), color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                Text(formatTime(duration), color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shuffle, "Shuffle", tint = Color.White.copy(alpha = 0.7f))
                IconButton(onClick = onToggle, modifier = Modifier.size(68.dp).clip(CircleShape).background(Color.White)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color(0xFF11121A), modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                Icon(Icons.Default.Repeat, "Repeat", tint = Color.White.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(12.dp))
            if (showQueue) {
                Text("UP NEXT · ${tracks.size} TRACKS", color = Color(0xFFFF9CAF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 190.dp)) {
                    items(tracks) { item ->
                        Row(Modifier.fillMaxWidth().clickable { onSelect(item) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!item.artworkUri.isNullOrBlank()) AsyncImage(model = item.artworkUri, contentDescription = null, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(item.title, maxLines = 1, fontSize = 12.sp, color = if (item.id == track?.id) Color(0xFFFF9CAF) else Color.White)
                                Text(item.artist, maxLines = 1, fontSize = 10.sp, color = Color.Gray)
                            }
                            Text(formatTime(item.duration), fontSize = 10.sp, color = Color.Gray)
                        }
                    }
                }
            } else {
                Text("UP NEXT · ${tracks.size} TRACKS", color = Color.White.copy(alpha = 0.48f), fontSize = 9.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { showQueue = true }.padding(8.dp))
            }
        }
    }
}
