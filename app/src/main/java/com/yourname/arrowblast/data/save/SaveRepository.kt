package com.yourname.arrowblast.data.save

import android.content.Context
import com.yourname.arrowblast.game.model.LevelRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

const val FREE_HINTS = 3
const val MAX_REVIVES_PER_LEVEL = 2

data class ActiveBoardSnapshot(
    val levelNumber: Int,
    val generatorVersion: Int,
    val removedArrowIds: List<Int>,
    val livesRemaining: Int,
    val mistakesCount: Int,
    val revivesUsed: Int,
    val elapsedSeconds: Int
)

data class PlayerSaveData(
    val highestUnlockedLevel: Int = 1,
    val totalStars: Int = 0,
    val iqScore: Int = 100,
    val hintCount: Int = FREE_HINTS,
    val winStreak: Int = 0,
    val lastCelebrationStyle: Int = -1,
    val lastDailyClaimDay: Long = -1L,
    val dailyStreakIndex: Int = 0,
    val lastWeeklyPrizeWeek: Long = -1L,
    val lastEnteredWeekId: Long = -1L,
    val qualifiedTop10LastWeek: Boolean = false,
    val completedLevels: Map<Int, LevelRecord> = emptyMap(),
    val activeBoard: ActiveBoardSnapshot? = null
)

class SaveRepository(private val saveFile: File) {

    constructor(context: Context) : this(File(context.filesDir, "arrow_blast_save.json"))

    private val mutex = Mutex()
    private val _saveState = MutableStateFlow(loadFromDiskSync())
    val saveState: StateFlow<PlayerSaveData> = _saveState.asStateFlow()

    private fun loadFromDiskSync(): PlayerSaveData {
        return runCatching {
            if (!saveFile.exists()) return PlayerSaveData()
            val text = saveFile.readText(Charsets.UTF_8)
            SaveCodec.decode(text)
        }.getOrElse {
            PlayerSaveData()
        }
    }

    suspend fun update(transform: (PlayerSaveData) -> PlayerSaveData) {
        mutex.withLock {
            val next = transform(_saveState.value)
            _saveState.value = next
            withContext(Dispatchers.IO) {
                writeAtomic(saveFile, SaveCodec.encode(next))
            }
        }
    }

    suspend fun resetAllProgress() {
        update { PlayerSaveData() }
    }

    companion object {
        fun writeAtomic(target: File, content: String) {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.tmp")
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (target.exists() && !tmp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                tmp.delete()
            } else if (!tmp.exists()) {
                // Already renamed
            } else {
                tmp.renameTo(target)
            }
        }
    }
}

/**
 * Dependency-free pure Kotlin JSON codec so SaveRepository and SaveRestoreTest
 * run identically on JVM unit tests and Android without org.json stubs.
 */
object SaveCodec {

    fun encode(data: PlayerSaveData): String {
        val sb = StringBuilder(512)
        sb.append("{\n")
        sb.append("  \"highestUnlockedLevel\": ").append(data.highestUnlockedLevel).append(",\n")
        sb.append("  \"totalStars\": ").append(data.totalStars).append(",\n")
        sb.append("  \"iqScore\": ").append(data.iqScore).append(",\n")
        sb.append("  \"hintCount\": ").append(data.hintCount).append(",\n")
        sb.append("  \"winStreak\": ").append(data.winStreak).append(",\n")
        sb.append("  \"lastCelebrationStyle\": ").append(data.lastCelebrationStyle).append(",\n")
        sb.append("  \"lastDailyClaimDay\": ").append(data.lastDailyClaimDay).append(",\n")
        sb.append("  \"dailyStreakIndex\": ").append(data.dailyStreakIndex).append(",\n")
        sb.append("  \"lastWeeklyPrizeWeek\": ").append(data.lastWeeklyPrizeWeek).append(",\n")
        sb.append("  \"lastEnteredWeekId\": ").append(data.lastEnteredWeekId).append(",\n")
        sb.append("  \"qualifiedTop10LastWeek\": ").append(data.qualifiedTop10LastWeek).append(",\n")

        sb.append("  \"completedLevels\": [")
        val sortedRecords = data.completedLevels.values.sortedBy { it.levelNumber }
        sortedRecords.forEachIndexed { idx, rec ->
            if (idx > 0) sb.append(',')
            sb.append("{\"l\":").append(rec.levelNumber)
                .append(",\"s\":").append(rec.stars)
                .append(",\"t\":").append(rec.bestTimeSeconds)
                .append(",\"c\":").append(rec.completed).append('}')
        }
        sb.append("],\n")

        sb.append("  \"activeBoard\": ")
        val ab = data.activeBoard
        if (ab == null) {
            sb.append("null\n")
        } else {
            sb.append("{")
                .append("\"levelNumber\":").append(ab.levelNumber).append(',')
                .append("\"generatorVersion\":").append(ab.generatorVersion).append(',')
                .append("\"livesRemaining\":").append(ab.livesRemaining).append(',')
                .append("\"mistakesCount\":").append(ab.mistakesCount).append(',')
                .append("\"revivesUsed\":").append(ab.revivesUsed).append(',')
                .append("\"elapsedSeconds\":").append(ab.elapsedSeconds).append(',')
                .append("\"removedArrowIds\":[").append(ab.removedArrowIds.joinToString(",")).append("]")
                .append("}\n")
        }
        sb.append('}')
        return sb.toString()
    }

