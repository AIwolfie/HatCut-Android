package online.aiwolfie.hatcut.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import online.aiwolfie.hatcut.ui.Glyph
import online.aiwolfie.hatcut.ui.LucideIcons
import online.aiwolfie.hatcut.ui.Palette

@Composable
private fun HelpCard(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close) {
        MaterialTheme(colorScheme = darkColorScheme(primary = Palette.Accent)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Palette.Panel)
                    .verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun Action(label: String, enabled: Boolean = true, action: () -> Unit) {
    Button(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Tutorial(close: () -> Unit, create: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        Triple(LucideIcons.ImagePlus, "Start with your clips",
            "Tap New video and choose photos or clips in the order you want them. HatCut copies them into a project on your phone."),
        Triple(LucideIcons.Scissors, "Make your first cut",
            "Drag the timeline under the white line. Tap a clip and choose Split. Select the part you want to remove and tap Delete."),
        Triple(LucideIcons.Layers, "Shape an overlay",
            "Add an overlay and select it. Open Mask and choose Custom. Drag the corners to fit the image and add points along the edges for finer control."),
        Triple(LucideIcons.Download, "Save and share",
            "Your edits save automatically in Projects. To save a finished video to your gallery, choose the resolution at the top and tap Export."),
    )
    val (icon, title, hint) = pages[step]
    HelpCard(close) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("HatCut  /  ${step + 1} of ${pages.size}", color = Palette.TextSecondary, modifier = Modifier.weight(1f))
            TextButton(onClick = close) { Text(if (step == pages.lastIndex) "Close" else "Skip", color = Palette.Accent) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            pages.indices.forEach { i ->
                Spacer(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (i <= step) Palette.Accent else Palette.CardPressed))
            }
        }
        Box(Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF103238)), contentAlignment = Alignment.Center) {
            Glyph(icon, Palette.Accent, size = 52.dp)
        }
        Text(title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(hint, fontSize = 16.sp, lineHeight = 23.sp, color = Palette.TextSecondary)
        Action(if (step == pages.lastIndex) "New video" else "Next") {
            if (step == pages.lastIndex) { close(); create() } else step++
        }
        if (step > 0) TextButton(onClick = { step-- }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Back", color = Palette.Text)
        }
    }
}

@Composable
internal fun Feedback(version: String, email: String, close: () -> Unit) {
    val context = LocalContext.current
    var bug by rememberSaveable { mutableStateOf(true) }
    var body by remember { mutableStateOf("") }
    var fallback by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var include by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            online.aiwolfie.hatcut.CrashReports.read(context)
        }
    }
    val draft = body.trim() + if (bug && include && report != null) "\n\n$report" else ""
    val subject = "HatCut $version — " + if (bug) "Bug report" else "Feedback"
    HelpCard(close) {
        Text("Contact HatCut", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Report a bug", "Feedback").forEachIndexed { i, label ->
                val selected = bug == (i == 0)
                Text(label, color = if (selected) Palette.OnAccent else Color.White,
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Palette.Accent else Palette.CardPressed)
                        .clickable { bug = i == 0 }.padding(12.dp), fontSize = 14.sp)
            }
        }
        OutlinedTextField(value = body, onValueChange = { body = it.take(1200); copied = false },
            modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 7,
            placeholder = { Text(if (bug) "What did you do? What happened, and what did you expect?" else "What would you like to see in HatCut?") })
        if (bug && report != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = include, onCheckedChange = { include = it; copied = false })
                Text("Include latest crash report", color = Palette.Text, modifier = Modifier.weight(1f))
            }
            if (include) Text(report.orEmpty(), color = Palette.TextSecondary, fontSize = 12.sp)
            TextButton(onClick = {
                online.aiwolfie.hatcut.CrashReports.clear(context)
                report = null
                include = false
            }) { Text("Delete report", color = Palette.Accent) }
        }
        SelectionContainer {
            Text("To $email\nYour email app will show a draft with the app version and your message. Only details you choose are included.",
                color = Palette.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        Action("Open email draft", body.isNotBlank()) {
            val uri = Uri.parse("mailto:$email?subject=${Uri.encode(subject)}&body=${Uri.encode(draft)}")
            runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, uri)) }
                .onSuccess { close() }.onFailure { fallback = true }
        }
        if (fallback) {
            Text("No email app available. Copy your message and email it to the address above.", color = Palette.Text)
            Action(if (copied) "Copied" else "Copy message") {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("HatCut", "$subject\n$draft"))
                copied = true
            }
        }
        TextButton(onClick = close) { Text("Cancel", color = Palette.TextSecondary) }
    }
}
