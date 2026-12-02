package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AdNetworkMode(
    val title: String,
    val badge: String,
    val subtitle: String,
    val payoutNote: String
) {
    GOOGLE_ADMOB(
        title = "Google AdMob",
        badge = "Section 1 · High Fill",
        subtitle = "Official Google Mobile Ads rewarded video",
        payoutNote = "Highest global fill rate & reliable eCPM"
    ),
    UNITY_ADS(
        title = "Unity Ads",
        badge = "Section 2 · High-Yield Video",
        subtitle = "Full-screen high-eCPM video ad network",
        payoutNote = "Strong rewarded video payouts alongside AdMob"
    )
}

sealed interface AdLoadStatus {
    data object Idle : AdLoadStatus
    data object Loading : AdLoadStatus
    data object Ready : AdLoadStatus
    data class Failed(val message: String) : AdLoadStatus
}

/**
 * Dual-network Rewarded Ad manager coordinating:
 *  - Section 1: Google AdMob SDK (play-services-ads)
 *  - Section 2: Unity Ads SDK (com.unity3d.ads:unity-ads)
 *
 * Uses official test IDs by default so ads play immediately during development without policy risk.
 * Replace ADMOB_REWARDED_UNIT_ID (plus AndroidManifest APPLICATION_ID) and UNITY_GAME_ID
 * with your live publisher IDs before publishing to Google Play.
 */
class RewardedAdManager {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _googleState = MutableStateFlow<AdLoadStatus>(AdLoadStatus.Idle)
    val googleState: StateFlow<AdLoadStatus> = _googleState.asStateFlow()

    private val _unityState = MutableStateFlow<AdLoadStatus>(AdLoadStatus.Idle)
    val unityState: StateFlow<AdLoadStatus> = _unityState.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var googleAd: RewardedAd? = null

    @Volatile
    private var unityAdReady = false

    fun stateFor(network: AdNetworkMode): StateFlow<AdLoadStatus> = when (network) {
        AdNetworkMode.GOOGLE_ADMOB -> googleState
        AdNetworkMode.UNITY_ADS -> unityState
    }

    /**
     * Smart-Yield Auto Router: selects whichever network currently has a preloaded, ready video ad,
     * prioritizing Unity Ads high-eCPM video when both are ready and falling back immediately to Google AdMob.
     */
    fun pickSmartYieldNetwork(): AdNetworkMode = when {
        _unityState.value is AdLoadStatus.Ready -> AdNetworkMode.UNITY_ADS
        _googleState.value is AdLoadStatus.Ready -> AdNetworkMode.GOOGLE_ADMOB
        else -> AdNetworkMode.GOOGLE_ADMOB
    }

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (initialized) {
            if (_googleState.value !is AdLoadStatus.Ready && _googleState.value !is AdLoadStatus.Loading) {
                preload(appContext, AdNetworkMode.GOOGLE_ADMOB)
            }
            if (_unityState.value !is AdLoadStatus.Ready && _unityState.value !is AdLoadStatus.Loading) {
                preload(appContext, AdNetworkMode.UNITY_ADS)
            }
            return
        }
        initialized = true

