package com.example.sync

import android.content.Context
import android.util.Log
import com.example.data.model.NewsCategories
import com.example.data.model.NewsCategory
import com.example.data.preferences.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Syncs live, active Blogger categories directly from banglajanapad.com
 * using the lightweight ~6 KB summary feed (max-results=0), which returns
 * every active label ordered by post count descending.
 */
object CategorySyncManager {
    private const val TAG = "CategorySync"
    private const val LABELS_FEED_URL =
        "${NewsCategories.BASE_URL}/feeds/posts/summary?alt=json&max-results=0"
    private const val MIN_SYNC_INTERVAL_MS = 60_000L
    private const val MAX_CHIP_CATEGORIES = 34

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncInFlight = AtomicBoolean(false)
    private val initialized = AtomicBoolean(false)

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private val _categories = MutableStateFlow(NewsCategories.defaultList)
    val categories: StateFlow<List<NewsCategory>> = _categories.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedAt = MutableStateFlow(0L)
    val lastSyncedAt: StateFlow<Long> = _lastSyncedAt.asStateFlow()

    // Exact active labels indexed by canonical & compact Bengali keys for zero-miss URL resolution
    private val canonicalActiveLabels = ConcurrentHashMap<String, String>()
    private val compactActiveLabels = ConcurrentHashMap<String, String>()

    // Noise/typo fragments or overly specific single-article tags to omit from the top chip bar
    private val ignoredCompactKeys = setOf(
        "crimenews",
        "সহিংসত",
        "সংবাদ/",
        "ঐতিহাসিকজেলাপরিচয",
        "বিনোদনডেস্ক"
    )

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val prefs = AppPreferences.getInstance(context)
        val cached = prefs.loadCachedCategories()
        if (cached.size > 1) {
            _categories.value = cached
        }
        _lastSyncedAt.value = prefs.getCategoriesSyncedAt()

