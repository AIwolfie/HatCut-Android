package online.aiwolfie.hatcut.ui.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import online.aiwolfie.hatcut.core.ExportListener
import online.aiwolfie.hatcut.core.ExportSettings
import online.aiwolfie.hatcut.core.GifSettings
import online.aiwolfie.hatcut.core.Motion
import online.aiwolfie.hatcut.core.cancelExport
import online.aiwolfie.hatcut.core.exportPath
import online.aiwolfie.hatcut.core.exportSize
import online.aiwolfie.hatcut.core.startExport
import online.aiwolfie.hatcut.core.startGifExport
import online.aiwolfie.hatcut.engine.ExportService
import online.aiwolfie.hatcut.engine.Threads
import online.aiwolfie.hatcut.engine.intoBitmap
import online.aiwolfie.hatcut.engine.userMessage
import online.aiwolfie.hatcut.ui.Glyph
import online.aiwolfie.hatcut.ui.LucideIcons
import online.aiwolfie.hatcut.ui.Palette
import online.aiwolfie.hatcut.ui.Type
import online.aiwolfie.hatcut.ui.editor.EditorViewModel
import online.aiwolfie.hatcut.ui.editor.exportKbps
import online.aiwolfie.hatcut.ui.editor.exportResolutionOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import online.aiwolfie.hatcut.requiredBytes
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Stage {
    data object Running : Stage
    data class Done(val uri: Uri) : Stage
    data class Failed(val message: String) : Stage
}

/**
 * Exporting: the cover with the progress around it while the engine writes the file, then the
 * finished video saved to the phone's Movies folder, with sharing.
 */
