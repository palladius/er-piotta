package org.carlessos.erpiotta.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.carlessos.erpiotta.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate

@Serializable
private data class LocalItemOverride(
    val archived: Boolean? = null,
    val snoozedUntil: String? = null,
    val note: String? = null,
)

@Serializable
private data class TokenHealthPayload(
    val overall_status: String = "ok",
    val warnings: List<String> = emptyList(),
)

@Serializable
private data class WatchdogPayload(
    val stale_hours: Double? = null,
    val stale_days: Double? = null,
    val is_stale_alert: Boolean = false,
    val message: String? = null,
)

@Serializable
private data class MobileFeedResponse(
    val ok: Boolean = false,
    val last_synced_at: String? = null,
    val items: List<RawFeedItem> = emptyList(),
    val kid_logs: List<KidLogEntry> = emptyList(),
    val photo_albums: List<PhotoAlbumItem> = emptyList(),
    val token_health: TokenHealthPayload? = null,
    val watchdog: WatchdogPayload? = null,
)

data class SyncOutcome(
    val items: List<PiotaItem>,
    val logs: List<KidLogEntry>,
    val photos: List<PhotoAlbumItem>,
    val lastSyncedAtIso: String,
    val tokenWarnings: List<String>,
    val watchdogAlert: String? = null,
)

class PiotaRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("er_piotta_prefs_v1", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun loadOfflineFeed(): List<PiotaItem> {
        val rawStr = prefs.getString("cached_feed_json", null)
            ?: context.assets.open("piota_feed.json").bufferedReader().use { it.readText() }
        return parseAndFilter(rawStr)
    }

    fun parseAndFilter(rawJson: String): List<PiotaItem> {
        val rawItems = try {
            json.decodeFromString<List<RawFeedItem>>(rawJson)
        } catch (_: Exception) {
            emptyList()
        }
        val overrides = loadOverrides()
        val todayIso = LocalDate.now().toString()
        val seen = mutableSetOf<String>()

        return rawItems
            .asSequence()
            .filter { !AgentsPolicyFilter.shouldDropAsNoise(it) }
            .map { AgentsPolicyFilter.toPiotaItem(it, todayIso) }
            .map { item ->
                val ov = overrides[item.id]
                if (ov != null) {
                    item.copy(
                        isArchived = ov.archived ?: item.isArchived,
                        snoozedUntil = ov.snoozedUntil ?: item.snoozedUntil,
                        note = ov.note ?: item.note,
                    )
                } else item
            }
            .filter { item ->
                val key = "${item.primaryDate}|${item.kidCode}|${item.cleanTitle.lowercase()}"
                seen.add(key)
            }
            .sortedWith(
                compareBy<PiotaItem>(
                    { if (it.type == "event" && it.primaryDate >= todayIso) 0 else if (it.isActionRequired) 1 else 2 },
                    { if (it.type == "event" && it.primaryDate >= todayIso) it.primaryDate else "9999-99-99" },
                ).thenByDescending { it.primaryDate }
            )
            .toList()
    }

    fun loadPhotoAlbums(items: List<PiotaItem>): List<PhotoAlbumItem> {
        val rawStr = prefs.getString("photo_albums_json", null)
            ?: try {
                context.assets.open("photo_albums.json").bufferedReader().use { it.readText() }
            } catch (_: Exception) {
                null
            }
        val enriched = if (!rawStr.isNullOrBlank()) {
            try {
                json.decodeFromString<List<PhotoAlbumItem>>(rawStr)
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        val byUrl = linkedMapOf<String, PhotoAlbumItem>()
        enriched.forEach { byUrl[it.url] = it }
        extractPhotoAlbums(items).forEach { fallback ->
            if (!byUrl.containsKey(fallback.url)) {
                byUrl[fallback.url] = fallback
            }
        }
        return byUrl.values.sortedByDescending { it.dateIso }
    }

    fun extractPhotoAlbums(items: List<PiotaItem>): List<PhotoAlbumItem> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<PhotoAlbumItem>()
        for (it in items) {
            for (u in it.photoUrls) {
                if (!seen.add(u)) continue
                val provider = if (u.contains("drive.google.com")) "Google Drive" else "Google Photos"
                val tl = "${it.cleanTitle} ${it.body}".lowercase()
                val act = when {
                    tl.contains("sport") || tl.contains("dodgeball") -> "Sport"
                    tl.contains("art") -> "Arte"
                    tl.contains("diwali") -> "Feste"
                    tl.contains("tawanga") || tl.contains("christmas") -> "Natale"
                    else -> "Classe"
                }
                result.add(
                    PhotoAlbumItem(
                        url = u,
                        provider = provider,
                        kidCode = it.kidCode,
                        activity = act,
                        title = it.cleanTitle,
                        dateIso = it.primaryDate,
                        emailId = it.id,
                    )
                )
            }
        }
        return result.sortedByDescending { it.dateIso }
    }

    fun loadLocalLogs(): List<KidLogEntry> {
        val str = prefs.getString("kid_logs_json", null)
        if (str.isNullOrBlank()) return PreviewFixtures.sampleLogs
        return try {
            json.decodeFromString<List<KidLogEntry>>(str)
        } catch (_: Exception) {
            PreviewFixtures.sampleLogs
        }
    }

    fun saveLocalLog(entry: KidLogEntry): List<KidLogEntry> {
        val cur = loadLocalLogs().toMutableList()
        cur.add(0, entry)
        prefs.edit().putString("kid_logs_json", json.encodeToString(cur)).apply()
        return cur
    }

    fun updateItemOverride(itemId: String, archived: Boolean? = null, snoozedUntil: String? = null, note: String? = null) {
        val map = loadOverrides().toMutableMap()
        val prev = map[itemId] ?: LocalItemOverride()
        map[itemId] = prev.copy(
            archived = archived ?: prev.archived,
            snoozedUntil = snoozedUntil ?: prev.snoozedUntil,
            note = note ?: prev.note,
        )
        prefs.edit().putString("item_overrides_json", json.encodeToString(map)).apply()
    }

    private fun loadOverrides(): Map<String, LocalItemOverride> {
        val str = prefs.getString("item_overrides_json", null) ?: return emptyMap()
        return try {
            json.decodeFromString(str)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private val feedCandidateUrls: List<Pair<String, String>> = listOf(
        BuildConfig.CLOUD_FEED_URL.trimEnd('/') to BuildConfig.CLOUD_FEED_KEY,
        BuildConfig.API_BASE_URL.trimEnd('/') to "",
        BuildConfig.API_FALLBACK_URL.trimEnd('/') to "",
    ).filter { it.first.isNotBlank() }.distinctBy { it.first }

    private val candidateBaseUrls: List<String> = listOf(
        BuildConfig.API_BASE_URL,
        BuildConfig.API_FALLBACK_URL,
    ).map { it.trimEnd('/') }.filter { it.isNotBlank() }.distinct()

    @Volatile
    var lastSyncError: String = ""
        private set

    fun lastSyncedAtIso(): String = prefs.getString("last_synced_at_iso", "") ?: ""

    suspend fun syncFromServer(): SyncOutcome? = withContext(Dispatchers.IO) {
        val errs = mutableListOf<String>()
        for ((baseUrl, apiKey) in feedCandidateUrls) {
            try {
                val conn = (URL("$baseUrl/api/mobile-feed").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3500
                    readTimeout = 12000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ErPiotta/0.5.0")
                    if (apiKey.isNotBlank()) {
                        setRequestProperty("X-Piotta-Key", apiKey)
                    }
                }
                val code = conn.responseCode
                if (code == 200) {
                    val txt = conn.inputStream.bufferedReader().use { it.readText() }
                    val resp = json.decodeFromString<MobileFeedResponse>(txt)
                    if (resp.ok && resp.items.isNotEmpty()) {
                        val encodedItems = json.encodeToString(resp.items)
                        val syncedIso = resp.last_synced_at ?: Instant.now().toString()
                        prefs.edit()
                            .putString("cached_feed_json", encodedItems)
                            .putString("last_synced_at_iso", syncedIso)
                            .apply()
                        if (resp.kid_logs.isNotEmpty()) {
                            prefs.edit().putString("kid_logs_json", json.encodeToString(resp.kid_logs)).apply()
                        }
                        if (resp.photo_albums.isNotEmpty()) {
                            prefs.edit().putString("photo_albums_json", json.encodeToString(resp.photo_albums)).apply()
                        }
                        lastSyncError = ""
                        val parsedItems = parseAndFilter(encodedItems)
                        val wdAlert = if (resp.watchdog?.is_stale_alert == true) resp.watchdog.message else null
                        return@withContext SyncOutcome(
                            items = parsedItems,
                            logs = if (resp.kid_logs.isNotEmpty()) resp.kid_logs else loadLocalLogs(),
                            photos = loadPhotoAlbums(parsedItems),
                            lastSyncedAtIso = syncedIso,
                            tokenWarnings = resp.token_health?.warnings ?: emptyList(),
                            watchdogAlert = wdAlert,
                        )
                    } else {
                        errs.add("$baseUrl: empty feed")
                    }
                } else {
                    errs.add("$baseUrl: HTTP $code")
                }
            } catch (e: Exception) {
                errs.add("$baseUrl: ${e.javaClass.simpleName}: ${e.message?.take(60)}")
            }
        }
        lastSyncError = errs.joinToString(" | ")
        null
    }

    suspend fun pushLogToServer(entry: KidLogEntry, syncSeptober: Boolean): Boolean = withContext(Dispatchers.IO) {
        val body = """{"kid":${json.encodeToString(entry.kid)},"topic":${json.encodeToString(entry.topic)},"subtopic":${json.encodeToString(entry.subtopic)},"text":${json.encodeToString(entry.text)},"score":${json.encodeToString(entry.score)},"author":${json.encodeToString(entry.author)},"item_id":${json.encodeToString(entry.itemId)},"sync_septober":$syncSeptober}"""
        for (baseUrl in candidateBaseUrls) {
            try {
                val conn = (URL("$baseUrl/api/piotta-log").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 5000
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in 200..299) return@withContext true
            } catch (_: Exception) {
                // Try next candidate URL
            }
        }
        false
    }

    suspend fun pushTicketPatchToServer(itemId: String, archived: Boolean? = null, snoozedUntil: String? = null, note: String? = null) =
        withContext(Dispatchers.IO) {
            val fields = mutableListOf("\"id\":${json.encodeToString(itemId)}")
            if (archived != null) fields.add("\"archived\":$archived")
            if (snoozedUntil != null) fields.add("\"snoozed_until\":${json.encodeToString(snoozedUntil)}")
            if (note != null) fields.add("\"note\":${json.encodeToString(note)}")
            val payload = "{${fields.joinToString(",")}}".toByteArray(Charsets.UTF_8)
            for (baseUrl in candidateBaseUrls) {
                try {
                    val conn = (URL("$baseUrl/api/ticket").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 2000
                        readTimeout = 3500
                        requestMethod = "POST"
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use { it.write(payload) }
                    if (conn.responseCode in 200..299) return@withContext
                } catch (_: Exception) {
                    // Try next candidate URL; offline-resilient via SharedPreferences
                }
            }
        }

    fun newLogEntry(
        kid: String,
        topic: String,
        subtopic: String,
        text: String,
        score: String,
        author: String = "Riccardo",
        syncSeptober: Boolean = false,
    ): KidLogEntry = KidLogEntry(
        id = "log_${System.currentTimeMillis()}",
        timestamp = Instant.now().toString(),
        kid = kid,
        topic = topic,
        subtopic = subtopic.trim(),
        text = text.trim(),
        score = score.trim(),
        author = author,
        septoberLink = if (syncSeptober) "pending://septober" else "",
    )
}
