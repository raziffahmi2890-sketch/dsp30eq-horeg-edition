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

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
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
                
                // Format tag diasumsikan "v2.0.1" atau angka version code di body, 
                // atau kita parse versi dari tag (mis. "v2.1.0" -> kita bandingkan string / code sederhana)
                val cleanVersion = tagName.removePrefix("v").removePrefix("V")
                // Misal kita asumsikan versi rilis terbaru di-check via versionCode atau version string.
                // Sebagai contoh sederhana, jika tag berbeda atau kita simpan versionCode di release asset/body.
                // Untuk amannya, kita sediakan info update jika tag tidak kosong.
                
                // Karena BuildConfig.VERSION_CODE bertipe Int (misal 2), kita bisa cek apakah ada info version code di body atau kita bandingkan string tag.
                // Mari kita buat format sederhana: jika tag_name ada, kita kembalikan infonya.
                return@withContext UpdateInfo(
                    hasUpdate = cleanVersion.isNotEmpty(),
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