    fun decode(json: String): PlayerSaveData {
        val obj = parseJsonObject(json)
        val completedRaw = obj["completedLevels"] as? List<*> ?: emptyList<Any?>()
        val completedMap = LinkedHashMap<Int, LevelRecord>(completedRaw.size)
        for (item in completedRaw) {
            val m = item as? Map<*, *> ?: continue
            val lvl = (m["l"] as? Number)?.toInt() ?: continue
            val stars = (m["s"] as? Number)?.toInt() ?: 1
            val time = (m["t"] as? Number)?.toInt() ?: 0
            val comp = (m["c"] as? Boolean) ?: true
            completedMap[lvl] = LevelRecord(lvl, stars, time, comp)
        }

        val abMap = obj["activeBoard"] as? Map<*, *>
        val activeBoard = if (abMap != null) {
            val rem = (abMap["removedArrowIds"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
            ActiveBoardSnapshot(
                levelNumber = (abMap["levelNumber"] as? Number)?.toInt() ?: 1,
                generatorVersion = (abMap["generatorVersion"] as? Number)?.toInt() ?: 1,
                removedArrowIds = rem,
                livesRemaining = (abMap["livesRemaining"] as? Number)?.toInt() ?: 3,
                mistakesCount = (abMap["mistakesCount"] as? Number)?.toInt() ?: 0,
                revivesUsed = (abMap["revivesUsed"] as? Number)?.toInt() ?: 0,
                elapsedSeconds = (abMap["elapsedSeconds"] as? Number)?.toInt() ?: 0
            )
        } else null

        return PlayerSaveData(
            highestUnlockedLevel = (obj["highestUnlockedLevel"] as? Number)?.toInt() ?: 1,
            totalStars = (obj["totalStars"] as? Number)?.toInt() ?: 0,
            iqScore = (obj["iqScore"] as? Number)?.toInt() ?: 100,
            hintCount = (obj["hintCount"] as? Number)?.toInt() ?: FREE_HINTS,
            winStreak = (obj["winStreak"] as? Number)?.toInt() ?: 0,
            lastCelebrationStyle = (obj["lastCelebrationStyle"] as? Number)?.toInt() ?: -1,
            lastDailyClaimDay = (obj["lastDailyClaimDay"] as? Number)?.toLong() ?: -1L,
            dailyStreakIndex = (obj["dailyStreakIndex"] as? Number)?.toInt() ?: 0,
            lastWeeklyPrizeWeek = (obj["lastWeeklyPrizeWeek"] as? Number)?.toLong() ?: -1L,
            lastEnteredWeekId = (obj["lastEnteredWeekId"] as? Number)?.toLong() ?: -1L,
            qualifiedTop10LastWeek = (obj["qualifiedTop10LastWeek"] as? Boolean) ?: false,
            completedLevels = completedMap,
            activeBoard = activeBoard
        )
    }

    private class JsonParser(private val src: String) {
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
                'n' -> parseNull()
                else -> parseNumber()
            }
        }

        fun parseObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // '{'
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
                val value = parseValue()
                map[key] = value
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

        fun parseArray(): List<Any?> {
            val list = ArrayList<Any?>()
            pos++ // '['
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

        fun parseString(): String {
            if (src[pos] == '"') pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') break
                if (ch == '\\' && pos < src.length) {
                    val esc = src[pos++]
                    when (esc) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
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

        fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else {
                pos += 5
                false
            }
        }

        fun parseNull(): Any? {
            pos += 4
            return null
        }

        fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull() ?: 0L
        }
    }

    private fun parseJsonObject(json: String): Map<String, Any?> {
        val parser = JsonParser(json)
        parser.skipWs()
        return parser.parseObject()
    }
}