@Composable
fun ExportScreen(vm: EditorViewModel, onClose: () -> Unit, onHome: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext
    val ads = online.aiwolfie.hatcut.LocalAds.current
    var showedAd by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf<Stage>(Stage.Running) }
    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    // a new try after a failure starts the export again
    var attempt by remember { mutableIntStateOf(0) }
    // the notification an export in the background shows its progress in; asked for once
    val notify = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) android.widget.Toast.makeText(context, "Export continues without notifications", android.widget.Toast.LENGTH_SHORT).show()
    }

    var cancelling by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }

    fun requestClose() {
        if (stage !is Stage.Running) {
            onClose()
        } else if (!saving && !cancelling) {
            cancelling = true
            if (started) runCatching { cancelExport() }
        }
    }
    BackHandler { requestClose() }

    LaunchedEffect(attempt) {
        val s = vm.session
        val t = vm.timeline
        if (s == null || t == null) {
            stage = Stage.Failed("Reopen the project and try again.")
            return@LaunchedEffect
        }
        var temporary: File? = null
        var service = false
        var notice: String? = null
        val photo = vm.exportPhoto
        val gif = vm.exportGif && !photo
        try {
            val res = if (gif) vm.gifSize else exportResolutionOf(vm)
            val dims = exportSize(t.width, t.height, res.toUInt())
            val kbps = exportKbps(vm, dims[0].toInt(), dims[1].toInt())
            if (!photo && !gif) {
                val issue = withContext(Dispatchers.IO) {
                    videoCompatibility(dims[0].toInt(), dims[1].toInt(), vm.exportFps, kbps)
                }
                if (issue != null) {
                    stage = Stage.Failed(issue)
                    return@LaunchedEffect
                }
            }
            val required = requiredBytes(t.durationUs, kbps, dims[0].toLong() * dims[1].toLong(),
                if (gif) vm.gifFps else 0, photo)
            val available = withContext(Dispatchers.IO) {
                minOf(context.cacheDir.usableSpace, Environment.getExternalStorageDirectory().usableSpace)
            }
            if (cancelling) return@LaunchedEffect
            if (available < required) {
                fun format(bytes: Long) = android.text.format.Formatter.formatFileSize(context, bytes)
                stage = Stage.Failed("Low storage. Allow about ${format(required)} for this export. " +
                    "${format(available)} available. Free space or lower the export settings.")
                return@LaunchedEffect
            }
            val prompts = context.getSharedPreferences("permission_prompts", Context.MODE_PRIVATE)
            if (!photo && android.os.Build.VERSION.SDK_INT >= 33 && !prompts.getBoolean("notifications", false) &&
                androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) runCatching {
                notify.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                prompts.edit().putBoolean("notifications", true).apply()
            }

            val at = if (photo) vm.playhead.coerceIn(0, (t.durationUs - 1).coerceAtLeast(0)) else 0L
            val picture = withContext(Threads.preview) {
                runCatching {
                    val w = if (photo) dims[0] else 360u
                    val h = if (photo) dims[1] else
                        ((360f * t.height.toFloat() / t.width.toFloat()).roundToInt() / 2 * 2).coerceAtLeast(2).toUInt()
                    s.frame(at, w, h, Motion.STILL).intoBitmap(null)
                }.getOrNull()
            }
            cover = picture
            if (cancelling) return@LaunchedEffect
            val name = "HatCut_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) +
                when { photo -> ".jpg"; gif -> ".gif"; else -> ".mp4" }
            if (!photo) {
                val out = withContext(Threads.commands) { exportPath(name) }
                if (cancelling) return@LaunchedEffect
                temporary = File(out)
                val result = kotlinx.coroutines.CompletableDeferred<String?>()
                val listener = object : ExportListener {
                    override fun onProgress(fraction: Float) {
                        scope.launch(Dispatchers.Main) {
                            if (!result.isCompleted && !cancelling && fraction.isFinite()) {
                                progress = maxOf(progress, fraction.coerceIn(0f, 0.99f))
                                ExportService.progress(appContext, progress)
                            }
                        }
                    }
                    override fun onDone(path: String) { result.complete(null) }
                    override fun onFailed(message: String, cancelled: Boolean) {
                        result.complete(if (cancelled) "Export cancelled" else message)
                    }
                }
                ExportService.start(appContext)
                service = true
                withContext(Threads.commands) {
                    if (gif) startGifExport(s, GifSettings(out, vm.gifSize.toUInt(), vm.gifFps.toUInt()), listener)
                    else startExport(s, ExportSettings(res.toUInt(), vm.exportFps.toUInt(), kbps.toUInt(), false, out), listener)
                }
                started = true
                if (cancelling) runCatching { cancelExport() }
                val error = result.await()
                started = false
                if (cancelling) return@LaunchedEffect
                if (error != null) {
                    notice = "Export failed"
                    stage = Stage.Failed(error)
                    return@LaunchedEffect
                }
            }
            saving = true
            progress = 0.99f
            val uri = withContext(Dispatchers.IO) {
                publish(appContext, name, if (photo) picture else null, temporary, gif)
            }
            if (uri == null) {
                notice = "Export failed"
                stage = Stage.Failed("Could not save to the gallery. Check free space and try again.")
            } else {
                notice = if (gif || photo) "Saved to Pictures" else "Saved to your device"
                stage = Stage.Done(uri)
                // A saved file is the break. Never wait for an ad or retry it later.
                if (!cancelling) showedAd = runCatching { ads?.showAfterSave() == true }.getOrDefault(false)
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            if (started) runCatching { cancelExport() }
            throw cancel
        } catch (error: Exception) {
            notice = "Export failed"
            stage = Stage.Failed(error.userMessage)
        } finally {
            if (service) ExportService.finish(appContext, notice)
            temporary?.delete()
            started = false
            saving = false
            if (cancelling) onClose()
        }
    }

    // keep the screen on while exporting
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(stage is Stage.Running) {
        view.keepScreenOn = stage is Stage.Running && vm.preferences.keepAwake
        onDispose { view.keepScreenOn = false }
    }

    // the page takes its colour from the video, deepening to black at the foot
    val tone = remember(cover) {
        cover?.let { c ->
            val one = android.graphics.Bitmap.createScaledBitmap(c, 1, 1, true).getPixel(0, 0)
            Color(android.graphics.Color.red(one) / 255f * 0.45f, android.graphics.Color.green(one) / 255f * 0.45f, android.graphics.Color.blue(one) / 255f * 0.45f)
        } ?: Color(0xFF1A1A1A)
    }
    Column(
        Modifier.fillMaxSize()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tone, Color(0xFF0D0D0D))))
            .statusBarsPadding().navigationBarsPadding()
            .clickable(enabled = false) {},
    ) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(enabled = !saving && !cancelling) { requestClose() }, contentAlignment = Alignment.Center) {
                Glyph(if (stage is Stage.Done) LucideIcons.ChevronLeft else LucideIcons.X, Palette.Text, size = 26.dp)
            }
            Spacer(Modifier.weight(1f))
            if (stage is Stage.Done) {
                Text("Done", style = Type.BodyStrong, modifier = Modifier.clickable(onClick = onHome).padding(12.dp))
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            val b = cover
            val t = vm.timeline
            val aspect = if (t != null && t.height > 0u) t.width.toFloat() / t.height.toFloat() else 9f / 16f
            Box(
                Modifier.height(300.dp).aspectRatio(aspect.coerceIn(0.4f, 2.2f)).clip(RoundedCornerShape(10.dp)).background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val st = stage
                if (st is Stage.Done && !vm.exportGif && !vm.exportPhoto && ads?.presenting != true) {
                    // the finished video, playing quietly in place of the cover
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            android.widget.VideoView(ctx).apply {
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    mp.setVolume(0f, 0f)
                                    start()
                                }
                                setVideoURI(st.uri)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (b != null) {
                    Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (stage is Stage.Running) {
                    // the share done, written over the dimmed cover
                    Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                        Text(if (saving) "Saving…" else if (cancelling) "Stopping…" else "${(progress * 100).roundToInt()}%", style = Type.Title.copy(fontSize = 30.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                    }
                    Box(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0f, 1f)).height(3.dp).background(Palette.Accent),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            when (val st = stage) {
                is Stage.Running -> {
                    // a tip between two rules, as the page keeps the user waiting
                    Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).height(1.dp).background(Color(0x33FFFFFF)))
                        Glyph(LucideIcons.Lightbulb, Palette.TextSecondary, size = 16.dp, modifier = Modifier.padding(horizontal = 8.dp))
                        Text(
                            if (saving) "Saving to your gallery" else if (cancelling) "Cancelling export…" else "Exporting your project",
                            style = Type.Small.copy(textAlign = TextAlign.Center),
                            modifier = Modifier.width(240.dp),
                        )
                        Box(Modifier.padding(start = 8.dp).weight(1f).height(1.dp).background(Color(0x33FFFFFF)))
                    }
                    if (!saving && !cancelling) {
                        Text("Cancel export", style = Type.BodyStrong,
                            modifier = Modifier.clickable { requestClose() }.padding(16.dp))
                    }
                }
                is Stage.Done -> {
                    if (!showedAd) ExportReview()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Glyph(LucideIcons.CircleCheck, Palette.Accent, size = 20.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(if (vm.exportGif || vm.exportPhoto) "Saved to Pictures" else "Saved to your device", style = Type.BodyStrong.copy(fontSize = 16.sp))
                    }
                    Spacer(Modifier.height(26.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                        ShareTarget(LucideIcons.Share2, "Share") { share(context, st.uri) }
                        ShareTarget(LucideIcons.ExternalLink, "Open") { open(context, st.uri, vm.exportGif, vm.exportPhoto) }
                    }
                }
                is Stage.Failed -> {
                    Text("Export failed", style = Type.Title)
                    Spacer(Modifier.height(8.dp))
                    Text(st.message, style = Type.Small.copy(textAlign = TextAlign.Center), modifier = Modifier.padding(horizontal = 32.dp))
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(8.dp)).background(Palette.Accent).clickable {
                            progress = 0f
                            stage = Stage.Running
                            attempt++
                        }.padding(horizontal = 24.dp, vertical = 10.dp),
                    ) { Text("Try again", style = Type.BodyStrong.copy(color = Color.White)) }
                    Text("Change export settings", style = Type.BodyStrong, modifier = Modifier.clickable {
                        onClose()
                        vm.exportSheet = true
                    }.padding(12.dp))
                }
            }
        }
        if (stage is Stage.Done) {
            Box(
                Modifier.padding(16.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x22FFFFFF)).clickable(onClick = onHome),
                contentAlignment = Alignment.Center,
            ) { Text("New project", style = Type.BodyStrong) }
        }
    }
}

