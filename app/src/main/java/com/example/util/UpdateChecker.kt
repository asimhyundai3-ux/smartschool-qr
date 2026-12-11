package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val htmlUrl: String
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data object RepoNotConfigured : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {

    suspend fun checkGitHubRelease(
        ownerRepo: String,
        currentVersionName: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanedRepo = normalizeRepo(ownerRepo)
        if (cleanedRepo.isEmpty() || !cleanedRepo.contains("/")) {
            return@withContext UpdateCheckResult.RepoNotConfigured
        }

        val apiUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SmartSchoolQR-Android")
            }

            val code = connection.responseCode
            if (code == 404) {
                return@withContext UpdateCheckResult.UpToDate(currentVersionName)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val cleanRemote = tagName.removePrefix("v").removePrefix("V").trim()
            val cleanLocal = currentVersionName.removePrefix("v").removePrefix("V").trim()

            if (cleanRemote.isEmpty() || !isNewerVersion(cleanRemote, cleanLocal)) {
                return@withContext UpdateCheckResult.UpToDate(currentVersionName)
            }

            val htmlUrl = json.optString("html_url", "https://github.com/$cleanedRepo/releases/latest")
            val releaseTitle = json.optString("name", tagName).ifBlank { tagName }
            val releaseNotes = json.optString("body", "New update available on GitHub.")
                .ifBlank { "Tap below to download and install the latest APK." }

            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        break
                    }
                }
            }

            val targetUrl = apkUrl.ifBlank { htmlUrl }
            UpdateCheckResult.UpdateAvailable(
                AppReleaseInfo(
                    tagName = tagName,
                    versionName = cleanRemote,
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    downloadUrl = targetUrl,
                    htmlUrl = htmlUrl
                )
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Unable to check for updates")
        } finally {
            connection?.disconnect()
        }
    }

    fun normalizeRepo(input: String): String {
        val trimmed = input.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        return trimmed
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val lParts = local.split(".", "-", "_").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        if (maxLen == 0) return remote != local
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    fun openUpdateUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        runCatching { context.startActivity(intent) }
    }
}
