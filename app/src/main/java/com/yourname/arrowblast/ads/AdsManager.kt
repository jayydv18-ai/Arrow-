package com.yourname.arrowblast.ads

import android.app.Activity
import android.content.Context
import android.view.View
import kotlinx.coroutines.flow.StateFlow

sealed interface AdState {
    data object Idle : AdState
    data object Ready : AdState
    data object Loading : AdState
    data class ShowingFakeTestAd(val secondsLeft: Int) : AdState
}

interface AdsManager {
    val adState: StateFlow<AdState>
    val isRewardedAdReady: Boolean
    val isInterstitialAdReady: Boolean

    fun initialize(context: Context)
    fun preloadRewarded()
    fun preloadInterstitial()
    fun showRewardedAd(
        activity: Activity?,
        onRewarded: () -> Unit,
        onUnavailable: (String) -> Unit
    )
    fun showInterstitialAd(
        activity: Activity?,
        onDismissed: () -> Unit
    )
    fun shouldShowInterstitial(): Boolean
    fun recordLevelCompleted()
    fun createBannerView(activity: Activity?): View?
}
