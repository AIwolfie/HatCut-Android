package online.aiwolfie.hatcut.ui.home

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns as Columns
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import online.aiwolfie.hatcut.ui.Glyph
import online.aiwolfie.hatcut.ui.LucideIcons

internal data class SavedExport(val location: String, val name: String, val type: String, val date: Long, val bytes: Long)

internal fun newestExports(files: List<SavedExport>) = files
    .sortedWith(compareByDescending<SavedExport> { it.date }.thenByDescending { it.name })
    .distinctBy { it.location }
    .take(50)

private fun readExports(context: Context): List<SavedExport> {
    val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
    val results = mutableListOf<SavedExport>()
    val projection = arrayOf(Columns._ID, Columns.DISPLAY_NAME, Columns.MIME_TYPE, Columns.DATE_ADDED, Columns.SIZE)
    // Read only finished files in our two export folders. No separate history database.
    for ((collection, folder) in listOf(
        MediaStore.Video.Media.getContentUri(volume) to "Movies/HatCut",
        MediaStore.Images.Media.getContentUri(volume) to "Pictures/HatCut",
    )) {
        val where = "${Columns.RELATIVE_PATH} IN (?,?) AND ${Columns.IS_PENDING}=0 AND ${Columns.OWNER_PACKAGE_NAME}=?"
        val args = arrayOf(folder, "$folder/", context.packageName)
        val order = "${Columns.DATE_ADDED} DESC, ${Columns._ID} DESC"
        checkNotNull(context.contentResolver.query(collection, projection, where, args, order)).use { rows ->
            var count = 0
            while (count < 50 && rows.moveToNext()) {
                val type = rows.getString(2) ?: continue
                if (type !in setOf("image/jpeg", "image/gif", "video/mp4")) continue
                results += SavedExport(ContentUris.withAppendedId(collection, rows.getLong(0)).toString(),
                    rows.getString(1) ?: "HatCut", type, rows.getLong(3), rows.getLong(4))
                count++
            }
        }
    }
    return newestExports(results)
}

@Composable
internal fun RecentExports(message: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<SavedExport>?>(null) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(revision) {
        val result = withContext(Dispatchers.IO) { runCatching { readExports(context) } }
        failed = result.isFailure
        files = result.getOrDefault(emptyList())
    }
    val error = "Cannot open this file"
    fun launch(file: SavedExport, share: Boolean) {
        runCatching {
            val uri = Uri.parse(file.location)
            val intent = if (share) Intent(Intent.ACTION_SEND).apply {
                type = file.type
                putExtra(Intent.EXTRA_STREAM, uri)
            } else Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.type)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(if (share) Intent.createChooser(intent, null) else intent)
        }.onFailure { revision++; message(error) }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent exports", fontWeight = FontWeight.Bold, fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            TextButton(onClick = { revision++ }) { Text("Refresh") }
        }
        when {
            files == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            files.isNullOrEmpty() -> Text(if (failed) "Could not load exports" else "Your exports will appear here",
                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(vertical = 40.dp))
            else -> LazyColumn {
                items(files.orEmpty(), key = { it.location }) { file ->
                    Row(Modifier.fillMaxWidth().clickable { launch(file, false) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val preview by produceState<android.graphics.Bitmap?>(null, file.location) {
                            value = withContext(Dispatchers.IO) {
                                runCatching { context.contentResolver.loadThumbnail(Uri.parse(file.location), Size(180, 180), null) }.getOrNull()
                            }
                        }
                        Box(Modifier.size(62.dp).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                            preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                                ?: Glyph(LucideIcons.Film, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground, fontSize = 14.sp)
                            val date = java.text.DateFormat.getDateTimeInstance(3, 3).format(java.util.Date(file.date * 1000))
                            Text(date, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(file.type.substringAfter('/').uppercase() + " · " +
                                android.text.format.Formatter.formatFileSize(context, file.bytes), fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { launch(file, true) }) {
                            Glyph(LucideIcons.Share2, MaterialTheme.colorScheme.onBackground, description = "Share")
                        }
                    }
                }
            }
        }
    }
}
