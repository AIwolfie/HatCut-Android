package online.aiwolfie.hatcut.ui.home

import android.app.Activity
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/** Lives only on Home. Never ask for a restart over an open project or export. */
@Composable
internal fun PlayUpdates(automatic: Boolean, settings: Boolean, manualRequest: Int, message: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val manager = remember { AppUpdateManagerFactory.create(app) }
    val prefs = remember { app.getSharedPreferences("play_updates", Context.MODE_PRIVATE) }
    var offer by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var downloaded by remember { mutableStateOf(false) }
    var restartLater by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    var handled by remember { mutableIntStateOf(0) }
    var installing by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        when (it.resultCode) {
            Activity.RESULT_OK -> message("Google Play is downloading the update")
            Activity.RESULT_CANCELED -> Unit
            else -> message("Update could not start. Try again in Settings.")
        }
    }

    DisposableEffect(lifecycle, manager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumed = true
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        val listener = InstallStateUpdatedListener { state ->
            when (state.installStatus()) {
                InstallStatus.DOWNLOADED -> downloaded = true
                InstallStatus.FAILED -> {
                    downloaded = false
                    installing = false
                    message("Update failed. Try again in Settings.")
                }
                InstallStatus.CANCELED -> downloaded = false
            }
        }
        lifecycle.addObserver(observer)
        manager.registerListener(listener)
        onDispose {
            manager.unregisterListener(listener)
            lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(resumed, automatic, settings, manualRequest) {
        val manual = settings && manualRequest > handled
        if (!resumed || (!automatic && !manual)) return@LaunchedEffect
        if (manual) {
            handled = manualRequest
            restartLater = false
        }
        if (app.packageName.endsWith(".debug")) {
            if (manual) message("Updates require the Google Play version of HatCut.")
            return@LaunchedEffect
        }
        if (downloaded || offer != null) return@LaunchedEffect
        if (manual) message("Checking for updates…")
        val info = suspendCancellableCoroutine<AppUpdateInfo?> { continuation ->
            manager.appUpdateInfo.addOnCompleteListener { task ->
                continuation.resume(if (task.isSuccessful) task.result else null)
            }
        }
        when {
            info == null -> if (manual) message("Could not check for updates. Check Google Play and your connection.")
            info.installStatus() == InstallStatus.DOWNLOADED -> downloaded = true
            info.installStatus() in listOf(InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.INSTALLING) ->
                if (manual) message("Update already in progress")
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
                if (shouldOfferUpdate(info.availableVersionCode(), prefs.getInt("version", -1),
                        prefs.getLong("shown", 0), System.currentTimeMillis(), manual)) offer = info
            }
            manual && info.updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE ->
                message("HatCut is up to date")
            manual -> message("Google Play could not check for updates.")
        }
    }

    if (!resumed || installing || (!automatic && !(settings && manualRequest > 0))) return
    if (downloaded && !restartLater) {
        HomeConfirm("Your HatCut update is ready. Restart the app to install it?", "Restart",
            onDismiss = { restartLater = true }) {
            installing = true
            manager.completeUpdate().addOnFailureListener {
                installing = false
                restartLater = true
                downloaded = false
                message("Could not finish the update. Try again in Settings.")
            }
        }
    } else if (!downloaded) {
        offer?.let { info ->
            LaunchedEffect(info) {
                prefs.edit().putInt("version", info.availableVersionCode())
                    .putLong("shown", System.currentTimeMillis()).apply()
            }
            HomeConfirm("A new version of HatCut is available on Google Play.", "Update",
                onDismiss = { offer = null }) {
                offer = null
                val started = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) && runCatching {
                    manager.startUpdateFlowForResult(info, launcher,
                        AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build())
                }.getOrDefault(false)
                if (!started) {
                    val url = "https://play.google.com/store/apps/details?id=${app.packageName}"
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .onFailure { message("Open Google Play to update HatCut.") }
                }
            }
        }
    }
}