        // Seed lookup maps from cached labels or defaults until live fetch finishes
        val cachedRawLabels = prefs.loadCachedRawLabels()
        if (cachedRawLabels.isNotEmpty()) {
            indexRawLabels(cachedRawLabels)
        }
    }

    fun syncCategories(
        context: Context,
        force: Boolean = false,
        onComplete: ((syncedCount: Int, updatedFromNetwork: Boolean) -> Unit)? = null
    ) {
        init(context)
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        if (!force && now - _lastSyncedAt.value < MIN_SYNC_INTERVAL_MS && canonicalActiveLabels.isNotEmpty()) {
            onComplete?.invoke(_categories.value.size, false)
            return
        }
        if (!syncInFlight.compareAndSet(false, true)) {
            onComplete?.invoke(_categories.value.size, false)
            return
        }

        _isSyncing.value = true
        scope.launch {
            var updated = false
            try {
                val request = Request.Builder()
                    .url(LABELS_FEED_URL)
                    .header("User-Agent", "BanglaJanapad-Android-App/1.0.6")
                    .header("Cache-Control", "no-cache")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Label feed returned HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || !body.trimStart().startsWith("{")) return@use

                    val feedObj = JSONObject(body).optJSONObject("feed") ?: return@use
                    val catArray = feedObj.optJSONArray("category") ?: return@use

                    val rawLabels = ArrayList<String>(catArray.length())
                    for (i in 0 until catArray.length()) {
                        val term = catArray.optJSONObject(i)?.optString("term", "")?.trim().orEmpty()
                        if (term.isNotBlank()) {
                            rawLabels.add(term)
                        }
                    }

                    if (rawLabels.isNotEmpty()) {
                        indexRawLabels(rawLabels)
                        val curated = buildCuratedCategories(rawLabels)
                        if (curated.size > 1) {
                            _categories.value = curated
                            val syncedTime = System.currentTimeMillis()
                            _lastSyncedAt.value = syncedTime
                            val prefs = AppPreferences.getInstance(appContext)
                            prefs.saveCachedCategories(curated, syncedTime)
                            prefs.saveCachedRawLabels(rawLabels)
                            updated = true
                            Log.d(TAG, "Synced ${curated.size} live categories from ${rawLabels.size} Blogger labels")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync live categories: ${e.message}")
            } finally {
                _isSyncing.value = false
                syncInFlight.set(false)
                if (onComplete != null) {
                    val count = _categories.value.size
                    withContext(Dispatchers.Main) {
                        onComplete(count, updated)
                    }
                }
            }
        }
    }

    /**
     * Resolves a requested Blogger label name (including Unicode spelling variants)
     * to an exact live active label present on banglajanapad.com.
     */
    fun resolveActiveLabel(requestedLabel: String): String? {
        val canonical = NewsCategories.canonicalBanglaKey(requestedLabel)
        canonicalActiveLabels[canonical]?.let { return it }

        val compact = NewsCategories.compactBanglaKey(requestedLabel)
        compactActiveLabels[compact]?.let { return it }

        val alias = NewsCategories.fallbackLabelFor(requestedLabel) ?: return null
        val aliasCanonical = NewsCategories.canonicalBanglaKey(alias)
        return canonicalActiveLabels[aliasCanonical]
            ?: compactActiveLabels[NewsCategories.compactBanglaKey(alias)]
            ?: alias
    }

    private fun indexRawLabels(rawLabels: List<String>) {
        // rawLabels is ordered by Blogger post-count descending, so putIfAbsent keeps the highest-count variant!
        val nextCanonical = HashMap<String, String>(rawLabels.size)
        val nextCompact = HashMap<String, String>(rawLabels.size)
        for (label in rawLabels) {
            val cKey = NewsCategories.canonicalBanglaKey(label)
            if (cKey.isNotBlank() && !nextCanonical.containsKey(cKey)) {
                nextCanonical[cKey] = label
            }
            val compactKey = NewsCategories.compactBanglaKey(label)
            if (compactKey.isNotBlank() && !nextCompact.containsKey(compactKey)) {
                nextCompact[compactKey] = label
            }
        }
        canonicalActiveLabels.clear()
        canonicalActiveLabels.putAll(nextCanonical)
        compactActiveLabels.clear()
        compactActiveLabels.putAll(nextCompact)
    }

    private fun buildCuratedCategories(rawLabels: List<String>): List<NewsCategory> {
        val result = ArrayList<NewsCategory>(MAX_CHIP_CATEGORIES)
        val addedCompactKeys = HashSet<String>()

        // 1. Always start with Home
        result.add(NewsCategory("home", "হোম", NewsCategories.BASE_URL))

        // Map first (highest-count) live label per canonical key
        val byCanonical = LinkedHashMap<String, String>()
        for (label in rawLabels) {
            val key = NewsCategories.canonicalBanglaKey(label)
            if (key.isNotBlank() && !byCanonical.containsKey(key)) {
                byCanonical[key] = label
            }
        }

        fun addCategory(exactLabel: String) {
            val compact = NewsCategories.compactBanglaKey(exactLabel)
            if (compact.isBlank() || !addedCompactKeys.add(compact)) return
            val display = NewsCategories.displayNameForLabel(exactLabel)
            val id = "cat_${compact.hashCode().toUInt().toString(16)}"
            result.add(NewsCategory(id = id, nameBn = display, url = NewsCategories.buildLabelUrl(exactLabel)))
        }

        // 2. Add curated core news categories in familiar newspaper order (only if live on site)
        for (priorityKey in NewsCategories.priorityOrderKeys) {
            val liveLabel = byCanonical[priorityKey]
                ?: rawLabels.firstOrNull {
                    NewsCategories.compactBanglaKey(it) == priorityKey.replace(" ", "")
                }
            if (liveLabel != null) {
                addCategory(liveLabel)
            }
        }

        // 3. Dynamically append any new/popular live categories from the website
        for (label in rawLabels) {
            if (result.size >= MAX_CHIP_CATEGORIES) break
            if (!isCleanChipLabel(label)) continue
            addCategory(label)
        }

        return result
    }

    private fun isCleanChipLabel(label: String): Boolean {
        val trimmed = label.trim()
        if (trimmed.length < 2 || trimmed.length > 22) return false
        if (trimmed.endsWith("/") || trimmed.endsWith("।") || trimmed.endsWith(",")) return false
        val wordCount = trimmed.split(Regex("\\s+")).size
        if (wordCount > 3) return false
        // Skip noisy mixed-English compound tags like "অপরাধ ধর্ষণ Crime News"
        if (trimmed.contains("Crime", ignoreCase = true)) return false
        // Skip trailing year/event tags
        if (trimmed.any { it in '০'..'৯' || it in '0'..'9' }) return false
        val compact = NewsCategories.compactBanglaKey(trimmed)
        if (compact in ignoredCompactKeys) return false
        return true
    }
}
