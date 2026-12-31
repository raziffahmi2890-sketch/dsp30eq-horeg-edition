package com.rafa.audiodsp

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val hasUpdate: Boolean,
    val latestVersion: String,
    val releaseUrl: String
)

object UpdateChecker {
    private const val GITHUB_API_URL = "https://api.github.com/repos/raziffahmi2890-sketch/dsp30eq_new/releases/latest"

    /** Bandingkan tag rilis ("v2.1.0" atau "3") terhadap versi saat ini. */
    internal fun isNewerVersion(tag: String, currentVersionName: String, currentVersionCode: Int): Boolean {
        val clean = tag.trim().removePrefix("v").removePrefix("V")
        if (clean.isEmpty()) return false
        val numericTag = clean.toIntOrNull()
        if (numericTag != null) return numericTag > currentVersionCode

        val latest = clean.split('.').mapNotNull { it.toIntOrNull() }
        val current = currentVersionName.trim().removePrefix("v").removePrefix("V")
            .split('.').mapNotNull { it.toIntOrNull() }
        if (latest.isEmpty() || current.isEmpty()) return false
        for (i in 0 until maxOf(latest.size, current.size)) {
            val a = latest.getOrElse(i) { 0 }
            val b = current.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val url = URL(GITHUB_API_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            
            if (connection.responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(response)
                val tagName = json.optString("tagName", json.optString("tag_name", ""))
                val htmlUrl = json.optString("htmlUrl", json.optString("html_url", "https://github.com/raziffahmi2890-sketch/dsp30eq_new/releases"))
                return@withContext UpdateInfo(
                    hasUpdate = isNewerVersion(tagName, currentVersionName, currentVersionCode),
                    latestVersion = tagName,
                    releaseUrl = htmlUrl
                )
            }
        } catch (_: Exception) {
        }
        return@withContext null
    }

    fun openDownloadPage(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
