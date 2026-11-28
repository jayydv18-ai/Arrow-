package com.yourname.arrowblast.update

enum class DistributionChannel(val label: String) {
    GOOGLE_PLAY("Google Play Store"),
    DIRECT_APK("Direct APK")
}

data class RemoteVersionInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val minSupportedVersionCode: Int = 1,
    val isMandatory: Boolean = false,
    val updatePriority: Int = 0,
    val whatsNew: List<String> = emptyList(),
    val apkDownloadUrl: String = "",
    val apkSha256: String = "",
    val playStoreUrl: String = UpdateConfig.PLAY_STORE_URL,
    val apkSizeBytes: Long = -1L
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState

    data object Checking : AppUpdateUiState

    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val channel: DistributionChannel
    ) : AppUpdateUiState

    data class UpdateAvailable(
        val currentVersionName: String,
        val currentVersionCode: Int,
        val newVersionName: String,
        val newVersionCode: Int,
        val whatsNew: List<String>,
        val isMandatory: Boolean,
        val usePlayStoreFlow: Boolean,
        val playUpdateType: Int,
        val apkDownloadUrl: String,
        val apkSha256: String,
        val playStoreUrl: String,
        val apkSizeBytes: Long = -1L
    ) : AppUpdateUiState

    data class Downloading(
        val progressPercent: Int?,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val statusText: String
    ) : AppUpdateUiState

    data class ReadyToInstall(
        val isPlayFlexible: Boolean,
        val downloadedApkPath: String? = null,
        val fallbackUrl: String? = null
    ) : AppUpdateUiState

    data class PermissionRequired(
        val pendingUpdate: UpdateAvailable,
        val message: String = "Arrow Blast requires permission to install APK updates directly without uninstalling. Please allow 'Install unknown apps' in Settings, then tap Continue."
    ) : AppUpdateUiState

    data class Error(
        val message: String,
        val retryAction: (() -> Unit)? = null
    ) : AppUpdateUiState
}

/**
 * Dependency-free JSON parser and validator for remote version manifests so
 * unit tests run identically on JVM without Android org.json stubs.
 */
