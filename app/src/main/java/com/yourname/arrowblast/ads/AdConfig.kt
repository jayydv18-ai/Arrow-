package com.yourname.arrowblast.ads

/**
 * Single configuration file for Unity Ads settings.
 * Android Game ID: 6171519
 * Interstitial Placement: Interstitial_Android
 * Rewarded Placement: Rewarded_Android
 * Banner Placement: Banner_Android
 */
object AdConfig {
    const val UNITY_GAME_ID: String = "6171519"
    const val UNITY_INTERSTITIAL_PLACEMENT: String = "Interstitial_Android"
    const val UNITY_REWARDED_PLACEMENT: String = "Rewarded_Android"
    const val UNITY_BANNER_PLACEMENT: String = "Banner_Android"
    const val UNITY_TEST_MODE: Boolean = false

    fun isPlaceholderGameId(): Boolean =
        UNITY_GAME_ID.isBlank() || UNITY_GAME_ID == "YOUR_UNITY_GAME_ID"
}
