package com.yourname.arrowblast.update

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.FileProvider
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.yourname.arrowblast.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume

class AppUpdateController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val appUpdateManager: AppUpdateManager? = runCatching {
        AppUpdateManagerFactory.create(context.applicationContext)
    }.getOrNull()

    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private var cachedPlayInfo: AppUpdateInfo? = null
    private var downloadJob: Job? = null
    private var isListenerRegistered: Boolean = false
    private var activeLauncher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var dismissedVersionCodeInSession: Int? = null

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val downloaded = state.bytesDownloaded()
                val total = state.totalBytesToDownload()
                val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else null
                _updateState.value = AppUpdateUiState.Downloading(
                    progressPercent = pct,
                    bytesDownloaded = downloaded,
                    totalBytes = total,
                    statusText = if (pct != null) "Downloading update ($pct%)..." else "Downloading update..."
                )
            }
            InstallStatus.DOWNLOADED -> {
                unregisterInstallListener()
                _updateState.value = AppUpdateUiState.ReadyToInstall(isPlayFlexible = true)
            }
            InstallStatus.FAILED -> {
                unregisterInstallListener()
                _updateState.value = AppUpdateUiState.Error("Update download failed. Please try again.")
            }
            InstallStatus.CANCELED -> {
                unregisterInstallListener()
                _updateState.value = AppUpdateUiState.Idle
            }
            else -> Unit
        }
    }

    init {
        cleanupOldUpdateApks()
    }

    fun attachUpdateLauncher(launcher: ActivityResultLauncher<IntentSenderRequest>?) {
        activeLauncher = launcher
    }

    fun detectDistributionChannel(): DistributionChannel {
        val installer = runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()

        return if (installer == "com.android.vending") {
            DistributionChannel.GOOGLE_PLAY
        } else {
            DistributionChannel.DIRECT_APK
        }
    }

    fun checkForUpdates(isManual: Boolean) {
        scope.launch {
            if (isManual) {
                _updateState.value = AppUpdateUiState.Checking
            }

            val channel = detectDistributionChannel()

            // 1. Check Google Play In-App Updates API first
            val playInfo = queryPlayUpdateInfo()
            if (playInfo != null) {
                cachedPlayInfo = playInfo

                if (playInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    _updateState.value = AppUpdateUiState.ReadyToInstall(isPlayFlexible = true)
                    return@launch
                }

                if (playInfo.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                    val launcher = activeLauncher
                    if (launcher != null && playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                        runCatching {
                            appUpdateManager?.startUpdateFlowForResult(
                                playInfo,
                                launcher,
                                AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                            )
                        }
                    }
                    return@launch
                }

                if (playInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    val remoteMeta = if (UpdateConfig.isRemoteEndpointConfigured()) {
                        fetchRemoteVersionInfo()
                    } else null

                    val priority = maxOf(playInfo.updatePriority(), remoteMeta?.updatePriority ?: 0)
                    val mandatory = (remoteMeta?.let { RemoteVersionParser.isMandatoryUpdate(BuildConfig.VERSION_CODE, it) } == true) ||
                        priority >= UpdateConfig.IMMEDIATE_PRIORITY_THRESHOLD

                    val useImmediate = mandatory && playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    val playType = if (useImmediate) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE

                    val availableCode = playInfo.availableVersionCode()
                    if (!isManual && !mandatory && dismissedVersionCodeInSession == availableCode) {
                        return@launch
                    }

                    if (playInfo.isUpdateTypeAllowed(playType) || playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) || playInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) {
                        val versionName = remoteMeta?.takeIf { it.latestVersionCode >= availableCode }?.latestVersionName
                            ?: "Build $availableCode"
                        val notes = remoteMeta?.whatsNew?.takeIf { it.isNotEmpty() }
                            ?: listOf(
                                "New puzzle levels and performance improvements",
                                "Your progress, stars, and settings stay saved automatically"
                            )

                        _updateState.value = AppUpdateUiState.UpdateAvailable(
                            currentVersionName = BuildConfig.VERSION_NAME,
                            currentVersionCode = BuildConfig.VERSION_CODE,
                            newVersionName = versionName,
                            newVersionCode = availableCode,
                            whatsNew = notes,
                            isMandatory = mandatory,
                            usePlayStoreFlow = true,
                            playUpdateType = if (playInfo.isUpdateTypeAllowed(playType)) playType else AppUpdateType.FLEXIBLE,
                            apkDownloadUrl = remoteMeta?.apkDownloadUrl.orEmpty(),
                            apkSha256 = remoteMeta?.apkSha256.orEmpty(),
                            playStoreUrl = remoteMeta?.playStoreUrl ?: UpdateConfig.PLAY_STORE_URL
                        )
                        return@launch
                    }
                }
            }

            // 2. Check Remote HTTPS Version JSON endpoint (for Direct APK or Play fallback notice)
            if (UpdateConfig.isRemoteEndpointConfigured()) {
                val remote = fetchRemoteVersionInfo()
                if (remote == null) {
                    if (isManual) {
                        _updateState.value = AppUpdateUiState.Error(
                            "Unable to reach update server. Check your internet connection."
                        )
                    }
                    return@launch
                }

                if (RemoteVersionParser.isUpdateNeeded(BuildConfig.VERSION_CODE, remote)) {
                    val mandatory = RemoteVersionParser.isMandatoryUpdate(BuildConfig.VERSION_CODE, remote)
                    if (!isManual && !mandatory && dismissedVersionCodeInSession == remote.latestVersionCode) {
                        return@launch
                    }
                    val notes = remote.whatsNew.ifEmpty {
                        listOf("New features, levels, and stability improvements")
                    }
                    _updateState.value = AppUpdateUiState.UpdateAvailable(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        newVersionName = remote.latestVersionName,
                        newVersionCode = remote.latestVersionCode,
                        whatsNew = notes,
                        isMandatory = mandatory,
                        usePlayStoreFlow = channel == DistributionChannel.GOOGLE_PLAY && !RemoteVersionParser.isValidHttpsUrl(remote.apkDownloadUrl),
                        playUpdateType = if (mandatory) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE,
                        apkDownloadUrl = remote.apkDownloadUrl,
                        apkSha256 = remote.apkSha256,
                        playStoreUrl = remote.playStoreUrl
                    )
                    return@launch
                }
            }

            // 3. Up to date
            if (isManual) {
                _updateState.value = AppUpdateUiState.UpToDate(
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    channel = channel
                )
            } else {
                _updateState.value = AppUpdateUiState.Idle
            }
        }
    }

    fun startSelectedUpdate(available: AppUpdateUiState.UpdateAvailable) {
        if (available.usePlayStoreFlow && cachedPlayInfo != null && activeLauncher != null) {
            val info = cachedPlayInfo ?: return
            val launcher = activeLauncher ?: return
            val manager = appUpdateManager ?: return

            if (available.playUpdateType == AppUpdateType.FLEXIBLE) {
                registerInstallListener()
            }
            val started = runCatching {
                manager.startUpdateFlowForResult(
                    info,
                    launcher,
                    AppUpdateOptions.newBuilder(available.playUpdateType).build()
                )
            }.getOrDefault(false)

            if (!started) {
                unregisterInstallListener()
                openExternalUrl(available.playStoreUrl)
                _updateState.value = AppUpdateUiState.Idle
            }
            return
        }

        // Direct APK / HTTPS URL flow
        val targetUrl = when {
            RemoteVersionParser.isValidHttpsUrl(available.apkDownloadUrl) -> available.apkDownloadUrl
            RemoteVersionParser.isValidHttpsUrl(available.playStoreUrl) -> available.playStoreUrl
            RemoteVersionParser.isValidHttpsUrl(UpdateConfig.OFFICIAL_RELEASES_URL) -> UpdateConfig.OFFICIAL_RELEASES_URL
            else -> UpdateConfig.PLAY_STORE_URL
        }

        // Only use in-app APK file installer if this sideload build explicitly declares REQUEST_INSTALL_PACKAGES.
        // Play Store compliant builds stay free of REQUEST_INSTALL_PACKAGES and hand off to HTTPS browser/Play Store.
        if (RemoteVersionParser.isValidHttpsUrl(available.apkDownloadUrl) && hasInstallPermissionInManifest()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                _updateState.value = AppUpdateUiState.Error(
                    "Allow 'Install unknown apps' in Settings, then tap Update again."
                )
                return
            }
            downloadApkWithProgress(
                url = available.apkDownloadUrl,
                versionCode = available.newVersionCode,
                expectedSha256 = available.apkSha256
            )
        } else {
            openExternalUrl(targetUrl)
            _updateState.value = AppUpdateUiState.Idle
        }
    }

    fun completePlayFlexibleUpdate() {
        appUpdateManager?.completeUpdate()
    }

    fun installDownloadedApk(apkPath: String) {
        val file = File(apkPath)
        if (!file.exists()) {
            _updateState.value = AppUpdateUiState.Error("Downloaded update file was not found.")
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            _updateState.value = AppUpdateUiState.Error("Could not launch Android Package Installer.")
        }
    }

    fun handlePlayActivityResult(resultCode: Int) {
        if (resultCode != android.app.Activity.RESULT_OK) {
            unregisterInstallListener()
            val cur = _updateState.value
            if (cur is AppUpdateUiState.UpdateAvailable && cur.isMandatory) {
                // Re-present mandatory prompt if user cancelled
                return
            }
            _updateState.value = AppUpdateUiState.Idle
        }
    }

    fun dismissNotice() {
        val cur = _updateState.value
        if (cur is AppUpdateUiState.UpdateAvailable) {
            if (cur.isMandatory) return
            dismissedVersionCodeInSession = cur.newVersionCode
        }
        if (cur is AppUpdateUiState.Downloading) return
        _updateState.value = AppUpdateUiState.Idle
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _updateState.value = AppUpdateUiState.Idle
    }

    fun release() {
        downloadJob?.cancel()
        unregisterInstallListener()
    }

    private fun downloadApkWithProgress(url: String, versionCode: Int, expectedSha256: String) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            _updateState.value = AppUpdateUiState.Downloading(
                progressPercent = 0,
                bytesDownloaded = 0L,
                totalBytes = -1L,
                statusText = "Connecting to HTTPS download server..."
            )

            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                    val outFile = File(dir, "arrowblast-v$versionCode.apk")
                    if (outFile.exists()) outFile.delete()

                    val conn = (URL(url).openConnection() as HttpsURLConnection).apply {
                        connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
                        readTimeout = UpdateConfig.READ_TIMEOUT_MS
                        instanceFollowRedirects = true
                        requestMethod = "GET"
                    }

                    try {
                        val code = conn.responseCode
                        if (code !in 200..299) {
                            error("Server returned HTTP $code")
                        }
                        if (!conn.url.protocol.equals("https", ignoreCase = true)) {
                            error("Insecure redirect blocked")
                        }

                        val total = conn.contentLengthLong
                        val digest = if (expectedSha256.isNotBlank()) MessageDigest.getInstance("SHA-256") else null
                        val buf = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastUiUpdateMs = 0L

                        BufferedInputStream(conn.inputStream).use { input ->
                            FileOutputStream(outFile).use { output ->
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    output.write(buf, 0, n)
                                    digest?.update(buf, 0, n)
                                    downloaded += n

                                    val nowMs = System.currentTimeMillis()
                                    if (nowMs - lastUiUpdateMs >= 120L) {
                                        lastUiUpdateMs = nowMs
                                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else null
                                        _updateState.value = AppUpdateUiState.Downloading(
                                            progressPercent = pct,
                                            bytesDownloaded = downloaded,
                                            totalBytes = total,
                                            statusText = if (pct != null) "Downloading APK ($pct%)..." else "Downloading APK..."
                                        )
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (digest != null) {
                            val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                            if (!actualHex.equals(expectedSha256.trim(), ignoreCase = true)) {
                                outFile.delete()
                                error("APK checksum verification failed")
                            }
                        }

                        outFile.absolutePath
                    } finally {
                        conn.disconnect()
                    }
                }
            }

            result.onSuccess { path ->
                _updateState.value = AppUpdateUiState.ReadyToInstall(
                    isPlayFlexible = false,
                    downloadedApkPath = path
                )
            }.onFailure { err ->
                _updateState.value = AppUpdateUiState.Error(
                    err.message ?: "Failed to download update APK."
                )
            }
        }
    }

    private suspend fun queryPlayUpdateInfo(): AppUpdateInfo? {
        val manager = appUpdateManager ?: return null
        return suspendCancellableCoroutine { cont ->
            runCatching {
                manager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        if (cont.isActive) cont.resume(info)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private suspend fun fetchRemoteVersionInfo(): RemoteVersionInfo? = withContext(Dispatchers.IO) {
        val urlStr = UpdateConfig.REMOTE_VERSION_JSON_URL
        if (RemoteVersionParser.isValidHttpsUrl(urlStr)) {
            val res = fetchJsonFromUrl(urlStr)
            if (res != null) return@withContext res
        }

        // Fallback to official GitHub Releases API
        if (UpdateConfig.GITHUB_OWNER.isNotBlank() && UpdateConfig.GITHUB_REPO.isNotBlank()) {
            val apiUrl = "https://api.github.com/repos/${UpdateConfig.GITHUB_OWNER}/${UpdateConfig.GITHUB_REPO}/releases/latest"
            val res = fetchGitHubReleaseFromApi(apiUrl = apiUrl)
            if (res != null) return@withContext res
        }

        return@withContext null
    }

    private fun fetchJsonFromUrl(urlStr: String): RemoteVersionInfo? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpsURLConnection).apply {
                connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
                readTimeout = UpdateConfig.READ_TIMEOUT_MS
                requestMethod = "GET"
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                if (!conn.url.protocol.equals("https", ignoreCase = true)) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                RemoteVersionParser.parse(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchGitHubReleaseFromApi(apiUrl: String): RemoteVersionInfo? {
        return runCatching {
            val conn = (URL(apiUrl).openConnection() as HttpsURLConnection).apply {
                connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
                readTimeout = UpdateConfig.READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                instanceFollowRedirects = true
            }
            try {
                val code = conn.responseCode
                if (code == 404) {
                    return@runCatching RemoteVersionInfo(
                        latestVersionCode = BuildConfig.VERSION_CODE,
                        latestVersionName = BuildConfig.VERSION_NAME,
                        minSupportedVersionCode = 1,
                        isMandatory = false,
                        updatePriority = 0,
                        whatsNew = emptyList(),
                        apkDownloadUrl = "",
                        apkSha256 = "",
                        playStoreUrl = UpdateConfig.OFFICIAL_RELEASES_URL
                    )
                }
                if (code != HttpURLConnection.HTTP_OK) return@runCatching null
                if (!conn.url.protocol.equals("https", ignoreCase = true)) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }

                val root = RemoteVersionParser.parseMap(body) ?: return@runCatching null
                val tagName = (root["tag_name"] as? String) ?: "v1.0.0"
                val name = (root["name"] as? String) ?: tagName
                val releaseBody = (root["body"] as? String) ?: "New update available on GitHub."

                val versionCode = extractVersionCodeFromTag(tagName)
                val versionName = tagName.removePrefix("v").removePrefix("debug-apk-build-")

                var apkUrl = ""
                val assets = root["assets"] as? List<*>
                if (assets != null) {
                    for (a in assets) {
                        val assetMap = a as? Map<*, *> ?: continue
                        val assetName = (assetMap["name"] as? String).orEmpty()
                        val downloadUrl = (assetMap["browser_download_url"] as? String).orEmpty()
                        if (assetName.endsWith(".apk", ignoreCase = true) && RemoteVersionParser.isValidHttpsUrl(downloadUrl)) {
                            apkUrl = downloadUrl
                            break
                        }
                    }
                }
                if (apkUrl.isBlank()) {
                    apkUrl = UpdateConfig.OFFICIAL_RELEASES_URL
                }

                val whatsNew = releaseBody.lines().map { it.trim().removePrefix("-").trim() }.filter { it.isNotBlank() }

                RemoteVersionInfo(
                    latestVersionCode = versionCode,
                    latestVersionName = versionName.ifBlank { "Latest" },
                    minSupportedVersionCode = 1,
                    isMandatory = false,
                    updatePriority = 3,
                    whatsNew = if (whatsNew.isNotEmpty()) whatsNew else listOf(name, "Bug fixes and 250 level additions"),
                    apkDownloadUrl = apkUrl,
                    apkSha256 = "",
                    playStoreUrl = UpdateConfig.OFFICIAL_RELEASES_URL
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun extractVersionCodeFromTag(tag: String): Int {
        val parts = tag.split("-")
        for (p in parts) {
            val num = p.toIntOrNull()
            if (num != null && num > 0 && num < 10000) return num
        }
        return BuildConfig.VERSION_CODE + 1
    }

    private fun hasInstallPermissionInManifest(): Boolean {
        return runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            pkgInfo.requestedPermissions?.contains(Manifest.permission.REQUEST_INSTALL_PACKAGES) == true
        }.getOrDefault(false)
    }

    private fun openExternalUrl(url: String) {
        if (!RemoteVersionParser.isValidHttpsUrl(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun registerInstallListener() {
        if (!isListenerRegistered) {
            runCatching {
                appUpdateManager?.registerListener(installStateListener)
                isListenerRegistered = true
            }
        }
    }

    private fun unregisterInstallListener() {
        if (isListenerRegistered) {
            runCatching {
                appUpdateManager?.unregisterListener(installStateListener)
            }
            isListenerRegistered = false
        }
    }

    private fun cleanupOldUpdateApks() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "updates")
                if (dir.exists()) {
                    dir.listFiles()?.forEach { f ->
                        if (f.isFile && f.name.endsWith(".apk")) f.delete()
                    }
                }
            }
        }
    }
}
