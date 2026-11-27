package com.yourname.arrowblast.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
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

    override val isRewardedAdReady: Boolean
        get() = if (AdConfig.isPlaceholderGameId()) BuildConfig.DEBUG else rewardedLoaded

    override fun initialize(context: Context) {
        val appContext = context.applicationContext
        if (AdConfig.isPlaceholderGameId()) {
            // Do not crash when Game ID is placeholder
            if (BuildConfig.DEBUG) {
                _adState.value = AdState.Ready
            } else {
                _adState.value = AdState.Idle
            }
            return
        }

        if (initialized) return
        _adState.value = AdState.Loading
        UnityAds.initialize(
            appContext,
            AdConfig.UNITY_GAME_ID,
            AdConfig.UNITY_TEST_MODE,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    initialized = true
                    preloadRewarded()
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
    }

    override fun preloadRewarded() {
        if (AdConfig.isPlaceholderGameId() || !initialized) return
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

        if (!rewardedLoaded) {
            preloadRewarded()
            val msg = activity.getString(R.string.ad_not_available)
            onUnavailable(msg)
            return
        }

        rewardedLoaded = false
        _adState.value = AdState.Idle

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
    }
}
