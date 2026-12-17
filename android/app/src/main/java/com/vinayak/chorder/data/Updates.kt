package com.vinayak.chorder.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A published version of the app, and where its APK is. */
data class Release(val version: String, val apk: String)

/** New versions are GitHub releases tagged `android-v<versionName>`, with the APK attached as `chorder.apk`. */
interface Updates {
    /** A release newer than this copy, or null. Throws when GitHub can't be reached. */
    suspend fun check(): Release?

    /** Downloads the release, reporting progress from 0 to 1, then opens Android's installer. Throws when the download fails. */
    suspend fun install(release: Release, progress: (Float) -> Unit)
}

object NoUpdates : Updates {
    override suspend fun check(): Release? = null
    override suspend fun install(release: Release, progress: (Float) -> Unit) = Unit
}

private const val LATEST = "https://api.github.com/repos/vinayakvivek/chorder/releases/latest"

fun releaseFrom(json: String): Release? {
    val version = Regex("\"tag_name\"\\s*:\\s*\"android-v([0-9.]+)\"").find(json)?.groupValues?.get(1) ?: return null
    val apk = Regex("\"browser_download_url\"\\s*:\\s*\"(https://[^\"]+/chorder\\.apk)\"").find(json)?.groupValues?.get(1) ?: return null
    return Release(version, apk)
}

fun isNewer(version: String, than: String): Boolean {
    val a = version.split('.').map { it.toIntOrNull() ?: 0 }
    val b = than.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (diff != 0) return diff > 0
    }
    return false
}

class GitHubUpdates(private val context: Context) : Updates {
    private val current = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    override suspend fun check(): Release? = withContext(Dispatchers.IO) {
        val answer = open(LATEST, "application/vnd.github+json")
        val latest = answer.inputStream.bufferedReader().use { it.readText() }.let(::releaseFrom)
        latest?.takeIf { isNewer(it.version, current) }
    }

    override suspend fun install(release: Release, progress: (Float) -> Unit) {
        val apk = withContext(Dispatchers.IO) {
            val folder = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
            val file = File(folder, "chorder.apk")
            val download = open(release.apk)
            val size = download.contentLengthLong.toFloat()
            download.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (size > 0) withContext(Dispatchers.Main) { progress(done / size) }
                    }
                }
            }
            file
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun open(url: String, accept: String = "*/*") = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = 30_000
        setRequestProperty("User-Agent", "Chorder")
        setRequestProperty("Accept", accept)
        if (responseCode !in 200..299) throw java.io.IOException("HTTP $responseCode for $url")
    }
}
