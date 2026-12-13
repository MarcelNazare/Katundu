package com.example.data.remote

import android.content.Intent
import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ReleaseApkAsset(
  val name: String,
  val downloadUrl: String,
  val sizeBytes: Long,
)

data class GitHubReleaseInfo(
  val tagName: String,
  val releaseName: String,
  val releaseNotes: String,
  val htmlUrl: String,
  val publishedAt: String,
  val apkAsset: ReleaseApkAsset?,
)

sealed interface UpdateCheckResult {
  data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
  data class UpToDate(val latestTag: String, val htmlUrl: String) : UpdateCheckResult
  data class Error(val message: String) : UpdateCheckResult
}

object AppUpdateChecker {
  const val REPO_OWNER = "MarcelNazare"
  const val REPO_NAME = "Katundu"
  const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
  private const val LATEST_RELEASE_API_URL =
    "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

  suspend fun checkForUpdates(
    currentVersionName: String,
    apiUrl: String = LATEST_RELEASE_API_URL,
  ): UpdateCheckResult =
    withContext(Dispatchers.IO) {
      var connection: HttpURLConnection? = null
      try {
        connection =
          (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Katundu-Android")
          }
        val status = connection.responseCode
        if (status == HttpURLConnection.HTTP_NOT_FOUND) {
          return@withContext UpdateCheckResult.Error("No published GitHub releases found yet.")
        }
        if (status !in 200..299) {
          return@withContext UpdateCheckResult.Error("GitHub returned HTTP $status.")
        }
        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val release = parseReleaseJson(body)
        if (isNewerVersion(currentVersionName, release.tagName)) {
          UpdateCheckResult.UpdateAvailable(release)
        } else {
          UpdateCheckResult.UpToDate(
            latestTag = release.tagName.ifBlank { currentVersionName },
            htmlUrl = release.htmlUrl.ifBlank { RELEASES_PAGE_URL },
          )
        }
      } catch (e: Exception) {
        UpdateCheckResult.Error(e.message?.take(120) ?: "Unable to check for updates right now.")
      } finally {
        connection?.disconnect()
      }
    }

  fun parseReleaseJson(json: String): GitHubReleaseInfo {
    val root = JSONObject(json)
    val tagName = root.optString("tag_name", "").trim()
    val releaseName = root.optString("name", tagName).trim().ifEmpty { tagName }
    val releaseNotes = root.optString("body", "").trim()
    val htmlUrl = root.optString("html_url", RELEASES_PAGE_URL).trim().ifEmpty { RELEASES_PAGE_URL }
    val publishedAt = root.optString("published_at", "").trim()

    val assetsArray = root.optJSONArray("assets")
    val apkAssets = mutableListOf<ReleaseApkAsset>()
    if (assetsArray != null) {
      for (i in 0 until assetsArray.length()) {
        val assetObj = assetsArray.optJSONObject(i) ?: continue
        val name = assetObj.optString("name", "").trim()
        val url = assetObj.optString("browser_download_url", "").trim()
        val size = assetObj.optLong("size", 0L)
        if (name.lowercase(Locale.US).endsWith(".apk") && url.isNotEmpty()) {
          apkAssets.add(ReleaseApkAsset(name = name, downloadUrl = url, sizeBytes = size))
        }
      }
    }

    val preferredApk =
      apkAssets.firstOrNull { !it.name.contains("unsigned", ignoreCase = true) }
        ?: apkAssets.firstOrNull()

    return GitHubReleaseInfo(
      tagName = tagName,
      releaseName = releaseName,
      releaseNotes = releaseNotes,
      htmlUrl = htmlUrl,
      publishedAt = publishedAt,
      apkAsset = preferredApk,
    )
  }

  fun isNewerVersion(currentVersionName: String, latestTagOrVersion: String): Boolean {
    val current = parseVersionComponents(currentVersionName)
    val latest = parseVersionComponents(latestTagOrVersion)
    if (latest.numbers.isEmpty()) return false
    if (current.numbers.isEmpty()) return true

    val maxLen = maxOf(current.numbers.size, latest.numbers.size)
    for (i in 0 until maxLen) {
      val curPart = current.numbers.getOrElse(i) { 0 }
      val latPart = latest.numbers.getOrElse(i) { 0 }
      if (latPart > curPart) return true
      if (latPart < curPart) return false
    }
    // Same numeric version: stable release > pre-release (e.g. 1.2.0 > 1.2.0-rc.1)
    return current.isPreRelease && !latest.isPreRelease
  }

  fun formatApkSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
  }

  fun openExternalUrlIntent(url: String): Intent {
    return Intent(Intent.ACTION_VIEW, Uri.parse(url))
  }

  private data class ParsedVersion(
    val numbers: List<Int>,
    val isPreRelease: Boolean,
  )

  private fun parseVersionComponents(raw: String): ParsedVersion {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    val preReleaseSplit = cleaned.split("-", limit = 2)
    val core = preReleaseSplit[0]
    val isPreRelease = preReleaseSplit.size > 1 && preReleaseSplit[1].isNotBlank()
    val nums =
      core.split(".")
        .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }
    return ParsedVersion(numbers = nums, isPreRelease = isPreRelease)
  }
}
