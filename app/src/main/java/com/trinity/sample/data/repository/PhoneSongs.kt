package com.trinity.sample.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Something the user can listen to and add. [wave] is its shape when that is known before listening. */
data class Song(
    val id: String, val title: String, val artist: String, val durationMs: Long, val source: SoundSource, val wave: List<Float> = emptyList()
)

/** The music on the phone. */
object PhoneSongs {
    private const val SHORTEST_MS = 1000L

    /** Asked for only when the user wants to see the list. */
    val permission: String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    fun isAllowed(context: Context): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Newest first, without ringtones and alarms. */
    suspend fun list(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val table = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION)
        val wanted = "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND ${MediaStore.Audio.Media.IS_ALARM} = 0"
        val songs = mutableListOf<Song>()
        runCatching {
            context.contentResolver.query(table, columns, wanted, null, "${MediaStore.Audio.Media.DATE_ADDED} DESC")?.use { rows ->
                while (rows.moveToNext()) {
                    val length = rows.getLong(3)
                    if (length < SHORTEST_MS) continue
                    val id = rows.getLong(0)
                    // Android writes <unknown> for a file that does not name its artist.
                    val artist = rows.getString(2)?.takeUnless { it.startsWith("<") }.orEmpty()
                    songs += Song("phone_$id", rows.getString(1).orEmpty(), artist, length, SoundSource.OnPhone(ContentUris.withAppendedId(table, id)))
                }
            }
        }
        songs
    }

    /** A file that the user picked. It is only looked at, not copied. */
    suspend fun picked(context: Context, uri: android.net.Uri): Song? = withContext(Dispatchers.IO) {
        val length = MediaUtils.durationOf(context, uri)
        if (length <= 0) null
        else Song("picked_$uri", MediaUtils.queryDisplayName(context, uri)?.substringBeforeLast('.').orEmpty(), "", length, SoundSource.OnPhone(uri))
    }
}
