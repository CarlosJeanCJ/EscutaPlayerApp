package com.carlos_jean.escutaplayerapp

import android.net.Uri
import androidx.compose.runtime.*
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.delay

@Stable
class PlayerUi {
    var hasMedia by mutableStateOf(false)
    var mediaId by mutableStateOf<String?>(null)
    var songUri by mutableStateOf<Uri?>(null)
    var title by mutableStateOf("Nada tocando")
    var artist by mutableStateOf("")
    var isPlaying by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)

    val progress: Float
        get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
}

@Composable
fun rememberPlayerUi(player: MediaController?): PlayerUi {
    val ui = remember { PlayerUi() }

    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        fun sync() {
            val item = player.currentMediaItem
            ui.hasMedia = item != null
            ui.mediaId = item?.mediaId
            ui.songUri = item?.localConfiguration?.uri
            ui.title = player.mediaMetadata.title?.toString() ?: "Nada tocando"
            ui.artist = player.mediaMetadata.artist?.toString() ?: ""
            ui.isPlaying = player.isPlaying
            ui.shuffle = player.shuffleModeEnabled
            ui.repeat = player.repeatMode
            ui.duration = player.duration.coerceAtLeast(0L)
        }
        val listener = object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) = sync()
        }
        player.addListener(listener)
        sync()
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, ui.isPlaying) {
        if (player == null) return@LaunchedEffect
        ui.position = player.currentPosition
        while (ui.isPlaying) {
            delay(500)
            ui.position = player.currentPosition
        }
    }
    return ui
}