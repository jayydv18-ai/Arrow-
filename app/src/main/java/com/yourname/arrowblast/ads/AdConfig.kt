package com.yourname.arrowblast.ads

/**
 * Single configuration file for Unity Ads settings.
 * Replace UNITY_GAME_ID with your Android Game ID from the Unity Dashboard
 * and set UNITY_TEST_MODE = false before publishing to Google Play.
 */
object AdConfig {
    const val UNITY_GAME_ID: String = "YOUR_UNITY_GAME_ID"
    const val UNITY_REWARDED_PLACEMENT: String = "Rewarded_Android"
    const val UNITY_TEST_MODE: Boolean = true

    fun isPlaceholderGameId(): Boolean =
        UNITY_GAME_ID.isBlank() || UNITY_GAME_ID == "YOUR_UNITY_GAME_ID"
}
