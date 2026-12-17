package online.aiwolfie.hatcut.ui.home

import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import online.aiwolfie.hatcut.core.ProjectSummary
import online.aiwolfie.hatcut.engine.ProjectArchive
import online.aiwolfie.hatcut.engine.Threads
import online.aiwolfie.hatcut.engine.userMessage

private data class Repair(val folder: File, val missing: List<File>, val after: () -> Unit)

internal class ProjectActions(
    val backup: (ProjectSummary) -> Unit,
    val restore: () -> Unit,
    val inspect: (String, () -> Unit) -> Unit,
    val busy: Boolean,
)

private fun readable(file: File, type: String): Boolean = runCatching {
    if (type.startsWith("image/")) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        options.outWidth > 0 && options.outHeight > 0
    } else {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            (0 until extractor.trackCount).any {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(type.substringBefore('/') + "/") == true
            }
        } finally { extractor.release() }
    }
}.getOrDefault(false)

private fun mime(file: File) = android.webkit.MimeTypeMap.getSingleton()
    .getMimeTypeFromExtension(file.extension.lowercase())?.substringBefore('/')?.plus("/*")

@Composable
internal fun projectActions(message: (String) -> Unit, refresh: () -> Unit): ProjectActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf<String?>(null) }
    var backup by remember { mutableStateOf<ProjectSummary?>(null) }
    var repair by remember { mutableStateOf<Repair?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(false) }
    val resolver = context.contentResolver

    fun run(label: String, task: () -> Unit, done: () -> Unit) {
        if (working != null) return
        working = label
        scope.launch {
            val result = withContext(Threads.commands) { runCatching(task) }
            working = null
            result.onSuccess { done() }.onFailure { message(it.userMessage) }
        }
    }
    fun inspect(folder: File, after: () -> Unit) {
        var missing = emptyList<File>()
        run("Checking media…", { missing = ProjectArchive.missing(folder) }) {
            if (missing.isEmpty()) after() else repair = Repair(folder, missing, after)
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val project = backup
        backup = null
        if (uri != null && project != null) {
            run("Creating backup…", {
                checkNotNull(resolver.openOutputStream(uri, "w")).use { out ->
                    ProjectArchive.save(File(project.path), out) { working = it }
                }
            }) { message("Project backup saved") }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run("Reading backup…", {
            checkNotNull(resolver.openInputStream(uri)).use { input ->
                ProjectArchive.restore(File(context.filesDir, "projects"), input) { working = it }
            }
        }) { refresh(); message("Restored a new copy in Projects") }
    }
    val locate = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val current = repair
        if (uri != null && current != null) {
            val target = current.missing.first()
            repair = null
            run("Relinking media…", {
                val type = mime(target) ?: resolver.getType(uri) ?: error("Unknown file type") // Verify the content before it replaces the missing source.
                checkNotNull(resolver.openInputStream(uri)).use { input ->
                    ProjectArchive.recover(current.folder, target, input) { readable(it, type) }
                }
            }) { refresh(); inspect(current.folder, current.after) }
        }
    }
    working?.let { label ->
        AlertDialog(onDismissRequest = {}, title = { Text(label) },
            text = { Text("Keep HatCut open until this finishes.") }, confirmButton = {})
    }
    repair?.let { current ->
        val target = current.missing.first()
        AlertDialog(onDismissRequest = { repair = null },
            title = { Text("Missing media (${current.missing.size})") },
            text = { Text("Locate the original file “${target.name}”. HatCut will copy it into this project for every clip that uses it.") },
            confirmButton = { TextButton(onClick = {
                locate.launch(mime(target)?.let { arrayOf(it) } ?: arrayOf("image/*", "video/*", "audio/*"))
            }) { Text("Locate file") } },
            dismissButton = { TextButton(onClick = { repair = null; current.after() }) { Text("Skip") } })
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false; backup = null },
            title = { Text("Back up project") },
            text = { Text("The ZIP includes edits, original media and recordings. Choose a private location. Anyone with the file can read it.") },
            confirmButton = { TextButton(onClick = {
                confirm = false
                save.launch(online.aiwolfie.hatcut.engine.Media.safeName(backup!!.name) + ".hatcut.zip")
            }) { Text("Choose location") } },
            dismissButton = { TextButton(onClick = { confirm = false; backup = null }) { Text("Cancel") } })
    }
    if (restore) {
        AlertDialog(onDismissRequest = { restore = false },
            title = { Text("Restore a backup") },
            text = { Text("Choose a HatCut ZIP you trust. A separate copy will appear in Projects.") },
            confirmButton = { TextButton(onClick = {
                restore = false
                load.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }) { Text("Choose backup") } },
            dismissButton = { TextButton(onClick = { restore = false }) { Text("Cancel") } })
    }
    return ProjectActions(
        backup = { backup = it; confirm = true },
        restore = { restore = true },
        inspect = { path, then -> inspect(File(path), then) },
        busy = working != null || repair != null || confirm || restore || backup != null,
    )
}
