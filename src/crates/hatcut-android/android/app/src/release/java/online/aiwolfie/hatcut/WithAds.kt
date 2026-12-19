package online.aiwolfie.hatcut

import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private object Units {
    val dashboard = if (BuildConfig.TEST_ADS) "ca-app-pub-3940256099942544/9214589741"
        else "ca-app-pub-5206879258520194/3432367449"
    val editor = if (BuildConfig.TEST_ADS) "ca-app-pub-3940256099942544/6300978111"
        else "ca-app-pub-5206879258520194/5926668845"
    val export = if (BuildConfig.TEST_ADS) "ca-app-pub-3940256099942544/1033173712"
        else "ca-app-pub-5206879258520194/8518365134"
}

@Composable
internal fun WithAds(content: @Composable () -> Unit) {
    val activity = LocalActivity.current as? ComponentActivity
    if (activity == null) {
        content()
        return
    }
    val scope = rememberCoroutineScope()
    val ads = remember(activity) { SessionAds(activity, scope) }
    DisposableEffect(ads) {
        ads.start()
        onDispose { ads.dispose() }
    }
    CompositionLocalProvider(LocalAds provides ads, content = content)
}

private class SessionAds(
    private val activity: ComponentActivity,
    private val scope: CoroutineScope,
) : AdPlacements {
    private val consent = UserMessagingPlatform.getConsentInformation(activity)
    override var privacyOptionsRequired by mutableStateOf(false)
        private set
    override var presenting by mutableStateOf(false)
        private set
    private var ready by mutableStateOf(false)
    private var initialized = false
    private var initializing = false
    private var disposed = false
    private var generation by mutableIntStateOf(0)
    private var pending = false
    private var loading = false
    private var cached: InterstitialAd? = null
    private var loadedAt = 0L

    fun start() {
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            if (!disposed) UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { refresh() }
        }, { refresh() })
    }

    private fun refresh() {
        if (disposed) return
        privacyOptionsRequired = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        ready = consent.canRequestAds() && initialized
        if (!consent.canRequestAds()) return
        if (ready) {
            if (pending) preloadExport()
        } else if (!initializing) {
            initializing = true
            scope.launch(Dispatchers.IO) {
                MobileAds.initialize(activity.applicationContext) {
                    scope.launch {
                        initialized = true
                        initializing = false
                        refresh()
                    }
                }
            }
        }
    }

    private fun invalidate() {
        generation++
        cached = null
        loading = false
        ready = false
    }

    override fun privacyOptions() {
        invalidate()
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null && !disposed) {
                Toast.makeText(activity, "Ad choices unavailable. Please try again.", Toast.LENGTH_SHORT).show()
            }
            refresh()
        }
    }

    fun dispose() {
        disposed = true
        invalidate()
    }

    private fun fresh() = cached != null && SystemClock.elapsedRealtime() - loadedAt < 55 * 60_000L

    override fun preloadExport() {
        if (disposed) return
        pending = !ready
        if (!ready || !consent.canRequestAds() || loading || fresh()) return
        cached = null
        loading = true
        val requestGeneration = generation
        InterstitialAd.load(activity, Units.export, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                if (requestGeneration != generation) return
                loading = false
                cached = ad
                loadedAt = SystemClock.elapsedRealtime()
            }
            override fun onAdFailedToLoad(error: LoadAdError) {
                if (requestGeneration == generation) loading = false
            }
        })
    }

    override fun showAfterSave(): Boolean {
        if (!ready || !fresh() || presenting || !consent.canRequestAds() || activity.isFinishing ||
            !activity.hasWindowFocus() || !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return false
        val ad = cached ?: return false
        cached = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { presenting = false }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { presenting = false }
        }
        presenting = true
        return runCatching { ad.show(activity); true }.getOrElse { presenting = false; false }
    }

    @Composable
    override fun Banner(editor: Boolean, visible: Boolean) {
        // Use a fixed, separate strip above editor controls. Dashboard space already exists.
        if (editor && LocalConfiguration.current.screenHeightDp < 700) return
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val width = maxWidth.value.toInt()
            if (width < 320) return@BoxWithConstraints
            val size = remember(editor, width) {
                if (editor) AdSize.BANNER else AdSize.getInlineAdaptiveBannerAdSize(width, 90)
            }
            // Keep the editor's hit targets fixed through ad loads, failures and temporary overlays.
            Box(Modifier.fillMaxWidth().height(if (editor) 72.dp else 90.dp), contentAlignment = Alignment.Center) {
                if (!ready) return@Box
                key(generation, width, editor) {
                    var requested by remember { mutableStateOf(false) }
                    var resumed by remember { mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
                    DisposableEffect(activity) {
                        val observer = LifecycleEventObserver { owner, _ ->
                            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                        }
                        activity.lifecycle.addObserver(observer)
                        onDispose { activity.lifecycle.removeObserver(observer) }
                    }
                    AndroidView(
                        factory = { ctx ->
                            AdView(ctx).apply {
                                adUnitId = if (editor) Units.editor else Units.dashboard
                                setAdSize(size)
                            }
                        },
                        onRelease = { it.destroy() },
                        update = { view ->
                            val show = visible && resumed && !presenting && consent.canRequestAds()
                            view.visibility = if (show) View.VISIBLE else View.INVISIBLE
                            if (show) {
                                if (!requested) {
                                    requested = true
                                    view.loadAd(AdRequest.Builder().build())
                                } else view.resume()
                            } else if (requested) view.pause()
                        },
                    )
                }
            }
        }
    }
}
