package com.simplesms.bark

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 基于 GitHub Releases 的轻量版本检查与 APK 下载器。
 */
object UpdateChecker {

    const val GITHUB_LATEST_API =
        "https://api.github.com/repos/Richie789/simple-sms-bark/releases/latest"
    const val GITHUB_RELEASES_PAGE =
        "https://github.com/Richie789/simple-sms-bark/releases"

    data class ReleaseInfo(
        val versionName: String,
        val releaseNotes: String,
        val apkDownloadUrl: String?,
        val htmlUrl: String
    )

    sealed class CheckResult {
        data class UpdateAvailable(val release: ReleaseInfo) : CheckResult()
        data class UpToDate(val currentVersion: String) : CheckResult()
        data class Error(val message: String) : CheckResult()
    }

    fun checkLatest(currentVersion: String): CheckResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(GITHUB_LATEST_API)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SimpleSmsBark/$currentVersion")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return CheckResult.Error("检查更新失败 (HTTP $code)")
            }

            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) {
                return CheckResult.Error("未解析到最新版本信息")
            }

            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            val htmlUrl = json.optString("html_url", GITHUB_RELEASES_PAGE)
            val notes = json.optString("body", "").trim().ifBlank { "包含体验优化与问题修复。" }

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            if (isNewerVersion(currentVersion, remoteVersion)) {
                CheckResult.UpdateAvailable(
                    ReleaseInfo(
                        versionName = remoteVersion,
                        releaseNotes = notes,
                        apkDownloadUrl = apkUrl,
                        htmlUrl = htmlUrl
                    )
                )
            } else {
                CheckResult.UpToDate(currentVersion)
            }
        } catch (e: Exception) {
            CheckResult.Error("网络请求失败：${e.localizedMessage ?: e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * 语义化版本号比较：当 remoteVersion 大于 currentVersion 时返回 true。
     */
    fun isNewerVersion(currentVersion: String, remoteVersion: String): Boolean {
        val currentParts = parseVersionParts(currentVersion)
        val remoteParts = parseVersionParts(remoteVersion)
        val maxLen = maxOf(currentParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val c = currentParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
        return cleaned.split(".").map { it.toIntOrNull() ?: 0 }
    }

    /**
     * 下载 APK 到应用缓存目录 cacheDir/updates/，并通过回调汇报进度 (0..100)。
     */
    fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionName: String,
        onProgress: (Int) -> Unit
    ): Result<File> {
        var conn: HttpURLConnection? = null
        return try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // 清理旧安装包
            updatesDir.listFiles()?.forEach { it.delete() }
            val targetFile = File(updatesDir, "SimpleSmsBark-v$versionName.apk")

            val url = URL(downloadUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "SimpleSmsBark")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("下载失败 (HTTP $code)"))
            }

            val totalBytes = conn.contentLengthLong
            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val percent = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                    output.flush()
                }
            }
            onProgress(100)
            Result.success(targetFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }
}
