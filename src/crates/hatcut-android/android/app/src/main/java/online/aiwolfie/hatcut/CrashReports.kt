package online.aiwolfie.hatcut

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File

/** Store one short report. Never record exception messages, filenames, URIs or user input. */
internal object CrashReports {
    private fun file(context: Context) = File(context.noBackupFilesDir, "last-crash.txt")

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler() ?: return
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                runCatching {
                    file(context).writeText("HatCut $version · Android ${Build.VERSION.SDK_INT}\n" + crashSummary(error))
                }
            } finally {
                previous.uncaughtException(thread, error)
            }
        }
    }

    fun read(context: Context): String? {
        val saved = file(context)
        val since = context.getSharedPreferences("reports", Context.MODE_PRIVATE).getLong("cleared", 0L)
        if (Build.VERSION.SDK_INT >= 30) {
            val exit = runCatching {
                context.getSystemService(ActivityManager::class.java)
                    .getHistoricalProcessExitReasons(context.packageName, 0, 12)
                    .firstOrNull { it.timestamp > maxOf(since, saved.lastModified() + 5000) &&
                        it.reason in listOf(ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR,
                            ApplicationExitInfo.REASON_LOW_MEMORY, ApplicationExitInfo.REASON_CRASH) }
            }.getOrNull()
            if (exit != null) {
                val reason = when (exit.reason) {
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "Native crash"
                    ApplicationExitInfo.REASON_ANR -> "App stopped responding"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "Low memory"
                    else -> "App crash"
                }
                return "$reason · Android ${Build.VERSION.SDK_INT} · status ${exit.status}"
            }
        }
        return runCatching { saved.readText() }.getOrNull()
    }

    fun clear(context: Context) {
        file(context).delete()
        context.getSharedPreferences("reports", Context.MODE_PRIVATE).edit()
            .putLong("cleared", System.currentTimeMillis()).apply()
    }
}

internal fun crashSummary(error: Throwable) = buildString {
    val cause = generateSequence(error) { it.cause }.take(6).last()
    appendLine(cause.javaClass.name)
    cause.stackTrace.take(10).forEach { appendLine("${it.className}.${it.methodName}:${it.lineNumber}") }
}.take(950)
