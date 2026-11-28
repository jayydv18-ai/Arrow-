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
const val CURRENT_SCHEMA_VERSION = 2
const val PREFS_NAME = "arrow_blast_storage"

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
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val highestUnlockedLevel: Int = 1,
    val totalStars: Int = 0,
    val coins: Int = 0,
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

class SaveRepository(
    private val saveFile: File,
    private val context: Context? = null
) {

    constructor(context: Context) : this(
        saveFile = File(context.filesDir, "arrow_blast_save.json"),
        context = context
    )

    private val backupFile = File(saveFile.parentFile ?: File("."), "${saveFile.name}.bak")
    private val sharedPrefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val mutex = Mutex()
    private val _saveState = MutableStateFlow(loadFromDiskSync())
    val saveState: StateFlow<PlayerSaveData> = _saveState.asStateFlow()

    private fun loadFromDiskSync(): PlayerSaveData {
        var fileData: PlayerSaveData? = null
        if (saveFile.exists()) {
            runCatching {
                val text = saveFile.readText(Charsets.UTF_8)
                if (text.isNotBlank()) {
                    fileData = SaveCodec.decode(text)
                }
            }
        }
        if (fileData == null && backupFile.exists()) {
            runCatching {
                val text = backupFile.readText(Charsets.UTF_8)
                if (text.isNotBlank()) {
                    fileData = SaveCodec.decode(text)
                }
            }
        }

        val prefsData = loadFromSharedPreferences()
        val merged = mergeSaveData(fileData, prefsData)

        // Upgrade legacy v1 saves to v2
        val migrated = if (merged.schemaVersion < CURRENT_SCHEMA_VERSION) {
            migrateToLatest(merged)
        } else {
            merged
        }

        // Re-persist if data was recovered or upgraded
        if (fileData != migrated || prefsData != migrated) {
            runCatching {
                val json = SaveCodec.encode(migrated)
                writeAtomic(saveFile, json)
                writeAtomic(backupFile, json)
                writeToSharedPreferences(migrated, json)
            }
        }

        return migrated
    }

    private fun loadFromSharedPreferences(): PlayerSaveData? {
        val prefs = sharedPrefs ?: return null
        val fullJson = prefs.getString("full_save_json", null)
        if (!fullJson.isNullOrBlank()) {
            val decoded = runCatching { SaveCodec.decode(fullJson) }.getOrNull()
            if (decoded != null) return decoded
        }

        val highestUnlocked = prefs.getInt("highest_unlocked_level", -1)
        if (highestUnlocked <= 0) return null

        val schemaVer = prefs.getInt("schema_version", 1)
        val stars = prefs.getInt("total_stars", 0)
        val coins = prefs.getInt("coins", stars * 15)
        val iq = prefs.getInt("iq_score", 100)
        val hints = prefs.getInt("hint_count", FREE_HINTS)
        val winStreak = prefs.getInt("win_streak", 0)
        val dailyClaim = prefs.getLong("last_daily_claim_day", -1L)
        val streakIdx = prefs.getInt("daily_streak_index", 0)
        val weeklyPrize = prefs.getLong("last_weekly_prize_week", -1L)
        val enteredWeek = prefs.getLong("last_entered_week_id", -1L)
        val top10 = prefs.getBoolean("qualified_top10", false)

        val completedJson = prefs.getString("completed_levels_json", null)
        val completedMap = if (!completedJson.isNullOrBlank()) {
            runCatching { SaveCodec.decodeCompletedLevels(completedJson) }.getOrDefault(emptyMap())
        } else emptyMap()

        return PlayerSaveData(
            schemaVersion = schemaVer,
            highestUnlockedLevel = highestUnlocked,
            totalStars = stars,
            coins = coins,
            iqScore = iq,
            hintCount = hints,
            winStreak = winStreak,
            lastDailyClaimDay = dailyClaim,
            dailyStreakIndex = streakIdx,
            lastWeeklyPrizeWeek = weeklyPrize,
            lastEnteredWeekId = enteredWeek,
            qualifiedTop10LastWeek = top10,
            completedLevels = completedMap,
            activeBoard = null
        )
    }

    private fun writeToSharedPreferences(data: PlayerSaveData, json: String) {
        val prefs = sharedPrefs ?: return
        runCatching {
            prefs.edit()
                .putInt("schema_version", data.schemaVersion)
                .putInt("highest_unlocked_level", data.highestUnlockedLevel)
                .putInt("total_stars", data.totalStars)
                .putInt("coins", data.coins)
                .putInt("iq_score", data.iqScore)
                .putInt("hint_count", data.hintCount)
                .putInt("win_streak", data.winStreak)
                .putLong("last_daily_claim_day", data.lastDailyClaimDay)
                .putInt("daily_streak_index", data.dailyStreakIndex)
                .putLong("last_weekly_prize_week", data.lastWeeklyPrizeWeek)
                .putLong("last_entered_week_id", data.lastEnteredWeekId)
                .putBoolean("qualified_top10", data.qualifiedTop10LastWeek)
                .putString("completed_levels_json", SaveCodec.encodeCompletedLevels(data.completedLevels))
                .putString("full_save_json", json)
                .putLong("last_saved_timestamp", System.currentTimeMillis())
                .apply()
        }
    }

    suspend fun update(transform: (PlayerSaveData) -> PlayerSaveData) {
        mutex.withLock {
            val current = _saveState.value
            val candidate = transform(current)
            // Non-destructive progress guard: never allow accidental regression of unlocked levels or completed levels
            val protected = candidate.copy(
                schemaVersion = CURRENT_SCHEMA_VERSION,
                highestUnlockedLevel = maxOf(current.highestUnlockedLevel, candidate.highestUnlockedLevel),
                totalStars = maxOf(current.totalStars, candidate.totalStars),
                coins = maxOf(0, candidate.coins),
                completedLevels = current.completedLevels + candidate.completedLevels
            )
            _saveState.value = protected
            withContext(Dispatchers.IO) {
                val json = SaveCodec.encode(protected)
                writeAtomic(saveFile, json)
                writeAtomic(backupFile, json)
                writeToSharedPreferences(protected, json)
            }
        }
    }

    suspend fun resetAllProgress() {
        mutex.withLock {
            val fresh = PlayerSaveData()
            _saveState.value = fresh
            withContext(Dispatchers.IO) {
                val json = SaveCodec.encode(fresh)
                writeAtomic(saveFile, json)
                writeAtomic(backupFile, json)
                writeToSharedPreferences(fresh, json)
            }
        }
    }

    companion object {
        fun mergeSaveData(a: PlayerSaveData?, b: PlayerSaveData?): PlayerSaveData {
            if (a == null && b == null) return PlayerSaveData()
            if (a == null) return b!!
            if (b == null) return a

            val mergedCompleted = HashMap<Int, LevelRecord>(maxOf(a.completedLevels.size, b.completedLevels.size))
            mergedCompleted.putAll(a.completedLevels)
            for ((lvl, rec) in b.completedLevels) {
                val existing = mergedCompleted[lvl]
                if (existing == null) {
                    mergedCompleted[lvl] = rec
                } else {
                    mergedCompleted[lvl] = LevelRecord(
                        levelNumber = lvl,
                        stars = maxOf(existing.stars, rec.stars),
                        bestTimeSeconds = if (existing.bestTimeSeconds > 0 && rec.bestTimeSeconds > 0) {
                            minOf(existing.bestTimeSeconds, rec.bestTimeSeconds)
                        } else {
                            maxOf(existing.bestTimeSeconds, rec.bestTimeSeconds)
                        },
                        completed = true
                    )
                }
            }

            val computedStars = mergedCompleted.values.sumOf { it.stars }
            val totalStars = maxOf(a.totalStars, b.totalStars, computedStars)
            val highestUnlocked = maxOf(
                a.highestUnlockedLevel,
                b.highestUnlockedLevel,
                (mergedCompleted.keys.maxOrNull() ?: 0) + 1
            ).coerceIn(1, 250)

            return PlayerSaveData(
                schemaVersion = maxOf(a.schemaVersion, b.schemaVersion),
                highestUnlockedLevel = highestUnlocked,
                totalStars = totalStars,
                coins = maxOf(a.coins, b.coins),
                iqScore = maxOf(a.iqScore, b.iqScore),
                hintCount = maxOf(a.hintCount, b.hintCount),
                winStreak = maxOf(a.winStreak, b.winStreak),
                lastCelebrationStyle = if (a.lastCelebrationStyle != -1) a.lastCelebrationStyle else b.lastCelebrationStyle,
                lastDailyClaimDay = maxOf(a.lastDailyClaimDay, b.lastDailyClaimDay),
                dailyStreakIndex = maxOf(a.dailyStreakIndex, b.dailyStreakIndex),
                lastWeeklyPrizeWeek = maxOf(a.lastWeeklyPrizeWeek, b.lastWeeklyPrizeWeek),
                lastEnteredWeekId = maxOf(a.lastEnteredWeekId, b.lastEnteredWeekId),
                qualifiedTop10LastWeek = a.qualifiedTop10LastWeek || b.qualifiedTop10LastWeek,
                completedLevels = mergedCompleted,
                activeBoard = a.activeBoard ?: b.activeBoard
            )
        }

        fun migrateToLatest(legacy: PlayerSaveData): PlayerSaveData {
            var current = legacy
            if (current.schemaVersion < 2) {
                // v1 -> v2: Add coins based on stars earned if coins == 0
                val coins = if (current.coins <= 0) current.totalStars * 15 else current.coins
                current = current.copy(schemaVersion = 2, coins = coins)
            }
            return current
        }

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
        sb.append("  \"schemaVersion\": ").append(data.schemaVersion).append(",\n")
        sb.append("  \"highestUnlockedLevel\": ").append(data.highestUnlockedLevel).append(",\n")
        sb.append("  \"totalStars\": ").append(data.totalStars).append(",\n")
        sb.append("  \"coins\": ").append(data.coins).append(",\n")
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

    fun encodeCompletedLevels(levels: Map<Int, LevelRecord>): String {
        val sb = StringBuilder(256)
        sb.append('[')
        val sorted = levels.values.sortedBy { it.levelNumber }
        sorted.forEachIndexed { idx, rec ->
            if (idx > 0) sb.append(',')
            sb.append("{\"l\":").append(rec.levelNumber)
                .append(",\"s\":").append(rec.stars)
                .append(",\"t\":").append(rec.bestTimeSeconds)
                .append(",\"c\":").append(rec.completed).append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeCompletedLevels(json: String): Map<Int, LevelRecord> {
        val parser = JsonParser(json)
        parser.skipWs()
        val list = parser.parseArray()
        val map = LinkedHashMap<Int, LevelRecord>(list.size)
        for (item in list) {
            val m = item as? Map<*, *> ?: continue
            val lvl = (m["l"] as? Number)?.toInt() ?: continue
            val stars = (m["s"] as? Number)?.toInt() ?: 1
            val time = (m["t"] as? Number)?.toInt() ?: 0
            val comp = (m["c"] as? Boolean) ?: true
            map[lvl] = LevelRecord(lvl, stars, time, comp)
        }
        return map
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

        val schemaVer = (obj["schemaVersion"] as? Number)?.toInt() ?: 1
        val stars = (obj["totalStars"] as? Number)?.toInt() ?: 0
        val rawCoins = (obj["coins"] as? Number)?.toInt()
        val coins = rawCoins ?: (stars * 15)

        return PlayerSaveData(
            schemaVersion = schemaVer,
            highestUnlockedLevel = (obj["highestUnlockedLevel"] as? Number)?.toInt() ?: 1,
            totalStars = stars,
            coins = coins,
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
