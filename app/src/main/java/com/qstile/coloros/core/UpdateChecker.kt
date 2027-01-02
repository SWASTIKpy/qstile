package com.qstile.coloros.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.qstile.coloros.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class UpdateInfo(
    val tag: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val isUpdateAvailable: Boolean,
    val isDismissed: Boolean,
    val checkedFromNetwork: Boolean
)

/**
 * Zero-dependency, zero-background-polling GitHub Releases checker.
 * Uses pure HttpURLConnection + org.json.JSONObject on Dispatchers.IO with 5000ms timeouts,
 * cached for 7 days in SharedPreferences ("update_prefs").
 */
object UpdateChecker {
    private const val GITHUB_OWNER = "SWASTIKpy"
    private const val GITHUB_REPO = "qstile"
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val PREFS_NAME = "update_prefs"
    private const val KEY_LAST_CHECK = "last_check_epoch_ms"
    private const val KEY_LATEST_TAG = "latest_tag"
    private const val KEY_RELEASE_NOTES = "release_notes"
    private const val KEY_DOWNLOAD_URL = "latest_url_${BuildConfig.FLAVOR}"
    private const val KEY_DISMISSED_TAG = "dismissed_tag"

    private const val CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val TIMEOUT_MS = 5_000

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun check(context: Context, force: Boolean = false): UpdateInfo? =
        withContext(Dispatchers.IO) {
            val sp = prefs(context)
            val now = System.currentTimeMillis()
            val lastCheck = sp.getLong(KEY_LAST_CHECK, 0L)

            if (!force && lastCheck > 0L && (now - lastCheck) < CACHE_TTL_MS) {
                return@withContext readCached(sp, checkedFromNetwork = false)
            }

            val fetched = fetchLatestRelease()
            if (fetched == null) {
                return@withContext if (force) null else readCached(sp, checkedFromNetwork = false)
            }

            val dismissedTag = sp.getString(KEY_DISMISSED_TAG, "").orEmpty()
            val clearDismiss = force && dismissedTag == fetched.tag

            sp.edit().apply {
                putLong(KEY_LAST_CHECK, now)
                putString(KEY_LATEST_TAG, fetched.tag)
                putString(KEY_RELEASE_NOTES, fetched.releaseNotes)
                putString(KEY_DOWNLOAD_URL, fetched.downloadUrl)
                if (clearDismiss) remove(KEY_DISMISSED_TAG)
            }.apply()

            val effectiveDismissed = if (clearDismiss) "" else dismissedTag
            val isNewer = isNewerVersion(fetched.tag, BuildConfig.VERSION_NAME)

            UpdateInfo(
                tag = fetched.tag,
                releaseNotes = fetched.releaseNotes,
                downloadUrl = fetched.downloadUrl,
                isUpdateAvailable = isNewer,
                isDismissed = isNewer && effectiveDismissed == fetched.tag,
                checkedFromNetwork = true
            )
        }

    fun dismissVersion(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_DISMISSED_TAG, tag).apply()
    }

    fun openDownload(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: ActivityNotFoundException) {
            // No browser installed
        }
    }

    /**
     * Semantic segment comparison (e.g., "v1.10.0" > "1.2.0").
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseSegments(remoteTag)
        val current = parseSegments(currentVersion)
        if (remote.isEmpty() || current.isEmpty()) return false

        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSegments(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').map { segment ->
            val numericPrefix = segment.takeWhile { it.isDigit() }
            numericPrefix.toIntOrNull() ?: 0
        }
    }

    private fun readCached(sp: SharedPreferences, checkedFromNetwork: Boolean): UpdateInfo? {
        val tag = sp.getString(KEY_LATEST_TAG, null).orEmpty()
        val url = sp.getString(KEY_DOWNLOAD_URL, null).orEmpty()
        if (tag.isEmpty() || url.isEmpty()) return null

        val notes = sp.getString(KEY_RELEASE_NOTES, "").orEmpty()
        val dismissedTag = sp.getString(KEY_DISMISSED_TAG, "").orEmpty()
        val isNewer = isNewerVersion(tag, BuildConfig.VERSION_NAME)

        return UpdateInfo(
            tag = tag,
            releaseNotes = notes,
            downloadUrl = url,
            isUpdateAvailable = isNewer,
            isDismissed = isNewer && dismissedTag == tag,
            checkedFromNetwork = checkedFromNetwork
        )
    }

    private data class RemoteRelease(
        val tag: String,
        val releaseNotes: String,
        val downloadUrl: String
    )

    private fun fetchLatestRelease(): RemoteRelease? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty(
                    "User-Agent",
                    "Crossaint/${BuildConfig.VERSION_NAME}-${BuildConfig.FLAVOR} (Android)"
                )
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null

            val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)

            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return null
            }

            val tag = json.optString("tag_name", "").trim()
            if (tag.isEmpty()) return null

            val notes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "").trim()
            val apkUrl = findFlavorApkUrl(json, BuildConfig.FLAVOR)
            val resolvedUrl = when {
                apkUrl != null && apkUrl.startsWith("https://") -> apkUrl
                htmlUrl.startsWith("https://") -> htmlUrl
                else -> return null
            }

            RemoteRelease(
                tag = tag,
                releaseNotes = notes,
                downloadUrl = resolvedUrl
            )
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun findFlavorApkUrl(json: JSONObject, flavor: String): String? {
        val assets = json.optJSONArray("assets") ?: return null
        val normalizedFlavor = flavor.trim().lowercase()
        val apkAssets = mutableListOf<Pair<String, String>>()

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                apkAssets.add(name.lowercase() to url)
            }
        }
        if (apkAssets.isEmpty()) return null

        // Primary match: prefer "-<flavor>-" token, then any occurrence of flavor in the APK filename.
        return apkAssets.firstOrNull { (name, _) -> name.contains("-$normalizedFlavor-") }?.second
            ?: apkAssets.firstOrNull { (name, _) -> name.contains(normalizedFlavor) }?.second
            ?: apkAssets.first().second
    }
}
