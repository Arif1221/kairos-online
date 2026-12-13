package com.skarif.kairos.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skarif.kairos.data.KineticStyle
import com.skarif.kairos.data.LyricsAlign
import com.skarif.kairos.lyrics.Lyrics
import com.skarif.kairos.data.db.isOnline
import com.skarif.kairos.data.db.contentUri
import com.skarif.kairos.ui.MainViewModel
import com.skarif.kairos.ui.components.CircleButton
import com.skarif.kairos.ui.components.Ic
import com.skarif.kairos.ui.components.Pill
import com.skarif.kairos.ui.components.ShareCard
import com.skarif.kairos.ui.components.ToggleRow
import com.skarif.kairos.ui.components.stillBlur
import com.skarif.kairos.ui.theme.P
import com.skarif.kairos.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Make a video (docs/mockups/lyric-video-maker.html): the picked lines as a lyric video, with a live
 * preview that plays them with the song, and choices for its size, the words' motion and the background
 * (blur, cover, album colour, or your own photo, GIF or video). Save puts it in the gallery; Share sends it.
 */
@Composable
internal fun VideoMakerScreen(
    vm: MainViewModel, lyrics: Lyrics, range: IntRange, offsetMs: Long, position: State<Long>, accent: Color, onClose: () -> Unit,
) {
    val c = P.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val song = vm.currentSong.collectAsStateWithLifecycle().value ?: return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val look = settings.look
    val tpl = P.style.template
    val family = T.family
    val playing by vm.isPlaying.collectAsStateWithLifecycle()

    var size by remember { mutableStateOf(VideoSize.STORY) }
    var style by remember { mutableStateOf(look.kineticStyle) }
    var background by remember { mutableStateOf(VideoBackground.BLUR) }
    var own by remember { mutableStateOf<OwnMedia?>(null) }
    var withAudio by remember { mutableStateOf(true) }
    var showSong by remember { mutableStateOf(true) }
    var showProgress by remember { mutableStateOf(true) }
    var showBrand by remember { mutableStateOf(true) }
    var quality by remember { mutableStateOf(VideoQuality.HIGH) }
    var fps by remember { mutableStateOf(30) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    // This screen is its own window, above the app's message bar, so it shows its own messages.
    var notice by remember { mutableStateOf<String?>(null) }
    fun say(text: String) { notice = text }
    LaunchedEffect(notice) { if (notice != null) { delay(2600); notice = null } }

    val cover by produceState<Bitmap?>(null, song.id) { value = vm.cover(song) }
    val span = remember(lyrics, range) { KineticVideo.window(lyrics, range.first, range.last) }

    fun input(audio: android.net.Uri?) = KineticVideo.Input(
        lyrics, range.first, range.last, offsetMs, cover, accent.toArgb(), song.title, song.artist,
        style, tpl, family, look.lyricsScale, look.lyricsAlign == LyricsAlign.CENTER,
        true, // the video always moves, even where the page is kept still
        audio, size, background, own, look.bgBlur, showSong, showProgress, showBrand, quality, fps,
    )

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val media = uri?.let { OwnMedia.of(ctx, it) }
        if (media != null) { own = media; background = VideoBackground.OWN }
        else if (uri != null) say("That file can't be used as a background")
    }

    fun close() { job?.cancel(); onClose() }

    // The preview plays the picked lines with the song, over and over.
    LaunchedEffect(Unit) {
        vm.seekTo(span.first + offsetMs)
        if (!vm.isPlaying.value) vm.toggle()
    }
    LaunchedEffect(span, offsetMs) {
        snapshotFlow { position.value }.collect { if (it - offsetMs > span.last) vm.seekTo(span.first + offsetMs) }
    }

    fun make(save: Boolean) {
        job = scope.launch {
            progress = 0f
            // An online song's audio is fetched first (as on "save to phone"): a third of the bar.
            val online = song.isOnline
            val fetched = if (online && withAudio) File(ctx.cacheDir, "video-audio.m4a") else null
            try {
                val audio = when {
                    !withAudio -> null
                    !online -> song.contentUri()
                    settings.offlineMode -> null
                    else -> runCatching {
                        withContext(Dispatchers.IO) { com.skarif.kairos.online.Flavor.online.fetchM4a(song, fetched!!) { p -> progress = 0.3f * p } }
                        android.net.Uri.fromFile(fetched)
                    }.getOrNull()
                }
                val base = if (fetched != null) 0.3f else 0f
                val file = ShareCard.newShareFile(ctx, "${song.title} lyrics.mp4")
                val hasAudio = withContext(Dispatchers.Default) {
                    KineticVideo.render(ctx, input(audio), file) { p -> progress = base + (1f - base) * p }
                }
                if (withAudio && !hasAudio) say(if (online && settings.offlineMode) "Offline mode: the video is silent" else "Couldn't get this song's audio, so the video is silent")
                if (save) {
                    val ok = withContext(Dispatchers.IO) { saveToGallery(ctx, file) }
                    say(if (ok) "Saved to your gallery" else "Couldn't save the video")
                } else ShareCard.shareFile(ctx, file, "video/mp4")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                say("Couldn't make the video on this phone")
            } finally {
                fetched?.delete()
                progress = null; job = null
            }
        }
    }

    // Its own full-screen layer, over the lyrics page's header and controls.
    androidx.compose.ui.window.Dialog(
        ::close,
        androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                CircleButton(Ic.Close, "Close", ::close, Modifier.align(Alignment.CenterStart), size = 44.dp, container = c.chip, content = c.text, iconSize = 18.dp)
                androidx.compose.material3.Text("Make a video", Modifier.align(Alignment.Center), style = T.title, color = c.text)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Preview(input(null), position, offsetMs, span, playing, vm::toggle)
                Section("Size") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoSize.entries.forEach { s ->
                            Choice(s == size, "${s.label}, ${s.ratio}", { size = s }, Modifier.weight(1f)) {
                                Box(Modifier.height(40.dp).width(40.dp * s.w / s.h).clip(RoundedCornerShape(6.dp)).background(accent)) {
                                    cover?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                }
                                Label(s.label, s.ratio)
                            }
                        }
                    }
                }
                Section("Words") { KineticStylePicker(style, { style = it }) }
                Section("Background") {
                    val soft by produceState<Bitmap?>(null, cover, look.bgBlur) {
                        value = cover?.let { b -> withContext(Dispatchers.Default) { stillBlur(b, look.bgBlur).asAndroidBitmap() } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoBackground.entries.forEach { b ->
                            Choice(b == background, b.label, {
                                if (b == VideoBackground.OWN && (own == null || background == VideoBackground.OWN)) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                else background = b
                            }, Modifier.weight(1f)) {
                                val swatch = Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp))
                                when (b) {
                                    VideoBackground.BLUR -> Box(swatch.background(accent)) { soft?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
                                    VideoBackground.COVER -> Box(swatch.background(accent)) { cover?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
                                    VideoBackground.COLOUR -> Box(swatch.background(Brush.linearGradient(listOf(accent, Color.Black.copy(alpha = 0.85f).compositeOver(accent)))))
                                    VideoBackground.OWN -> Box(swatch.background(c.chip).border(1.dp, c.line, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                        val o = own
                                        if (o == null) androidx.compose.material3.Text("+", style = T.title, color = c.muted)
                                        else androidx.compose.material3.Text(
                                            when (o.kind) { OwnMedia.Kind.IMAGE -> "Photo"; OwnMedia.Kind.GIF -> "GIF"; OwnMedia.Kind.VIDEO -> "Video" },
                                            style = T.smallBold, color = c.text,
                                        )
                                    }
                                }
                                Label(b.label, null)
                            }
                        }
                    }
                    androidx.compose.material3.Text(
                        "Your own: a photo, GIF or video from your phone. A GIF or video plays behind the words, silent, and loops if it's shorter than the clip.",
                        Modifier.padding(top = 8.dp), style = T.small, color = c.muted,
                    )
                }
                Section("Quality") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoQuality.entries.forEach { q ->
                            Choice(q == quality, "${q.label}, ${q.sub}", { quality = q }, Modifier.weight(1f)) { Label(q.label, q.sub) }
                        }
                        listOf(30, 60).forEach { f ->
                            Choice(f == fps, "$f frames a second", { fps = f }, Modifier.weight(1f)) { Label("$f fps", if (f == 60) "Smoother" else "Quicker") }
                        }
                    }
                }
                Section("Show") {
                    Column {
                        ToggleRow("Cover and song name", showSong, { showSong = it })
                        ToggleRow("Progress line and time", showProgress, { showProgress = it })
                        ToggleRow("Kairos Music", showBrand, { showBrand = it })
                    }
                }
                ToggleRow("Song audio", withAudio, { withAudio = it }, subtitle = if (song.isOnline) "Downloaded for the video" else null)
                Spacer(Modifier.height(4.dp))
            }
            androidx.compose.animation.AnimatedVisibility(notice != null) {
                androidx.compose.material3.Text(
                    notice.orEmpty(),
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 8.dp)
                        .clip(RoundedCornerShape(18.dp)).background(c.text).padding(horizontal = 16.dp, vertical = 12.dp),
                    style = T.body, color = c.bg,
                )
            }
            // Save and Share, or how far along the video is.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val p = progress
                if (p != null) {
                    androidx.compose.material3.Text("Making video… ${(p * 100).toInt()}%", Modifier.weight(1f).padding(start = 6.dp), style = T.title, color = c.text)
                    Pill("Cancel", { job?.cancel() })
                } else {
                    Pill("Save", { make(save = true) }, Modifier.weight(1f), icon = Ic.DownArrow)
                    Pill("Share", { make(save = false) }, Modifier.weight(1f), accent = true, icon = Ic.Share)
                }
            }
        }
    }
    }
}

