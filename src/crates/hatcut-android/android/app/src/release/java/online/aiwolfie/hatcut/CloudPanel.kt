package online.aiwolfie.hatcut

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.*
import online.aiwolfie.hatcut.engine.TemplateRecipe
import online.aiwolfie.hatcut.engine.Threads
import online.aiwolfie.hatcut.ui.common.MediaKinds
import online.aiwolfie.hatcut.ui.common.MediaPick

private fun shareTemplate(context: Context, item: SharedTemplate) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "Use this HatCut template\n${item.link}\nCode: ${item.id}")
    context.startActivity(Intent.createChooser(intent, "Share template"))
}

@Composable
internal fun CloudPanel(hub: CloudHub, open: (String) -> Unit) {
    val page = hub.page ?: return
    key(page, hub.project, hub.code) {
        TemplatePage(hub, page, open)
    }
}

@Composable
private fun TemplatePage(hub: CloudHub, page: String, open: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = remember { TemplateStore.uid }
    val prefs = remember(uid) { context.getSharedPreferences("community-$uid", Context.MODE_PRIVATE) }
    var blocked by remember { mutableStateOf(prefs.getStringSet("blocked", emptySet()).orEmpty().toSet()) }
    var hidden by remember { mutableStateOf(prefs.getStringSet("hidden", emptySet()).orEmpty().toSet()) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf<TemplateRecipe?>(null) }
    var entries by remember { mutableStateOf(emptyList<SharedTemplate>()) }
    var cursor by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var selected by remember { mutableStateOf<SharedTemplate?>(null) }
    var confirm by remember { mutableStateOf("") }
    var link by remember { mutableStateOf(hub.code.orEmpty()) }
    var public by remember { mutableStateOf(false) }
    var accepted by remember { mutableStateOf(prefs.getBoolean("terms1", false)) }
    val mine = page == "mine"
    fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        note = ""
        scope.launch {
            try {
                withTimeout(120_000) { block() }
            } catch (_: TimeoutCancellationException) {
                note = "No response yet. Check My templates before retrying a submission."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                note = when (e) {
                    is IllegalArgumentException -> e.message?.takeIf { it.startsWith("Use ") ||
                        it.startsWith("Visual ") || it.startsWith("Audio ") || it.startsWith("This ") ||
                        it.startsWith("Simplify ") } ?: "This template or selection is unsupported."
                    else -> "Couldn’t complete this action. Check your connection and try again."
                }
            } finally { busy = false }
        }
    }
    fun close() { if (!busy) hub.page = null }
    fun load() = work {
        val (items, next) = TemplateStore.page(mine, cursor)
        entries = (entries + items).distinctBy { it.id }
        cursor = next
    }
    fun lookup() = work {
        val id = link.trim().removePrefix("https://hatcut-df2e4.web.app/t/")
        require(id.matches(Regex("[a-zA-Z0-9]{20}"))) { "Use the HatCut link or 20-character code." }
        entries = listOf(TemplateStore.get(id))
        cursor = null
    }
    LaunchedEffect(Unit) {
        when (page) {
            "publish" -> work {
                val path = requireNotNull(hub.project)
                draft = withContext(Threads.commands) { readTemplate(path) }
            }
            "link" -> lookup()
            "gallery", "mine" -> load()
        }
    }
    BackHandler { close() }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(when (page) {
                    "account" -> "Google account"
                    "publish" -> "Share template"
                    else -> "Templates"
                }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(enabled = !busy, onClick = { close() }) { Text("Close") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (note.isNotEmpty()) Text(note, modifier = Modifier.padding(vertical = 10.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)) {
                if (page == "account") {
                    item {
                        Text(FirebaseAuth.getInstance().currentUser?.email.orEmpty(), fontWeight = FontWeight.Bold)
                        Text("Signing out leaves local projects on this phone. Anyone signed in here can open them.",
                            modifier = Modifier.padding(vertical = 12.dp))
                        OutlinedButton(enabled = !busy, onClick = { work { leaveAccount(context, false) } }) { Text("Sign out") }
                        TextButton(enabled = !busy, onClick = { confirm = "Delete account" }) { Text("Delete account") }
                        if (blocked.isNotEmpty() || hidden.isNotEmpty()) TextButton(onClick = {
                            prefs.edit().remove("blocked").remove("hidden").apply()
                            blocked = emptySet()
                            hidden = emptySet()
                        }) { Text("Unblock creators and show hidden templates") }
                    }
                } else if (page == "publish" && entries.isEmpty()) {
                    item {
                        draft?.let { recipe ->
                            TemplateCard(recipe)
                            Text("Only timing, layout and supported styling are shared. People choose their own media and audio. All titles become “Your text”. Custom fonts, LUT files and advanced effects may look different.",
                                modifier = Modifier.padding(vertical = 14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Show in public gallery", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                Switch(checked = public, enabled = !busy, onCheckedChange = { public = it })
                            }
                            Text(if (public) "Everyone signed in can find and reuse this template."
                                else "Anyone signed in with the link can reuse it and pass it on.")
                            Text("Your account ID is attached for ownership and moderation. Deleting the template disables the link. Existing copies stay on recipients’ devices.",
                                modifier = Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(accepted, onCheckedChange = { accepted = it })
                                Text("I agree to share only work I can distribute. Spam, harassment, abusive content and rights violations are prohibited. Posts may be removed and publishers blocked.",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Button(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), enabled = accepted && !busy,
                                onClick = { work {
                                    prefs.edit().putBoolean("terms1", true).apply()
                                    val result = TemplateStore.publish(recipe, public)
                                    entries = listOf(result)
                                    note = "Saved to My templates."
                                    shareTemplate(context, result)
                                } }) { Text(if (public) "Publish and share" else "Create share link") }
                        }
                    }
                } else {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(page == "gallery", { hub.show("gallery") }, { Text("Gallery") }, enabled = !busy)
                            FilterChip(mine, { hub.show("mine") }, { Text("My templates") }, enabled = !busy)
                            FilterChip(page == "link", { hub.show("link") }, { Text("Link") }, enabled = !busy)
                        }
                        if (page == "link") {
                            OutlinedTextField(link, { link = it.take(128) }, label = { Text("Link or code") },
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Button(enabled = !busy, onClick = { lookup() }) { Text("Open template") }
                        }
                    }
                    val visible = entries.filter { it.owner !in blocked && it.id !in hidden }
                    if (visible.isEmpty() && !busy) item {
                        Text(when {
                            entries.isNotEmpty() -> "These templates are hidden."
                            page == "link" -> "Paste a template link or its code."
                            else -> "No templates yet. In Projects, open a project’s menu and choose Share as template."
                        })
                        if (page == "gallery" || mine) TextButton(onClick = { load() }) { Text("Refresh") }
                    }
                    items(visible, key = { it.id }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(if (item.public) "Public · ${item.id.takeLast(6)}" else "Link only · ${item.id.takeLast(6)}",
                                    fontWeight = FontWeight.SemiBold)
                                TemplateCard(item.recipe)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(enabled = !busy, onClick = { selected = item; confirm = "Use template" }) { Text("Use") }
                                    TextButton(enabled = !busy, onClick = { shareTemplate(context, item) }) { Text("Share") }
                                    if (item.owner == uid) {
                                        TextButton(enabled = !busy, onClick = { selected = item; confirm = "Delete template" }) { Text("Delete") }
                                    } else {
                                        TextButton(enabled = !busy, onClick = { selected = item; confirm = "Report or block" }) { Text("Report / block") }
                                    }
                                }
                            }
                        }
                    }
                    if (cursor != null) item { OutlinedButton(enabled = !busy, onClick = { load() }) { Text("Load more") } }
                }
            }
        }
    }
    if (confirm == "Use template") {
        FillSlots(requireNotNull(selected).recipe, dismiss = { confirm = "" }, open = { path ->
            confirm = ""
            close()
            open(path)
        })
    } else if (confirm.isNotEmpty()) {
        val item = selected
        AlertDialog(onDismissRequest = { confirm = "" }, title = { Text(confirm) }, text = {
            when (confirm) {
                "Delete account" -> Text("Confirm your Google identity to permanently delete your HatCut account, published templates and reports. This leaves your Google account, local projects and copies others made intact.")
                "Delete template" -> Text("Remove this template and disable its link? Copies already imported stay on other devices.")
                else -> Column {
                    Text("Report this template and its creator for review, or hide this creator on this device.")
                    listOf("Spam", "Abuse", "Rights", "Other").forEach { reason ->
                        TextButton(onClick = {
                            confirm = ""
                            work {
                                val post = requireNotNull(item)
                                TemplateStore.report(post, reason.lowercase())
                                hidden = hidden + post.id
                                prefs.edit().putStringSet("hidden", hidden).apply()
                                note = "Report sent. Template hidden."
                            }
                        }) { Text("Report · $reason") }
                    }
                }
            }
        }, confirmButton = {
            TextButton(onClick = {
                when (confirm) {
                    "Delete account" -> work {
                        leaveAccount(context, true)
                        prefs.edit().clear().apply()
                    }
                    "Delete template" -> work {
                        TemplateStore.remove(requireNotNull(item))
                        entries = entries.filterNot { it.id == item.id }
                        note = "Template deleted."
                    }
                    else -> {
                        blocked = blocked + requireNotNull(item).owner
                        prefs.edit().putStringSet("blocked", blocked).apply()
                    }
                }
                confirm = ""
            }) { Text(if (confirm == "Report or block") "Block creator" else "Delete") }
        }, dismissButton = { TextButton(onClick = { confirm = "" }) { Text("Cancel") } })
    }
}

@Composable
private fun TemplateCard(recipe: TemplateRecipe) {
    Text(recipe.summary, modifier = Modifier.padding(vertical = 8.dp))
    Row(Modifier.fillMaxWidth().height(28.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        recipe.pictures.forEachIndexed { index, clip ->
            Box(Modifier.weight(clip.getDouble("duration").toFloat()).fillMaxHeight()
                .background(if (index % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary))
        }
    }
    Text("${recipe.width} × ${recipe.height} · ${recipe.fps} fps", style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 8.dp))
}
