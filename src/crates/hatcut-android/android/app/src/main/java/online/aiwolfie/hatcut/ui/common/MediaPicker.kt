package online.aiwolfie.hatcut.ui.common

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

enum class MediaKinds { VIDEO, IMAGE, BOTH }

internal class MediaRequest(
    val kinds: MediaKinds,
    val multiple: Boolean,
    val limit: Int,
    val onCancel: () -> Unit,
    val onPicked: (List<Uri>) -> Unit,
)

object MediaPick {
    internal var request by mutableStateOf<MediaRequest?>(null)

    fun open(
        kinds: MediaKinds,
        multiple: Boolean,
        onCancel: () -> Unit = {},
        limit: Int = 50,
        onPicked: (List<Uri>) -> Unit,
    ) {
        request = MediaRequest(kinds, multiple, limit, onCancel, onPicked)
    }
}

/** AndroidX falls back to the system document picker on devices without Photo Picker. */
@Composable
fun MediaPickerHost() {
    val req = MediaPick.request ?: return
    val context = LocalContext.current
    fun finish(uris: List<Uri>) {
        MediaPick.request = null
        // The document picker fallback can return more than the requested maximum.
        if (uris.size > req.limit) {
            android.widget.Toast.makeText(context, "Choose up to ${req.limit} items", android.widget.Toast.LENGTH_LONG).show()
            req.onCancel()
        } else if (uris.isEmpty()) req.onCancel() else req.onPicked(uris)
    }
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(req.limit)) { finish(it) }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { finish(listOfNotNull(it)) }
    LaunchedEffect(req) {
        val type = when (req.kinds) {
            MediaKinds.VIDEO -> ActivityResultContracts.PickVisualMedia.VideoOnly
            MediaKinds.IMAGE -> ActivityResultContracts.PickVisualMedia.ImageOnly
            MediaKinds.BOTH -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
        }
        try {
            if (req.multiple) many.launch(PickVisualMediaRequest(type)) else one.launch(PickVisualMediaRequest(type))
        } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(context, "No media picker available", android.widget.Toast.LENGTH_LONG).show()
            finish(emptyList())
        }
    }
}
