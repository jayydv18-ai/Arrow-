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
    val playStoreUrl: String = UpdateConfig.PLAY_STORE_URL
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
        val playStoreUrl: String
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

    data class Error(val message: String) : AppUpdateUiState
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

    fun isUpdateNeeded(currentVersionCode: Int, remote: RemoteVersionInfo): Boolean {
        return remote.latestVersionCode > currentVersionCode
    }

    fun isMandatoryUpdate(currentVersionCode: Int, remote: RemoteVersionInfo): Boolean {
        return remote.isMandatory || currentVersionCode < remote.minSupportedVersionCode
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
