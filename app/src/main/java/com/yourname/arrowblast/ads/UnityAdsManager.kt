package com.yourname.arrowblast.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize
import com.yourname.arrowblast.BuildConfig
import com.yourname.arrowblast.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UnityAdsManager : AdsManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _adState = MutableStateFlow<AdState>(AdState.Idle)
    override val adState: StateFlow<AdState> = _adState.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var rewardedLoaded = false

    @Volatile
    private var interstitialLoaded = false

    private var lastInterstitialTimeMs: Long = 0L
    private var levelsCompletedSinceLastAd: Int = 0

    // Strong global reference prevents garbage collection crashes from native callbacks
    private val bannerListener = object : BannerView.IListener {
        override fun onBannerLoaded(bannerView: BannerView?) = Unit
        override fun onBannerClick(bannerView: BannerView?) = Unit
        override fun onBannerFailedToLoad(
            bannerView: BannerView?,
            errorInfo: BannerErrorInfo?
        ) = Unit
        override fun onBannerLeftApplication(bannerView: BannerView?) = Unit
        override fun onBannerShown(bannerView: BannerView?) = Unit
    }

    companion object {
        private const val MIN_INTERSTITIAL_COOLDOWN_MS = 45_000L
        private const val MIN_LEVELS_BETWEEN_INTERSTITIALS = 2
    }

    override val isRewardedAdReady: Boolean
        get() = if (AdConfig.isPlaceholderGameId()) BuildConfig.DEBUG else rewardedLoaded

    override val isInterstitialAdReady: Boolean
        get() = if (AdConfig.isPlaceholderGameId()) BuildConfig.DEBUG else interstitialLoaded

    override fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (AdConfig.isPlaceholderGameId()) {
            if (BuildConfig.DEBUG) {
                _adState.value = AdState.Ready
            } else {
                _adState.value = AdState.Idle
            }
            return
        }

        if (initialized || UnityAds.isInitialized) {
            initialized = true
            preloadRewarded()
            preloadInterstitial()
            return
        }

        runCatching {
            _adState.value = AdState.Loading
            UnityAds.initialize(
                appContext,
                AdConfig.UNITY_GAME_ID,
                AdConfig.UNITY_TEST_MODE,
                object : IUnityAdsInitializationListener {
                    override fun onInitializationComplete() {
                        initialized = true
                        preloadRewarded()
                        preloadInterstitial()
                    }

                    override fun onInitializationFailed(
                        error: UnityAds.UnityAdsInitializationError?,
                        message: String?
                    ) {
                        initialized = false
                        _adState.value = AdState.Idle
                    }
                }
            )
        }.onFailure {
            initialized = false
            _adState.value = AdState.Idle
        }
    }

    override fun preloadRewarded() {
        if (AdConfig.isPlaceholderGameId() || !UnityAds.isInitialized) return
        runCatching {
            _adState.value = AdState.Loading
            UnityAds.load(
                AdConfig.UNITY_REWARDED_PLACEMENT,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        rewardedLoaded = true
                        _adState.value = AdState.Ready
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        rewardedLoaded = false
                        _adState.value = AdState.Idle
                    }
                }
            )
        }.onFailure {
            rewardedLoaded = false
            _adState.value = AdState.Idle
        }
    }

    override fun preloadInterstitial() {
        if (AdConfig.isPlaceholderGameId() || !UnityAds.isInitialized) return
        runCatching {
            UnityAds.load(
                AdConfig.UNITY_INTERSTITIAL_PLACEMENT,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        interstitialLoaded = true
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        interstitialLoaded = false
                    }
                }
            )
        }.onFailure {
            interstitialLoaded = false
        }
    }

    override fun showRewardedAd(
        activity: Activity?,
        onRewarded: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (AdConfig.isPlaceholderGameId()) {
            if (BuildConfig.DEBUG) {
                if (_adState.value is AdState.ShowingFakeTestAd) return
                scope.launch {
                    for (sec in 3 downTo 1) {
                        _adState.value = AdState.ShowingFakeTestAd(sec)
                        delay(1000L)
                    }
                    _adState.value = AdState.Ready
                    onRewarded()
                }
            } else {
                val msg = activity?.getString(R.string.ads_not_set_up) ?: "Ads not set up yet"
                activity?.let { act ->
                    mainHandler.post {
                        Toast.makeText(act, msg, Toast.LENGTH_SHORT).show()
                    }
                }
                onUnavailable(msg)
            }
            return
        }

        if (activity == null) {
            onUnavailable("Ad not available, try again")
            return
        }

        if (!rewardedLoaded || !UnityAds.isInitialized) {
            preloadRewarded()
            val msg = activity.getString(R.string.ad_not_available)
            onUnavailable(msg)
            return
        }

        rewardedLoaded = false
        _adState.value = AdState.Idle

        runCatching {
            UnityAds.show(
                activity,
                AdConfig.UNITY_REWARDED_PLACEMENT,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        preloadRewarded()
                        mainHandler.post {
                            onUnavailable(activity.getString(R.string.ad_not_available))
                        }
                    }

                    override fun onUnityAdsShowStart(placementId: String?) = Unit
                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        preloadRewarded()
                        mainHandler.post {
                            if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                onRewarded()
                            } else {
                                onUnavailable("Watch full ad to earn reward")
                            }
                        }
                    }
                }
            )
        }.onFailure {
            _adState.value = AdState.Idle
            preloadRewarded()
            mainHandler.post {
                onUnavailable(activity.getString(R.string.ad_not_available))
            }
        }
    }

    override fun showInterstitialAd(
        activity: Activity?,
        onDismissed: () -> Unit
    ) {
        if (AdConfig.isPlaceholderGameId()) {
            onDismissed()
            return
        }

        if (activity == null || !interstitialLoaded || !UnityAds.isInitialized) {
            preloadInterstitial()
            onDismissed()
            return
        }

        interstitialLoaded = false
        lastInterstitialTimeMs = System.currentTimeMillis()
        levelsCompletedSinceLastAd = 0

        runCatching {
            UnityAds.show(
                activity,
                AdConfig.UNITY_INTERSTITIAL_PLACEMENT,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        preloadInterstitial()
                        mainHandler.post { onDismissed() }
                    }

                    override fun onUnityAdsShowStart(placementId: String?) = Unit
                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        preloadInterstitial()
                        mainHandler.post { onDismissed() }
                    }
                }
            )
        }.onFailure {
            preloadInterstitial()
            mainHandler.post { onDismissed() }
        }
    }

    override fun shouldShowInterstitial(): Boolean {
        if (!isInterstitialAdReady || !UnityAds.isInitialized) return false
        val now = System.currentTimeMillis()
        val timePassed = (now - lastInterstitialTimeMs) >= MIN_INTERSTITIAL_COOLDOWN_MS
        val levelsPassed = levelsCompletedSinceLastAd >= MIN_LEVELS_BETWEEN_INTERSTITIALS
        return timePassed && levelsPassed
    }

    override fun recordLevelCompleted() {
        levelsCompletedSinceLastAd++
        if (!interstitialLoaded && UnityAds.isInitialized) {
            preloadInterstitial()
        }
    }

    override fun createBannerView(activity: Activity?): View? {
        if (activity == null || AdConfig.isPlaceholderGameId() || !UnityAds.isInitialized) return null
        return runCatching {
            val banner = BannerView(
                activity,
                AdConfig.UNITY_BANNER_PLACEMENT,
                UnityBannerSize(320, 50)
            )
            banner.listener = bannerListener
            banner.load()
            banner
        }.getOrNull()
    }
}