/** The video as it will come out, small, playing along with the song. */
@Composable
private fun Preview(input: KineticVideo.Input, position: State<Long>, offsetMs: Long, span: LongRange, playing: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxH = 320.dp
        val aspect = input.size.w.toFloat() / input.size.h
        val h = if (maxH * aspect > maxWidth) maxWidth / aspect else maxH
        val w = h * aspect
        val pw = with(density) { w.roundToPx() }
        val ph = with(density) { h.roundToPx() }
        // Built off the main thread whenever a choice changes; the last one stays up meanwhile.
        val artist by produceState<FrameArtist?>(null, input, pw, ph) {
            val made = withContext(Dispatchers.Default) { runCatching { FrameArtist(ctx, input, pw, ph).also { it.preview = true } }.getOrNull() }
            value = made
            awaitDispose { made?.close() }
        }
        // A GIF or video: its frames are decoded off the main thread, about 15 a second.
        val tick = remember { mutableIntStateOf(0) }
        LaunchedEffect(artist) {
            val a = artist ?: return@LaunchedEffect
            if (!a.moves) return@LaunchedEffect
            withContext(Dispatchers.Default) {
                while (isActive) {
                    val ms = (position.value - offsetMs - span.first).coerceIn(0, a.durationMs)
                    a.liveBack = runCatching { a.decodeBack(ms)?.let { it.copy(Bitmap.Config.ARGB_8888, false) } }.getOrNull()
                    tick.intValue++
                    delay(66)
                }
            }
        }
        Box(Modifier.size(w, h).clip(RoundedCornerShape(18.dp)).background(Color(0xFF111112))) {
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Video preview" }) {
                tick.intValue
                val a = artist ?: return@Canvas
                val ms = (position.value - offsetMs - span.first).coerceIn(0, a.durationMs)
                drawIntoCanvas { a.draw(it.nativeCanvas, ms) }
            }
            CircleButton(
                if (playing) Ic.Pause else Ic.Play, if (playing) "Pause" else "Play", onToggle,
                Modifier.align(Alignment.TopEnd).padding(8.dp), size = 34.dp, container = Color.Black.copy(alpha = 0.4f), content = Color.White, iconSize = 14.dp,
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        androidx.compose.material3.Text(title, Modifier.padding(start = 2.dp, bottom = 8.dp), style = T.smallBold, color = P.colors.muted)
        content()
    }
}

/** One choice card: a little picture of what it does, its name under it, outlined when chosen. */
@Composable
private fun Choice(selected: Boolean, label: String, onClick: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val c = P.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(c.card)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.text else c.line, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun Label(name: String, sub: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Text(name, style = T.smallBold, color = P.colors.text, maxLines = 2, textAlign = TextAlign.Center)
        if (sub != null) androidx.compose.material3.Text(sub, style = T.small, color = P.colors.muted, maxLines = 1)
    }
}

/** Copies the finished video into the phone's Movies/Kairos folder, where the gallery finds it. */
private fun saveToGallery(context: Context, file: File): Boolean = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Kairos")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: return false
    if (android.os.Build.VERSION.SDK_INT >= 29) resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
    true
}.getOrDefault(false)
