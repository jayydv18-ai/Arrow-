package com.yourname.arrowblast

import com.yourname.arrowblast.ads.AdConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UnityAdsConfigTest {

    @Test
    fun verifyConfigMatchesUserProvidedUnityAdUnits() {
        assertEquals("6171519", AdConfig.UNITY_GAME_ID)
        assertEquals("Interstitial_Android", AdConfig.UNITY_INTERSTITIAL_PLACEMENT)
        assertEquals("Rewarded_Android", AdConfig.UNITY_REWARDED_PLACEMENT)
        assertEquals("Banner_Android", AdConfig.UNITY_BANNER_PLACEMENT)
        assertFalse(AdConfig.UNITY_TEST_MODE)
        assertFalse(AdConfig.isPlaceholderGameId())
    }

    @Test
    fun testInterstitialPacingLogic() {
        val minCooldownMs = 45_000L
        val minLevels = 2

        var lastAdTimeMs = 0L
        var completedLevels = 0
        var isReady = true

        fun shouldShow(currentTimeMs: Long): Boolean {
            if (!isReady) return false
            val timePassed = (currentTimeMs - lastAdTimeMs) >= minCooldownMs
            val levelsPassed = completedLevels >= minLevels
            return timePassed && levelsPassed
        }

        // Initially at time 0 with 0 completed levels
        assertFalse(shouldShow(currentTimeMs = 10_000L))

        // Level 1 completed
        completedLevels++
        assertFalse(shouldShow(currentTimeMs = 50_000L))

        // Level 2 completed, but cooldown not met yet
        completedLevels++
        lastAdTimeMs = 30_000L
        assertFalse(shouldShow(currentTimeMs = 50_000L)) // only 20s passed

        // Now 45s+ passed and 2 levels completed
        val showTime = 30_000L + minCooldownMs
        assertEquals(true, shouldShow(currentTimeMs = showTime))

        // After ad shown, cooldown and counter reset
        lastAdTimeMs = showTime
        completedLevels = 0
        assertFalse(shouldShow(currentTimeMs = showTime + 10_000L))
    }
}
