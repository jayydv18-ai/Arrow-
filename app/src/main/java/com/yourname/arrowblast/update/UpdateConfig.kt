package com.yourname.arrowblast.update

import com.yourname.arrowblast.BuildConfig

/**
 * Single centralized configuration for Arrow Blast's In-App Update system.
 *
 * Update channels supported automatically:
 * 1. Google Play Store (com.android.vending): Uses Google Play In-App Updates API
 *    (Flexible & Immediate flows) directly inside the app.
 * 2. Direct HTTPS APK distribution: Checks REMOTE_VERSION_JSON_URL over HTTPS,
 *    shows the Update Available dialog with What's New, and installs via official
 *    HTTPS link / Android Package Installer without uninstalling.
 *
 * To enable Remote Version Checks for direct APK / cross-channel What's New notes:
 * Set REMOTE_VERSION_JSON_URL to your HTTPS JSON endpoint, e.g.:
 *   "https://your-domain.com/arrowblast/version.json"
 *
 * Expected JSON format:
 * {
 *   "latestVersionCode": 3,
 *   "latestVersionName": "1.2.0",
 *   "minSupportedVersionCode": 1,
 *   "isMandatory": false,
 *   "updatePriority": 3,
 *   "whatsNew": [
 *     "Added Levels 101-125",
 *     "Improved snake exit polish & bug fixes"
 *   ],
 *   "apkDownloadUrl": "https://your-domain.com/arrowblast/arrowblast-v1.2.0.apk",
 *   "apkSha256": ""
 * }
 */
object UpdateConfig {
    const val REMOTE_VERSION_JSON_URL: String = ""
    const val PLAY_STORE_URL: String = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
    const val OFFICIAL_RELEASES_URL: String = ""

    /** Play In-App Update priority >= 4 triggers IMMEDIATE flow; otherwise FLEXIBLE flow. */
    const val IMMEDIATE_PRIORITY_THRESHOLD: Int = 4

    const val CONNECT_TIMEOUT_MS: Int = 10_000
    const val READ_TIMEOUT_MS: Int = 15_000

    fun isRemoteEndpointConfigured(): Boolean =
        REMOTE_VERSION_JSON_URL.startsWith("https://", ignoreCase = true)
}
