package com.skarif.kairos.ui.scenes

import android.content.Context
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.skarif.kairos.data.SceneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

/** The GIFs people bring themselves, one for each place a scene can be. Copies, kept inside the app; backups take them along while they are small (see Backup.ownFiles). */
object OwnGifs {
    private const val MOST_BYTES = 40L * 1024 * 1024
    private var folder: File? = null

    /** Goes up when one is replaced, so what shows the old one is painted again. */
    var version by mutableIntStateOf(0)
        private set

    fun init(context: Context) { folder = context.filesDir; sceneResources = context.resources; sceneCache = File(context.cacheDir, SHEETS + File(context.packageCodePath).lastModified()) }

    fun file(id: SceneId): File? = folder?.let { File(it, "${id.name.lowercase()}.gif") }?.takeIf { it.isFile }

    /** For the page: asked again when one is added. */
    fun has(id: SceneId): Boolean { version; return file(id) != null }

    /** Keeps a copy of [uri] for [id]. False: too big, or not a picture. Not on the main thread. */
    fun save(context: Context, uri: Uri, id: SceneId): Boolean {
        val part = File(folder ?: return false, "${id.name.lowercase()}.part")
        val ok = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { from ->
                part.outputStream().use { to ->
                    val buf = ByteArray(64 * 1024); var all = 0L
                    while (true) { val n = from.read(buf); if (n < 0) break; all += n; check(all <= MOST_BYTES); to.write(buf, 0, n) }
                }
            }
            check(opens(part))
            part.renameTo(File(folder, "${id.name.lowercase()}.gif"))
        }.getOrDefault(false)
        part.delete()
        if (ok) version++
        return ok
    }

    /** It must open before it replaces one that does. */
    fun opens(file: File) = runCatching {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { d, i, _ -> d.setTargetSampleSize(maxOf(1, minOf(i.size.width, i.size.height) / 64)) }
    }.isSuccess

    /** The files changed under us (a restore). */
    fun reload() { version++ }
}

/** The person's own GIF, filling the page; null when there is none (any more). */
internal fun ownGif(id: SceneId, w: Float, h: Float, day: Boolean): SceneFrame? {
    val file = OwnGifs.file(id) ?: return null
    val pic = runCatching {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = maxOf(w / info.size.width, h / info.size.height)
            if (k < 1f) d.setTargetSize(ceil(info.size.width * k).toInt(), ceil(info.size.height * k).toInt()) // no larger than it is shown
        }
    }.getOrNull() ?: return null
    val iw = pic.intrinsicWidth.coerceAtLeast(1); val ih = pic.intrinsicHeight.coerceAtLeast(1)
    pic.setBounds(0, 0, iw, ih)
    val moving = pic as? AnimatedImageDrawable
    moving?.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
    val k = maxOf(w / iw, h / ih)
    // Behind the pages it can be anything, and their words must still read on it.
    val wash = if (id != SceneId.OWN_APP) 0 else if (day) Color.argb(135, 255, 255, 255) else Color.argb(115, 0, 0, 0)
    return object : SceneFrame {
        override fun draw(g: android.graphics.Canvas, t: Float, dt: Float, p: ScenePulse) {
            if (dt > 0f) moving?.start()
            g.save(); g.translate((w - iw * k) / 2, (h - ih * k) / 2); g.scale(k, k); pic.draw(g); g.restore()
            if (wash != 0) g.drawColor(wash)
        }
        override fun rest() { moving?.stop() }
    }
}

/** The tile for a GIF of one's own: asks for one the first time, and for another when it is already chosen. */
@Composable
internal fun GifTile(id: SceneId, on: Boolean, modifier: Modifier, day: Boolean = false, shape: Float = 0.95f, onPick: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val gallery = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (withContext(Dispatchers.IO) { OwnGifs.save(context, uri, id) }) onPick()
            else Toast.makeText(context, "Couldn't use that GIF. It can be up to 40 MB.", Toast.LENGTH_LONG).show()
        }
    }
    val there = OwnGifs.has(id)
    PictureTile(if (there && on) "Change GIF" else id.label, id, on && there, modifier, day, shape = shape) {
        if (there && !on) onPick() else gallery.launch(PickVisualMediaRequest(PickVisualMedia.SingleMimeType("image/gif")))
    }
}
