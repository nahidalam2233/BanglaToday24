package com.example.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.text.Html
import android.util.Log
import com.example.data.model.NewsCategories
import com.example.data.preferences.AppPreferences
import com.example.fcm.NotificationHelper
import com.example.receiver.NewsCheckReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object NewsAutoUpdateNotifier {
    private const val TAG = "NewsAutoUpdate"
    private const val BLOGGER_FEED_API = "${NewsCategories.BASE_URL}/feeds/posts/default?alt=json&max-results=5"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Checks for newly published posts from the banglajanapad.com Blogger JSON Feed.
     * If a new post is detected, triggers an Android system notification.
     */
    fun checkForNewPosts(context: Context, onComplete: ((newPostsFound: Int) -> Unit)? = null) {
        val prefs = AppPreferences.getInstance(context)
        if (!prefs.autoNotifyEnabled.value) {
            onComplete?.invoke(0)
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            var newPostsCount = 0
            try {
                val request = Request.Builder()
                    .url(BLOGGER_FEED_API)
                    .header("User-Agent", "BanglaJanapad-Android-App/1.0.6")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "Failed to fetch Blogger feed: HTTP ${response.code}")
                        return@use
                    }

                    val bodyStr = response.body?.string() ?: ""
                    if (bodyStr.isBlank() || !bodyStr.trim().startsWith("{")) {
                        return@use
                    }

                    val rootObj = JSONObject(bodyStr)
                    val feedObj = rootObj.optJSONObject("feed")
                    val entries = feedObj?.optJSONArray("entry")
                    if (entries == null || entries.length() == 0) {
                        return@use
                    }

                    val firstEntry = entries.getJSONObject(0)
                    val newestKey = firstEntry.optJSONObject("id")?.optString("\$t", "") ?: ""
                    if (newestKey.isBlank()) {
                        return@use
                    }

                    val lastSeenKey = prefs.getLastSeenPostKey()

                    // First run initialization: save latest post key without spamming
                    if (lastSeenKey.isBlank()) {
                        prefs.saveLastSeenPostKey(newestKey)
                        Log.d(TAG, "Initialized lastSeenPostKey to $newestKey")
                        return@use
                    }

                    if (newestKey != lastSeenKey) {
                        val rawTitle = firstEntry.optJSONObject("title")?.optString("\$t", "") ?: ""
                        val cleanTitle = cleanHtmlTitle(rawTitle)

                        var postLink = NewsCategories.BASE_URL
                        val linksArray = firstEntry.optJSONArray("link")
                        if (linksArray != null) {
                            for (i in 0 until linksArray.length()) {
                                val linkObj = linksArray.getJSONObject(i)
                                if (linkObj.optString("rel") == "alternate") {
                                    val href = linkObj.optString("href", "")
                                    if (href.isNotBlank()) {
                                        postLink = href
                                        break
                                    }
                                }
                            }
                        }

                        if (cleanTitle.isNotBlank()) {
                            NotificationHelper.showNotification(
                                context = context,
                                title = cleanTitle,
                                body = "দৈনিক বাংলা জনপদ-এ নতুন সংবাদ প্রকাশিত হয়েছে। বিস্তারিত জানতে ট্যাপ করুন।",
                                url = postLink
                            )
                            newPostsCount++
                            Log.d(TAG, "Notified new Blogger post: $cleanTitle ($newestKey)")
                        }

                        prefs.saveLastSeenPostKey(newestKey)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking for new Blogger posts: ${e.message}", e)
            } finally {
                if (onComplete != null) {
                    withContext(Dispatchers.Main) {
                        onComplete(newPostsCount)
                    }
                }
            }
        }
    }

    /**
     * Schedules periodic background checks (every 15-20 minutes) via AlarmManager.
     */
    fun schedulePeriodicCheck(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, NewsCheckReceiver::class.java).apply {
                action = NewsCheckReceiver.ACTION_CHECK_NEWS
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Trigger every 15 minutes
            val interval = 15 * 60 * 1000L
            val triggerTime = System.currentTimeMillis() + interval

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } else {
                alarmManager.setInexactRepeating(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    interval,
                    pendingIntent
                )
            }
            Log.d(TAG, "Periodic news check scheduled successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule news check alarm: ${e.message}", e)
        }
    }

    private fun cleanHtmlTitle(raw: String): String {
        return try {
            val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
            } else {
                @Suppress("DEPRECATION")
                Html.fromHtml(raw).toString()
            }
            decoded.replace("\n", " ").trim()
        } catch (e: Exception) {
            raw
        }
    }
}
