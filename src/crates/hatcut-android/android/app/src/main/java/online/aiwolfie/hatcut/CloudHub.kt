package online.aiwolfie.hatcut

import androidx.compose.runtime.*

internal class CloudHub {
    var page by mutableStateOf<String?>(null)
    var project by mutableStateOf<String?>(null)
    var code by mutableStateOf<String?>(null)
    fun show(which: String, path: String? = null, link: String? = null) {
        project = path
        code = link
        page = which
    }
}

internal val LocalHub = staticCompositionLocalOf<CloudHub?> { null }
