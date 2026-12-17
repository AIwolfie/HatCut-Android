package online.aiwolfie.hatcut.ui.export

import android.app.Activity
import android.content.Context
import android.media.MediaCodecList
import android.media.MediaFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** The Android engine encodes MP4 with h264_mediacodec. Query actual canvas dimensions. */
internal fun videoCompatibility(width: Int, height: Int, fps: Int, kbps: Int): String? {
    val mime = MediaFormat.MIMETYPE_VIDEO_AVC
    val encoders = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { codec ->
            codec.isEncoder && codec.supportedTypes.any { it.equals(mime, ignoreCase = true) }
        }
    }.getOrNull() ?: return null // Driver query failed. Let the actual encoder try.
    if (encoders.isEmpty()) return "No H.264 video encoder is available on this device."
    val caps = encoders.mapNotNull { runCatching { it.getCapabilitiesForType(mime).videoCapabilities }.getOrNull() }
    if (caps.isEmpty()) return null
    val compatible = caps.filter { it.areSizeAndRateSupported(width, height, fps.toDouble()) }
    if (compatible.isEmpty()) return "This device cannot encode H.264 at $width × $height and $fps fps. Lower the resolution or frame rate."
    if (compatible.none { kbps * 1000 in it.bitrateRange }) {
        return "This bitrate is outside the encoder range. Choose a lower bitrate or resolution."
    }
    return null
}

internal fun reviewDue(exports: Int, last: Long, now: Long) =
    exports >= 3 && (last == 0L || now - last >= 90L * 24 * 60 * 60 * 1000)

/** Request only after publication succeeds. Play decides whether to display the review card. */
@Composable
internal fun ExportReview() {
    val activity = LocalContext.current as? Activity ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        if (activity.packageName.endsWith(".debug")) return@LaunchedEffect
        val prefs = activity.getSharedPreferences("review", Context.MODE_PRIVATE)
        val count = prefs.getInt("exports", 0) + 1
        prefs.edit().putInt("exports", count).apply()
        if (!reviewDue(count, prefs.getLong("last", 0), System.currentTimeMillis())) return@LaunchedEffect
        delay(1600)
        if (lifecycle.currentState != Lifecycle.State.RESUMED) return@LaunchedEffect
        val manager = ReviewManagerFactory.create(activity)
        val info = suspendCancellableCoroutine<com.google.android.play.core.review.ReviewInfo?> { continuation ->
            manager.requestReviewFlow().addOnCompleteListener { task ->
                continuation.resume(if (task.isSuccessful) task.result else null)
            }
        } ?: return@LaunchedEffect
        if (lifecycle.currentState == Lifecycle.State.RESUMED && !activity.isFinishing) {
            prefs.edit().putLong("last", System.currentTimeMillis()).apply()
            manager.launchReviewFlow(activity, info)
        }
    }
}