object RemoteVersionParser {

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 10
    }

    fun parseSemanticVersion(versionStr: String): Triple<Int, Int, Int>? {
        val match = Regex("""(?:v)?(\d+)\.(\d+)(?:\.(\d+))?""").find(versionStr) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: 0
        val minor = match.groupValues[2].toIntOrNull() ?: 0
        val patch = match.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }?.toIntOrNull() ?: 0
        return Triple(major, minor, patch)
    }

    fun compareSemanticVersions(v1: String, v2: String): Int {
        val s1 = parseSemanticVersion(v1) ?: return 0
        val s2 = parseSemanticVersion(v2) ?: return 0
        if (s1.first != s2.first) return s1.first.compareTo(s2.first)
        if (s1.second != s2.second) return s1.second.compareTo(s2.second)
        return s1.third.compareTo(s2.third)
    }

    fun isUpdateNeeded(
        currentVersionCode: Int,
        remote: RemoteVersionInfo,
        currentVersionName: String = ""
    ): Boolean {
        if (remote.latestVersionCode > currentVersionCode) return true
        if (remote.latestVersionCode == currentVersionCode && currentVersionName.isNotBlank() && remote.latestVersionName.isNotBlank()) {
            return compareSemanticVersions(remote.latestVersionName, currentVersionName) > 0
        }
        return false
    }

    fun isMandatoryUpdate(currentVersionCode: Int, remote: RemoteVersionInfo): Boolean {
        return remote.isMandatory || currentVersionCode < remote.minSupportedVersionCode
    }

    fun parseGitHubRelease(
        json: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): RemoteVersionInfo? {
        return runCatching {
            val root = parseMap(json) ?: return null
            val tagName = (root["tag_name"] as? String).orEmpty()
            val releaseName = (root["name"] as? String).orEmpty()
            val body = (root["body"] as? String).orEmpty()

            // 1. Extract Version Name
            val semVerMatch = Regex("""(?:[vV]|version|\b)(\d+\.\d+(?:\.\d+)?)""").find(tagName.ifEmpty { releaseName })
                ?: Regex("""(?:[vV]|version|\b)(\d+\.\d+(?:\.\d+)?)""").find(body)
            val latestVersionName = semVerMatch?.groupValues?.get(1) ?: tagName.removePrefix("v").ifEmpty { "Latest" }

            // 2. Extract Version Code
            val versionCodeMatch = Regex("""versionCode\s*[:=]?\s*(\d+)""", RegexOption.IGNORE_CASE).find(body)
            val explicitVersionCode = versionCodeMatch?.groupValues?.get(1)?.toIntOrNull()

            val latestVersionCode = when {
                explicitVersionCode != null -> explicitVersionCode
                compareSemanticVersions(latestVersionName, currentVersionName) > 0 -> {
                    val semVer = parseSemanticVersion(latestVersionName)
                    if (semVer != null) {
                        val computed = semVer.first * 10000 + semVer.second * 100 + semVer.third
                        maxOf(currentVersionCode + 1, computed)
                    } else {
                        currentVersionCode + 1
                    }
                }
                else -> currentVersionCode
            }

            // 3. Extract Min Supported Version & Mandatory flag
            val minVersionMatch = Regex("""min(?:imum)?\s*supported\s*version(?:Code)?\s*[:=]?\s*(\d+)""", RegexOption.IGNORE_CASE).find(body)
            val minSupportedVersion = minVersionMatch?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val isMandatory = body.contains("[mandatory]", ignoreCase = true) ||
                    Regex("""mandatory\s*[:=]?\s*true""", RegexOption.IGNORE_CASE).containsMatchIn(body)

            // 4. Extract APK Asset (prioritizing release APK over debug APK)
            val assets = root["assets"] as? List<*>
            var chosenApkUrl = ""
            var chosenSha256 = ""
            var chosenSize = -1L

            if (assets != null) {
                val apkAssets = mutableListOf<Map<String, Any?>>()
                for (a in assets) {
                    @Suppress("UNCHECKED_CAST")
                    val assetMap = a as? Map<String, Any?> ?: continue
                    val name = (assetMap["name"] as? String).orEmpty()
                    val downloadUrl = (assetMap["browser_download_url"] as? String).orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && isValidHttpsUrl(downloadUrl)) {
                        apkAssets.add(assetMap)
                    }
                }

                // Score APKs: prioritize release over debug
                val sortedApks = apkAssets.sortedWith(
                    compareByDescending<Map<String, Any?>> { map ->
                        val name = (map["name"] as? String).orEmpty().lowercase()
                        var score = 0
                        if (name.contains("release")) score += 100
                        if (!name.contains("debug")) score += 50
                        score
                    }.thenBy { (it["size"] as? Number)?.toLong() ?: Long.MAX_VALUE }
                )

                val bestAsset = sortedApks.firstOrNull()
                if (bestAsset != null) {
                    chosenApkUrl = (bestAsset["browser_download_url"] as? String).orEmpty()
                    chosenSize = (bestAsset["size"] as? Number)?.toLong() ?: -1L
                    val digest = (bestAsset["digest"] as? String).orEmpty()
                    if (digest.startsWith("sha256:", ignoreCase = true)) {
                        chosenSha256 = digest.substringAfter(":").trim()
                    }
                }
            }

            // Fallback SHA-256 from release body if not in asset metadata
            if (chosenSha256.isEmpty()) {
                val shaMatch = Regex("""(?:SHA-?256|checksum)\s*[:=]?\s*([a-fA-F0-9]{64})""", RegexOption.IGNORE_CASE).find(body)
                if (shaMatch != null) {
                    chosenSha256 = shaMatch.groupValues[1].lowercase()
                }
            }

            // 5. Parse Release Notes / What's New bullet points
            val whatsNew = body.lines()
                .map { it.trim() }
                .filter { line ->
                    (line.startsWith("-") || line.startsWith("*") || line.matches(Regex("""^\d+\..*"""))) &&
                            !line.contains("Package ID", ignoreCase = true) &&
                            !line.contains("versionCode", ignoreCase = true) &&
                            !line.contains("SHA-256", ignoreCase = true) &&
                            !line.contains("checksum", ignoreCase = true)
                }
                .map { line ->
                    line.removePrefix("-").removePrefix("*").trim()
                        .replace(Regex("""^\d+\.\s*"""), "")
                        .replace("**", "")
                }
                .filter { it.isNotBlank() }

            RemoteVersionInfo(
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                minSupportedVersionCode = minSupportedVersion,
                isMandatory = isMandatory,
                updatePriority = if (isMandatory) 5 else 3,
                whatsNew = if (whatsNew.isNotEmpty()) whatsNew else listOf(
                    "New puzzle levels and performance improvements",
                    "All 250 levels, stars, coins, and settings preserved safely"
                ),
                apkDownloadUrl = chosenApkUrl,
                apkSha256 = chosenSha256,
                playStoreUrl = UpdateConfig.OFFICIAL_RELEASES_URL,
                apkSizeBytes = chosenSize
            )
        }.getOrNull()
    }

    fun parseMap(json: String): Map<String, Any?>? {
        return runCatching {
            val parser = SimpleJsonReader(json)
            parser.skipWs()
            parser.parseObject()
        }.getOrNull()
    }

    fun parse(json: String): RemoteVersionInfo? {
        return runCatching {
            val parser = SimpleJsonReader(json)
            parser.skipWs()
            val obj = parser.parseObject()
            val versionCode = (obj["latestVersionCode"] as? Number)?.toInt() ?: return null
            val versionName = (obj["latestVersionName"] as? String)?.takeIf { it.isNotBlank() }
                ?: return null
            val minSupported = (obj["minSupportedVersionCode"] as? Number)?.toInt() ?: 1
            val mandatory = (obj["isMandatory"] as? Boolean) ?: false
            val priority = (obj["updatePriority"] as? Number)?.toInt() ?: 0
            val whatsNewRaw = obj["whatsNew"] as? List<*> ?: emptyList<Any?>()
            val whatsNew = whatsNewRaw.mapNotNull { it as? String }.filter { it.isNotBlank() }
            val apkUrl = (obj["apkDownloadUrl"] as? String)?.trim().orEmpty()
            val sha256 = (obj["apkSha256"] as? String)?.trim().orEmpty()
            val playUrl = (obj["playStoreUrl"] as? String)?.trim()
                ?.takeIf { isValidHttpsUrl(it) }
                ?: UpdateConfig.PLAY_STORE_URL

            RemoteVersionInfo(
                latestVersionCode = versionCode,
                latestVersionName = versionName,
                minSupportedVersionCode = minSupported,
                isMandatory = mandatory,
                updatePriority = priority,
                whatsNew = whatsNew,
                apkDownloadUrl = apkUrl,
                apkSha256 = sha256,
                playStoreUrl = playUrl
            )
        }.getOrNull()
    }

    private class SimpleJsonReader(private val src: String) {
        var pos = 0

        fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> { pos += 4; null }
                else -> parseNumber()
            }
        }

        fun parseObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            if (src[pos] == '{') pos++
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWs()
                val key = parseString()
                skipWs()
                if (pos < src.length && src[pos] == ':') pos++
                map[key] = parseValue()
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else {
                    if (pos < src.length && src[pos] == '}') pos++
                    break
                }
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            val list = ArrayList<Any?>()
            pos++
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else {
                    if (pos < src.length && src[pos] == ']') pos++
                    break
                }
            }
            return list
        }

        private fun parseString(): String {
            if (pos < src.length && src[pos] == '"') pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') break
                if (ch == '\\' && pos < src.length) {
                    val esc = src[pos++]
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else {
                pos += 5
                false
            }
        }

        private fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            val tok = src.substring(start, pos)
            return tok.toLongOrNull() ?: tok.toDoubleOrNull() ?: 0L
        }
    }
}
