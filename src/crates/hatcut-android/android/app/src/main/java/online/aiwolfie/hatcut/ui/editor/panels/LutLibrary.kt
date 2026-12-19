package online.aiwolfie.hatcut.ui.editor.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import online.aiwolfie.hatcut.core.PackageInfo
import online.aiwolfie.hatcut.engine.LutFiles
import online.aiwolfie.hatcut.engine.LutGrade
import online.aiwolfie.hatcut.engine.userMessage
import online.aiwolfie.hatcut.ui.Palette
import online.aiwolfie.hatcut.ui.editor.EditorViewModel
import kotlin.math.roundToInt

internal class LutActions(val pick: () -> Unit, val create: () -> Unit, val manage: (PackageInfo) -> Unit)

@Composable
internal fun lutActions(vm: EditorViewModel, remove: (PackageInfo) -> Unit, select: (String) -> Unit): LutActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf<PackageInfo?>(null) }
    var sending by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf<PackageInfo?>(null) }
    fun install(task: (android.app.Application) -> String) {
        creating = false
        vm.installLook(task, select)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) install { LutFiles.importFile(it, uri) }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val item = saving
        saving = null
        if (item != null && uri != null) {
            sending = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { LutFiles.export(context, item.id, uri) } }
                sending = false
                vm.message = result.exceptionOrNull()?.userMessage ?: "LUT saved"
            }
        }
    }
    fun share(item: PackageInfo) {
        sending = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { LutFiles.shareIntent(context, item.id, item.name) } }
            result.mapCatching { context.startActivity(android.content.Intent.createChooser(it, "Share LUT")) }
                .onFailure { vm.message = "Could not share the LUT" }
            sending = false
        }
    }

    managing?.let { item ->
        Dialog(onDismissRequest = { managing = null }) {
            Surface(shape = RoundedCornerShape(18.dp), color = Palette.Panel) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(item.name, color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    TextButton(onClick = { managing = null; saving = item; save.launch(item.name + ".cube") }) {
                        Text("Save .cube")
                    }
                    TextButton(onClick = { managing = null; share(item) }) { Text("Share LUT") }
                    TextButton(onClick = { managing = null; remove(item) }) { Text("Remove LUT", color = Color(0xFFFF7777)) }
                    TextButton(onClick = { managing = null }) { Text("Cancel") }
                }
            }
        }
    }
    if (creating) Dialog(onDismissRequest = { creating = false }) {
        Surface(shape = RoundedCornerShape(22.dp), color = Palette.Panel) {
            Column(Modifier.fillMaxWidth().heightIn(max = 650.dp).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Create LUT", color = Palette.Text, fontWeight = FontWeight.Bold,
                        fontSize = 21.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { creating = false }) { Text("Cancel") }
                }
                LutCreator(vm) { name, grade -> install { LutFiles.create(it, name, grade) } }
            }
        }
    }
    return LutActions(
        pick = { vm.stop(); pick.launch(arrayOf("*/*")) },
        create = { vm.stop(); creating = true },
        manage = { if (!sending) managing = it },
    )
}

@Composable
private fun ColumnScope.LutCreator(vm: EditorViewModel, save: (String, LutGrade) -> Unit) {
    var grade by remember { mutableStateOf(LutGrade()) }
    var name by remember { mutableStateOf("") }
    var original by remember { mutableStateOf(false) }
    val frame = remember { vm.lastFrame?.asImageBitmap() }
    if (frame != null) {
        Box(Modifier.fillMaxWidth().weight(0.34f).clip(RoundedCornerShape(12.dp))
            .background(Palette.Black).clickable { original = !original }) {
            Image(frame, "LUT preview", Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                colorFilter = if (original) null else ColorFilter.colorMatrix(ColorMatrix(grade.matrix())))
            Text(if (original) "Before" else "Preview", color = Palette.Text, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomStart).background(Palette.Black.copy(alpha = .65f)).padding(6.dp))
        }
    }
    Column(Modifier.weight(.66f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it.take(48) }, singleLine = true,
            label = { Text("LUT name") }, modifier = Modifier.fillMaxWidth())
        Text("Only these color controls are saved. Tap the preview to compare.", fontSize = 12.sp,
            lineHeight = 17.sp, color = Palette.TextSecondary, modifier = Modifier.padding(vertical = 8.dp))
        Control("Exposure", grade.exposure, -2f..2f) { grade = grade.copy(exposure = it) }
        Control("Contrast", grade.contrast) { grade = grade.copy(contrast = it) }
        Control("Saturation", grade.saturation) { grade = grade.copy(saturation = it) }
        Control("Warmth", grade.warmth) { grade = grade.copy(warmth = it) }
        Control("Tint", grade.tint) { grade = grade.copy(tint = it) }
        Control("Fade", grade.fade, 0f..1f) { grade = grade.copy(fade = it) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { grade = LutGrade(); original = false }) { Text("Reset") }
        Button(onClick = { save(name.trim(), grade) }, enabled = name.isNotBlank(),
            modifier = Modifier.weight(1f)) { Text("Save & apply") }
    }
}

@Composable
private fun Control(label: String, value: Float, range: ClosedFloatingPointRange<Float> = -1f..1f, change: (Float) -> Unit) {
    Row {
        Text(label, color = Palette.Text, modifier = Modifier.weight(1f))
        Text(if (label == "Exposure") "%.2f EV".format(value) else (value * 100).roundToInt().toString(), color = Palette.Accent)
    }
    Slider(value = value, onValueChange = change, valueRange = range)
}
