package com.ownwave.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.ownwave.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val pageUrl: String,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Checks the public GitHub repository's latest release and, if it is newer than this
 * build, downloads the attached APK and hands it to the system installer.
 */
class UpdateManager(private val context: Context, private val client: OkHttpClient) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val currentVersion: String = BuildConfig.VERSION_NAME.removeSuffix("-debug")

    var autoCheck: Boolean
        get() = prefs.getBoolean("auto", true)
        set(v) = prefs.edit().putBoolean("auto", v).apply()

    /** Background check on launch: at most every 6 hours, and stays quiet on errors. */
    suspend fun checkIfDue() {
        if (!autoCheck) return
        val last = prefs.getLong("last_check", 0)
        if (System.currentTimeMillis() - last < 6 * 3600_000L) return
        check(silent = true)
    }

    suspend fun check(silent: Boolean = false) {
        if (_state.value is UpdateState.Downloading) return
        if (!silent) _state.value = UpdateState.Checking
        val result = withContext(Dispatchers.IO) { runCatching { fetchLatest() } }
        prefs.edit().putLong("last_check", System.currentTimeMillis()).apply()
        result.fold(
            onSuccess = { release ->
                _state.value = when {
                    release == null -> if (silent) UpdateState.Idle else UpdateState.UpToDate
                    release.version == prefs.getString("skipped", null) && silent -> UpdateState.Idle
                    else -> UpdateState.Available(release)
                }
            },
            onFailure = {
                _state.value = if (silent) UpdateState.Idle
                else UpdateState.Failed("Couldn't reach GitHub. Check your connection.")
            }
        )
    }

    private fun fetchLatest(): ReleaseInfo? {
        val req = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        val body = client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null // no releases yet
            if (!resp.isSuccessful) throw java.io.IOException("HTTP ${resp.code}")
            resp.body!!.string()
        }
        val json = JSONObject(body)
        val tag = json.getString("tag_name").removePrefix("v").removePrefix("V")
        if (!isNewer(tag, currentVersion)) return null
        val assets = json.getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk", ignoreCase = true)) {
                return ReleaseInfo(
                    version = tag,
                    notes = json.optString("body").trim(),
                    apkUrl = a.getString("browser_download_url"),
                    apkSize = a.optLong("size"),
                    pageUrl = json.optString("html_url"),
                )
            }
        }
        return null
    }

    fun skip(release: ReleaseInfo) {
        prefs.edit().putString("skipped", release.version).apply()
        _state.value = UpdateState.Idle
    }

    fun dismiss() {
        if (_state.value !is UpdateState.Downloading) _state.value = UpdateState.Idle
    }

    suspend fun download(release: ReleaseInfo) {
        _state.value = UpdateState.Downloading(release, 0f)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val out = File(dir, "OwnWave-${release.version}.apk")
                val req = Request.Builder().url(release.apkUrl).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw java.io.IOException("HTTP ${resp.code}")
                    val body = resp.body!!
                    val total = body.contentLength().takeIf { it > 0 } ?: release.apkSize
                    body.byteStream().use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            var read = 0L
                            var lastEmit = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                read += n
                                if (total > 0 && read - lastEmit > 128 * 1024) {
                                    lastEmit = read
                                    _state.value = UpdateState.Downloading(release, read.toFloat() / total)
                                }
                            }
                        }
                    }
                }
                out
            }
        }
        result.fold(
            onSuccess = {
                _state.value = UpdateState.ReadyToInstall(release, it)
                install(it)
            },
            onFailure = { _state.value = UpdateState.Failed("Download failed. Please try again.") }
        )
    }

    fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(file: File) {
        if (!canInstall()) {
            openInstallPermissionSettings()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    companion object {
        /** Compares dotted versions numerically: 1.10.0 > 1.9.3. */
        fun isNewer(candidate: String, current: String): Boolean {
            fun parts(v: String) = v.split('.', '-').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val a = parts(candidate)
            val b = parts(current)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
