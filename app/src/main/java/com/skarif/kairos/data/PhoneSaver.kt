package com.skarif.kairos.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.skarif.kairos.data.db.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/**
 * Saves an online song as an ordinary M4A in Music/Kairos, tagged with its title, artist,
 * cover and lyrics, so every music app and file manager sees it (and Kairos lists it in your Library).
 */
object PhoneSaver {
    const val FOLDER = "Kairos"

    /** Android 9 and older need the storage permission to write to Music; 10+ need none for their own files. */
    val needsPermission get() = Build.VERSION.SDK_INT < 29

    fun fileName(song: SongEntity): String =
        "${song.artist} - ${song.title}".replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").take(120).trim() + ".m4a"

    /** True while the saved file [uri] is still there (a file in the bin is not). */
    fun exists(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file") return File(uri.path.orEmpty()).exists()
        val bin = Build.VERSION.SDK_INT >= 30
        val column = if (bin) MediaStore.MediaColumns.IS_TRASHED else MediaStore.MediaColumns._ID
        // When Android can't answer, the file counts as still there.
        return runCatching {
            context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { it.moveToFirst() && (!bin || it.getInt(0) == 0) }
        }.getOrNull() ?: true
    }

    /** The file [song] was saved as, looked up by its name in the Kairos folder. */
    @Suppress("DEPRECATION")
    fun find(context: Context, song: SongEntity, video: Boolean): Uri? {
        val name = if (video) videoName(song) else fileName(song)
        val dir = if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
        if (Build.VERSION.SDK_INT < 29) {
            return File(File(Environment.getExternalStoragePublicDirectory(dir), FOLDER), name).takeIf { it.exists() }?.let(Uri::fromFile)
        }
        val table = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        return runCatching {
            context.contentResolver.query(
                table, arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?", arrayOf(name, "$dir/$FOLDER/"), null,
            )?.use { if (it.moveToFirst()) ContentUris.withAppendedId(table, it.getLong(0)) else null }
        }.getOrNull()
    }

    private fun videoName(song: SongEntity) = fileName(song).removeSuffix(".m4a") + ".mp4"

    /** Copies the music video [mp4] to Movies/Kairos, where gallery and video apps find it. Throws on failure. */
    suspend fun saveVideo(context: Context, song: SongEntity, mp4: File): Uri = withContext(Dispatchers.IO) {
        val name = videoName(song)
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/$FOLDER")
                put(MediaStore.Video.Media.TITLE, song.title)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("Couldn't create $name")
            try {
                resolver.openOutputStream(uri)?.use { out -> mp4.inputStream().use { it.copyTo(out) } } ?: throw IOException("Couldn't write $name")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), FOLDER).apply { mkdirs() }
            val file = File(dir, name)
            mp4.copyTo(file, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("video/mp4"), null)
            Uri.fromFile(file)
        }
    }

    /** Tags [m4a] and writes it to Music/Kairos. Returns where it went. Throws on failure. */
    suspend fun save(context: Context, song: SongEntity, m4a: File, cover: Bitmap?, lyrics: String? = null): Uri = withContext(Dispatchers.IO) {
        val jpeg = cover?.let { bmp ->
            ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        }
        val album = song.album.takeIf { it.isNotBlank() && it != "YouTube" && it != "YouTube Music" } ?: ""
        val bytes = Mp4Tags.write(m4a.readBytes(), Mp4Tags.Tags(song.title, song.artist, album, jpeg, lyrics, year = song.year, genre = song.genre, track = song.track % 1000))
        val name = fileName(song)
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/$FOLDER")
                put(MediaStore.Audio.Media.TITLE, song.title)
                put(MediaStore.Audio.Media.ARTIST, song.artist)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("Couldn't create $name")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw IOException("Couldn't write $name")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), FOLDER).apply { mkdirs() }
            val file = File(dir, name)
            file.writeBytes(bytes)
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("audio/mp4"), null)
            Uri.fromFile(file)
        }
    }
}
