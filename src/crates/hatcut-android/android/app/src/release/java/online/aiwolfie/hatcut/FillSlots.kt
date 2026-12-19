package online.aiwolfie.hatcut

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import online.aiwolfie.hatcut.engine.TemplateRecipe
import online.aiwolfie.hatcut.engine.Threads
import kotlin.math.ceil

@Composable
internal fun FillSlots(recipe: TemplateRecipe, dismiss: () -> Unit, open: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slots = remember(recipe) { recipe.pictures + recipe.audio }
    val files = remember(recipe) { mutableStateMapOf<Int, Uri>() }
    var current by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) files[current] = uri
    }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size > recipe.pictures.size) error = "Select up to ${recipe.pictures.size} photos or videos."
        else uris.forEachIndexed { i, uri -> files[i] = uri }
    }
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text("Add your media") }, text = {
        Column {
            Text("Choose files in slot order. Replace titles in the editor. Files stay on this device.")
            if (recipe.pictures.size > 1) TextButton(enabled = !busy,
                onClick = { many.launch(arrayOf("image/*", "video/*")) }) { Text("Choose multiple visuals") }
            LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 350.dp)) {
                items(slots.size) { i ->
                    val clip = slots[i]
                    val audio = i >= recipe.pictures.size
                    val label = if (audio) "Audio ${i - recipe.pictures.size + 1}" else "Visual ${i+1}"
                    val seconds = ceil(clip.getDouble("duration") * clip.optDouble("speed", 1.0) * 10) / 10
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                        current = i
                        error = ""
                        pick.launch(if (audio) arrayOf("audio/*") else arrayOf("image/*", "video/*"))
                    }) { Text("$label · ${seconds}s ${if (files.containsKey(i)) "✓" else "+"}") }
                }
            }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }, confirmButton = {
        Button(enabled = !busy && files.size == slots.size, onClick = {
            busy = true
            val chosen = slots.indices.map { files.getValue(it) }
            scope.launch {
                try {
                    val path = withContext(Threads.commands) {
                        fillTemplate(context, recipe, chosen.take(recipe.pictures.size), chosen.drop(recipe.pictures.size))
                    }
                    open(path)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    error = e.message?.takeIf { it.startsWith("Visual ") || it.startsWith("Audio ") }
                        ?: "Couldn’t create this project. Check your files and available storage."
                } finally { busy = false }
            }
        }) { Text("Create project") }
    }, dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Cancel") } })
}
