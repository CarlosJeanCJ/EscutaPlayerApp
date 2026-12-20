package com.carlos_jean.escutaplayerapp

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val albumId: Long,
    val uri: Uri
)

private val ALBUM_ART_BASE: Uri = Uri.parse("content://media/external/audio/albumart")

fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(ContentUris.withAppendedId(ALBUM_ART_BASE, albumId)) // capa na notificação
            .build()
    )
    .build()

private fun escapeLike(s: String) =
    s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** folder: null ou "" = tudo | "Music/Rock/" = só essa pasta (e subpastas) */
fun loadSongs(context: Context, folder: String?): List<Song> {
    val songs = mutableListOf<Song>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM_ID
    )

    var selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val args = mutableListOf<String>()
    if (!folder.isNullOrEmpty()) {
        if (Build.VERSION.SDK_INT >= 29) {
            selection += " AND ${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ? ESCAPE '\\'"
            args += escapeLike(folder) + "%"
        } else {
            @Suppress("DEPRECATION")
            val root = Environment.getExternalStorageDirectory().absolutePath
            selection += " AND ${MediaStore.Audio.Media.DATA} LIKE ? ESCAPE '\\'"
            args += escapeLike("$root/$folder") + "%"
        }
    }
    val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

    context.contentResolver.query(collection, projection, selection, args.toTypedArray(), sortOrder)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        while (c.moveToNext()) {
            val id = c.getLong(idCol)
            val artist = c.getString(artistCol)
            songs += Song(
                id = id,
                title = c.getString(titleCol) ?: "Sem título",
                artist = if (artist.isNullOrBlank() || artist == "<unknown>") "Artista desconhecido" else artist,
                albumId = c.getLong(albumCol),
                uri = ContentUris.withAppendedId(collection, id)
            )
        }
    }
    return songs
}

/** Converte a pasta escolhida no seletor ("primary:Music/Rock") em "Music/Rock/". Null se não for o armazenamento interno. */
fun treeUriToFolder(uri: Uri): String? {
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val parts = docId.split(":", limit = 2)
    if (parts[0] != "primary") return null
    val path = parts.getOrElse(1) { "" }.trim('/')
    return if (path.isEmpty()) "" else "$path/"
}

fun folderLabel(folder: String?): String =
    if (folder.isNullOrEmpty()) "Todo o celular" else folder.trimEnd('/')