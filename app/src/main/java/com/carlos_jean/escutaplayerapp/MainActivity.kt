package com.carlos_jean.escutaplayerapp

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.carlos_jean.escutaplayerapp.ui.theme.EscutaPlayerAppTheme
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controllerState = mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EscutaPlayerAppTheme {
                Surface(Modifier.fillMaxSize()) {
                    PlayerApp(controllerState.value)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            { controllerState.value = future.get() },
            ContextCompat.getMainExecutor(this)
        )
    }

    override fun onStop() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerState.value = null
        super.onStop()
    }
}

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun hasAudioPermission(context: Context): Boolean {
    val perm = if (Build.VERSION.SDK_INT >= 33)
        Manifest.permission.READ_MEDIA_AUDIO
    else
        Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun PlayerApp(player: MediaController?) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPermission = hasAudioPermission(context) }

    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(requiredPermissions())
    }

    if (hasPermission) {
        MusicScreen(player)
    } else {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Preciso de acesso às músicas do celular para listá-las.")
            Spacer(Modifier.height(16.dp))
            Button(onClick = { launcher.launch(requiredPermissions()) }) { Text("Permitir") }
        }
    }
}

@Composable
fun MusicScreen(player: MediaController?) {
    val context = LocalContext.current
    val store = remember { PlaylistStore(context) }
    val settings = remember { AppSettings(context) }
    val ui = rememberPlayerUi(player)

    var folder by remember { mutableStateOf(settings.folder) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var playlists by remember { mutableStateOf(store.all()) }
    var tab by remember { mutableIntStateOf(0) }
    var openPlaylist by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var songToAdd by remember { mutableStateOf<Song?>(null) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var showFull by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val f = treeUriToFolder(uri)
            if (f == null) {
                Toast.makeText(context, "Escolha uma pasta do armazenamento interno", Toast.LENGTH_LONG).show()
            } else {
                settings.folder = f
                folder = f
            }
        }
    }

    LaunchedEffect(folder) {
        songs = withContext(Dispatchers.IO) { loadSongs(context, folder) }
    }

    fun playList(list: List<Song>, index: Int) {
        val p = player ?: return
        p.setMediaItems(list.map { it.toMediaItem() }, index, 0L)
        p.prepare()
        p.play()
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                Column(Modifier.navigationBarsPadding()) {
                    MiniPlayer(ui, player, onClick = { showFull = true })
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sua Biblioteca",
                        Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = { folderPicker.launch(null) }) {
                        Icon(Icons.Rounded.FolderOpen, "Escolher pasta")
                    }
                }

                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Músicas", "Playlists").forEachIndexed { i, label ->
                        FilterChip(
                            selected = tab == i,
                            onClick = { tab = i },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                if (tab == 0) {
                    val filtered = if (query.isBlank()) songs else songs.filter {
                        it.title.contains(query, ignoreCase = true) ||
                                it.artist.contains(query, ignoreCase = true)
                    }
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar música ou artista") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Text(
                        "${folderLabel(folder)} · ${songs.size} músicas · segure para adicionar a uma playlist",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    if (songs.isEmpty()) {
                        Text(
                            "Nenhuma música encontrada. Toque na pasta no topo para escolher outra. " +
                                    "Arquivos novos podem demorar para o Android indexar.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    SongList(
                        songs = filtered,
                        currentId = ui.mediaId,
                        onClick = { i -> playList(filtered, i) },
                        onLongClick = { songToAdd = it }
                    )
                } else {
                    val open = openPlaylist
                    if (open == null) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(onClick = { showNewPlaylist = true }) { Text("+ Nova playlist") }
                        }
                        if (playlists.isEmpty()) {
                            Text(
                                "Nenhuma playlist ainda.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        val byId = songs.associateBy { it.id }
                        LazyColumn {
                            items(playlists.keys.toList()) { name ->
                                val ids = playlists[name].orEmpty()
                                val first = ids.firstNotNullOfOrNull { byId[it] }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { openPlaylist = name }
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Cover(first?.uri, Modifier.size(56.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        Text(
                                            "Playlist · ${ids.size} músicas",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    IconButton(onClick = {
                                        store.delete(name)
                                        playlists = store.all()
                                    }) { Icon(Icons.Rounded.Delete, "Apagar playlist") }
                                }
                            }
                        }
                    } else {
                        val byId = songs.associateBy { it.id }
                        val list = playlists[open].orEmpty().mapNotNull { byId[it] }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { openPlaylist = null }) { Text("← Voltar") }
                            Text(
                                open,
                                Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { if (list.isNotEmpty()) playList(list, 0) }) {
                                Text("▶ Tocar tudo")
                            }
                        }
                        Text(
                            "Segure uma música para removê-la da playlist",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        SongList(
                            songs = list,
                            currentId = ui.mediaId,
                            onClick = { i -> playList(list, i) },
                            onLongClick = { s ->
                                store.removeSong(open, s.id)
                                playlists = store.all()
                            }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showFull,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            FullPlayer(ui, player, onClose = { showFull = false })
        }
    }

    if (showNewPlaylist) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewPlaylist = false },
            title = { Text("Nova playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Nome") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        store.create(name.trim())
                        playlists = store.all()
                    }
                    showNewPlaylist = false
                }) { Text("Criar") }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylist = false }) { Text("Cancelar") }
            }
        )
    }

    songToAdd?.let { song ->
        AlertDialog(
            onDismissRequest = { songToAdd = null },
            title = { Text("Adicionar a qual playlist?") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Crie uma playlist primeiro, na aba Playlists.")
                } else {
                    Column {
                        playlists.keys.forEach { n ->
                            TextButton(onClick = {
                                store.addSong(n, song.id)
                                playlists = store.all()
                                songToAdd = null
                            }) { Text(n) }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { songToAdd = null }) { Text("Fechar") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongList(
    songs: List<Song>,
    currentId: String?,
    onClick: (Int) -> Unit,
    onLongClick: (Song) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            val current = song.id.toString() == currentId
            Row(
                Modifier.fillMaxWidth()
                    .combinedClickable(
                        onClick = { onClick(index) },
                        onLongClick = { onLongClick(song) }
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cover(song.uri, Modifier.size(52.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        song.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        song.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}