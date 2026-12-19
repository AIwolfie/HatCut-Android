package online.aiwolfie.hatcut

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

internal interface AdPlacements {
    val privacyOptionsRequired: Boolean
    val presenting: Boolean
    fun privacyOptions()
    fun preloadExport()
    fun showAfterSave(): Boolean
    @Composable fun Banner(editor: Boolean, visible: Boolean)
}

// Absent for the local package and outside a signed-in production session.
internal val LocalAds = staticCompositionLocalOf<AdPlacements?> { null }
