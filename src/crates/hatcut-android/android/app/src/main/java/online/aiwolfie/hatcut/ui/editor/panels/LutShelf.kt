package online.aiwolfie.hatcut.ui.editor.panels

import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import online.aiwolfie.hatcut.core.Motion
import online.aiwolfie.hatcut.core.PackageInfo
import online.aiwolfie.hatcut.engine.*
import online.aiwolfie.hatcut.ui.editor.EditorViewModel

internal const val BUILT_INS = "LUTs"
internal const val PERSONAL = "My LUTs"

@Composable
internal fun bundledAssets(): Map<String, String> {
    val assets = LocalContext.current.assets
    return produceState(emptyMap<String, String>(), assets) {
        value = withContext(Dispatchers.IO) {
            assets.list("luts").orEmpty().filter { it.endsWith(".cube", true) }.sorted()
                .associateBy { lookId(LutFiles.bundledName(it)) }
        }
    }.value
}

internal fun filterShelf(installed: List<PackageInfo>, assets: Map<String, String>): List<PackageInfo> {
    val filters = installed.map { p ->
        when {
            p.id in assets || p.id.startsWith("user.hatcut-pack-") ->
                p.copy(category = BUILT_INS, name = p.name.removePrefix("HatCut Pack "))
            p.id.startsWith("user.") -> p.copy(category = PERSONAL)
            else -> p
        }
    }
    val byId = filters.associateBy { it.id }
    val bundled = assets.map { (id, asset) ->
        byId[id] ?: PackageInfo(id, asset.dropLast(5), "filter", BUILT_INS, emptyList(), "", emptyList())
    }
    return filters.filter { it.id !in assets } + bundled
}

// All bundled tiles use the same source frame while comparing looks at a given playhead.
@Composable
internal fun lutSource(vm: EditorViewModel): Bitmap? {
    val session = vm.session ?: return null
    val t = vm.timeline ?: return null
    val at = vm.playhead / 500_000 * 500_000
    return produceState<Bitmap?>(null, session, at) {
        val short = minOf(t.width, t.height).toInt().coerceAtLeast(1)
        val w = (160 * t.width.toInt() / short).coerceIn(2, 1280).toUInt()
        val h = (160 * t.height.toInt() / short).coerceIn(2, 1280).toUInt()
        value = withContext(Threads.thumbnails) {
            val frame = runCatching { session.frame(at, w, h, Motion.STILL).toBitmap() }.getOrNull() ?: vm.lastFrame
            frame?.let { ThumbnailUtils.extractThumbnail(it, 160, 160) }
        }
    }.value
}

private val tables by lazy { LruCache<String, LutThumbnail>(24) }
private val workers = Dispatchers.Default.limitedParallelism(2)

@Composable
internal fun lutPicture(source: Bitmap?, asset: String): Bitmap? {
    val assets = LocalContext.current.assets
    return key(asset) {
        produceState<Bitmap?>(null, source) {
            if (source == null) return@produceState
            value = withContext(workers) {
                runCatching {
                    val table = tables.get(asset) ?: assets.open("luts/$asset").bufferedReader()
                        .use { LutThumbnail.read(it) }.also { tables.put(asset, it) }
                    val pixels = IntArray(source.width * source.height)
                    source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
                    for (i in pixels.indices) pixels[i] = table.map(pixels[i])
                    Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
                }.getOrNull()
            }
        }.value
    }
}
