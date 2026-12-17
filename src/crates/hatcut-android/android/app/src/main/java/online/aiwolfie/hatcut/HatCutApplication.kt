package online.aiwolfie.hatcut

import android.app.Application
import android.content.ComponentCallbacks2
import android.system.Os
import online.aiwolfie.hatcut.core.init
import online.aiwolfie.hatcut.core.trimMemory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class HatCutApplication : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The engine, started once per process on a background thread. */
    val engine: Deferred<Result<Unit>> by lazy {
        scope.async {
            runCatching {
                // Rust's temporary folder and home on Android are not the app's own: point them at
                // it before the library first reads them.
                Os.setenv("TMPDIR", cacheDir.absolutePath, true)
                Os.setenv("HOME", filesDir.absolutePath, true)
                File(cacheDir, "exports").mkdirs()
                init(filesDir.absolutePath, cacheDir.absolutePath)
                NativeContext.start(this@HatCutApplication)
                engineLoaded = true
            }
        }
    }

    @Volatile
    private var engineLoaded = false

    override fun onCreate() {
        super.onCreate()
        CrashReports.install(this)
    }

    private fun releaseCaches() {
        online.aiwolfie.hatcut.ui.editor.Thumbs.clear()
        online.aiwolfie.hatcut.ui.editor.panels.TileCache.clear()
        if (engineLoaded) scope.launch { runCatching { trimMemory() } }
    }

    @Deprecated("Android 14 and earlier")
    override fun onLowMemory() {
        super.onLowMemory()
        releaseCaches()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) releaseCaches()
    }
}