        // 1. Initialize Google Mobile Ads SDK
        try {
            MobileAds.initialize(appContext) {
                mainHandler.post { preload(appContext, AdNetworkMode.GOOGLE_ADMOB) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "AdMob init error", e)
            _googleState.value = AdLoadStatus.Failed(e.localizedMessage ?: "Google AdMob unavailable")
        }

        // 2. Initialize Unity Ads SDK (testMode = true for safe test ads)
        try {
            if (UnityAds.isInitialized) {
                preload(appContext, AdNetworkMode.UNITY_ADS)
            } else {
                _unityState.value = AdLoadStatus.Loading
                UnityAds.initialize(
                    appContext,
                    UNITY_GAME_ID,
                    UNITY_TEST_MODE,
                    object : IUnityAdsInitializationListener {
                        override fun onInitializationComplete() {
                            Log.d(TAG, "Unity Ads initialized")
                            mainHandler.post { preload(appContext, AdNetworkMode.UNITY_ADS) }
                        }

                        override fun onInitializationFailed(
                            error: UnityAds.UnityAdsInitializationError?,
                            message: String?
                        ) {
                            Log.w(TAG, "Unity Ads init failed: $error $message")
                            _unityState.value = AdLoadStatus.Failed(
                                message?.take(120) ?: "Unity Ads failed to initialize"
                            )
                        }
                    }
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unity Ads init exception", e)
            _unityState.value = AdLoadStatus.Failed(e.localizedMessage ?: "Unity Ads unavailable")
        }
    }

    fun preload(context: Context, network: AdNetworkMode) {
        val appContext = context.applicationContext
        when (network) {
            AdNetworkMode.GOOGLE_ADMOB -> preloadGoogleAd(appContext)
            AdNetworkMode.UNITY_ADS -> preloadUnityAd(appContext)
        }
    }

    private fun preloadGoogleAd(appContext: Context) {
        if (googleAd != null) {
            _googleState.value = AdLoadStatus.Ready
            return
        }
        if (_googleState.value is AdLoadStatus.Loading) return
        _googleState.value = AdLoadStatus.Loading

        mainHandler.post {
            try {
                RewardedAd.load(
                    appContext,
                    ADMOB_REWARDED_UNIT_ID,
                    AdRequest.Builder().build(),
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            googleAd = ad
                            _googleState.value = AdLoadStatus.Ready
                        }

                        override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                            googleAd = null
                            Log.w(TAG, "AdMob failed to load: ${loadAdError.message}")
                            _googleState.value = AdLoadStatus.Failed(
                                loadAdError.message.ifBlank { "No Google ad available right now" }
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                googleAd = null
                _googleState.value = AdLoadStatus.Failed(e.localizedMessage ?: "Failed to request Google ad")
            }
        }
    }

    private fun preloadUnityAd(appContext: Context) {
        if (unityAdReady) {
            _unityState.value = AdLoadStatus.Ready
            return
        }
        if (!UnityAds.isInitialized) {
            _unityState.value = AdLoadStatus.Loading
            try {
                UnityAds.initialize(
                    appContext,
                    UNITY_GAME_ID,
                    UNITY_TEST_MODE,
                    object : IUnityAdsInitializationListener {
                        override fun onInitializationComplete() {
                            mainHandler.post { requestUnityPlacement() }
                        }

                        override fun onInitializationFailed(
                            error: UnityAds.UnityAdsInitializationError?,
                            message: String?
                        ) {
                            _unityState.value = AdLoadStatus.Failed(
                                message?.take(120) ?: "Unity Ads initialization failed"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                _unityState.value = AdLoadStatus.Failed(e.localizedMessage ?: "Unity Ads unavailable")
            }
            return
        }
        requestUnityPlacement()
    }

    private fun requestUnityPlacement() {
        _unityState.value = AdLoadStatus.Loading
        try {
            UnityAds.load(
                UNITY_PLACEMENT_ID,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        unityAdReady = true
                        _unityState.value = AdLoadStatus.Ready
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        unityAdReady = false
                        Log.w(TAG, "Unity Ads failed to load: $error $message")
                        _unityState.value = AdLoadStatus.Failed(
                            message?.take(120) ?: "No Unity video ad available right now"
                        )
                    }
                }
            )
        } catch (e: Exception) {
            unityAdReady = false
            _unityState.value = AdLoadStatus.Failed(e.localizedMessage ?: "Unity Ads request failed")
        }
    }

    fun showRewardedAd(
        activity: Activity,
        network: AdNetworkMode,
        onEarnedReward: () -> Unit,
        onDismissed: (earned: Boolean) -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        when (network) {
            AdNetworkMode.GOOGLE_ADMOB -> showGoogleAd(
                activity = activity,
                onEarnedReward = onEarnedReward,
                onDismissed = onDismissed,
                onFailedToShow = onFailedToShow
            )

            AdNetworkMode.UNITY_ADS -> showUnityAd(
                activity = activity,
                onEarnedReward = onEarnedReward,
                onDismissed = onDismissed,
                onFailedToShow = onFailedToShow
            )
        }
    }

    private fun showGoogleAd(
        activity: Activity,
        onEarnedReward: () -> Unit,
        onDismissed: (Boolean) -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        val ad = googleAd
        if (ad == null) {
            preload(activity.applicationContext, AdNetworkMode.GOOGLE_ADMOB)
            onFailedToShow("Google ad is still loading. Please tap again in a moment.")
            return
        }
        googleAd = null
        _googleState.value = AdLoadStatus.Idle

        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                // Preload the next Google ad in the background while the current ad plays
                preload(activity.applicationContext, AdNetworkMode.GOOGLE_ADMOB)
            }

            override fun onAdDismissedFullScreenContent() {
                mainHandler.post {
                    onDismissed(earned)
                    preload(activity.applicationContext, AdNetworkMode.GOOGLE_ADMOB)
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "AdMob failed to show: ${adError.message}")
                mainHandler.post {
                    onFailedToShow(adError.message.ifBlank { "Unable to show Google ad right now." })
                    preload(activity.applicationContext, AdNetworkMode.GOOGLE_ADMOB)
                }
            }
        }

        ad.show(activity) {
            earned = true
            mainHandler.post { onEarnedReward() }
        }
    }

    private fun showUnityAd(
        activity: Activity,
        onEarnedReward: () -> Unit,
        onDismissed: (Boolean) -> Unit,
        onFailedToShow: (String) -> Unit
    ) {
        if (!unityAdReady) {
            preload(activity.applicationContext, AdNetworkMode.UNITY_ADS)
            onFailedToShow("Unity video ad is still loading. Please tap again in a moment.")
            return
        }
        unityAdReady = false
        _unityState.value = AdLoadStatus.Idle

        try {
            UnityAds.show(
                activity,
                UNITY_PLACEMENT_ID,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowStart(placementId: String?) {
                        // Preload next Unity ad while current video plays
                        mainHandler.post { preload(activity.applicationContext, AdNetworkMode.UNITY_ADS) }
                    }

                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        val completed = state == UnityAds.UnityAdsShowCompletionState.COMPLETED
                        mainHandler.post {
                            if (completed) {
                                onEarnedReward()
                            }
                            onDismissed(completed)
                            preload(activity.applicationContext, AdNetworkMode.UNITY_ADS)
                        }
                    }

                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Unity Ads show failed: $error $message")
                        mainHandler.post {
                            onFailedToShow(message?.take(120) ?: "Unable to show Unity ad right now.")
                            preload(activity.applicationContext, AdNetworkMode.UNITY_ADS)
                        }
                    }
                }
            )
        } catch (e: Exception) {
            mainHandler.post {
                onFailedToShow(e.localizedMessage ?: "Unable to show Unity ad right now.")
                preload(activity.applicationContext, AdNetworkMode.UNITY_ADS)
            }
        }
    }

    companion object {
        private const val TAG = "RewardedAdManager"

        // Section 1: Official Google AdMob Test Rewarded Ad Unit ID.
        // Replace with your live AdMob Rewarded Ad Unit ID before Play Store launch.
        const val ADMOB_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

        // Section 2: Official Unity Ads Android sample Game ID + testMode enabled for development.
        // Replace UNITY_GAME_ID with your Unity Dashboard Game ID and set UNITY_TEST_MODE = false for production.
        const val UNITY_GAME_ID = "14851"
        const val UNITY_PLACEMENT_ID = "rewardedVideo"
        const val UNITY_TEST_MODE = true
    }
}
