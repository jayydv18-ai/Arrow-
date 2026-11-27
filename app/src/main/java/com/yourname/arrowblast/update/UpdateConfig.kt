package com.yourname.arrowblast.update

import com.yourname.arrowblast.BuildConfig

object UpdateConfig {
    // GitHub repository configuration for direct in-app updates without Google Play Console
    const val GITHUB_OWNER: String = "jayydv18"
    const val GITHUB_REPO: String = "arrowblast"
    
    // Optional direct JSON manifest URL (if empty, app automatically checks GitHub Releases API)
    const val REMOTE_VERSION_JSON_URL: String = ""
    
    const val PLAY_STORE_URL: String = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
    const val OFFICIAL_RELEASES_URL: String = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    const val IMMEDIATE_PRIORITY_THRESHOLD: Int = 4
    const val CONNECT_TIMEOUT_MS: Int = 10_000
    const val READ_TIMEOUT_MS: Int = 15_000

    fun isRemoteEndpointConfigured(): Boolean =
        REMOTE_VERSION_JSON_URL.startsWith("https://", ignoreCase = true) ||
        (GITHUB_OWNER.isNotBlank() && GITHUB_REPO.isNotBlank())
}