/** One way to send the finished video on: a round button and its name under it. */
@Composable
private fun ShareTarget(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x26FFFFFF)), contentAlignment = Alignment.Center) {
            Glyph(icon, Palette.Text, size = 22.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = Type.Small.copy(color = Palette.Text))
    }
}

/** Opens the saved file in whatever app the phone shows videos or pictures with. */
private fun open(context: Context, uri: Uri, gif: Boolean, photo: Boolean = false) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, if (photo) "image/jpeg" else if (gif) "image/gif" else "video/mp4")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** Publish only a complete file. Roll back the pending MediaStore row on any failure. */
private fun publish(context: Context, name: String, photo: Bitmap?, file: File?, gif: Boolean): Uri? = runCatching {
    val image = gif || file == null
    val collection = if (image) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val folder = if (image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, when { gif -> "image/gif"; image -> "image/jpeg"; else -> "video/mp4" })
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/HatCut")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = checkNotNull(resolver.insert(collection, values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            if (file == null) check(photo?.compress(Bitmap.CompressFormat.JPEG, 95, out) == true)
            else {
                val length = file.length()
                check(length > 0 && file.inputStream().use { it.copyTo(out, 65536) } == length)
            }
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        check(resolver.update(uri, values, null, null) == 1)
        uri
    } catch (error: Throwable) {
        resolver.delete(uri, null, null)
        throw error
    }
}.getOrNull()

private fun share(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = context.contentResolver.getType(uri) ?: "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}
