package com.cozychat

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** >>> EDIT THESE TWO LINES: your GitHub user/org and the repo that holds the releases (repo must be public). */
object UpdateConfig {
    const val OWNER = "IGIxPiKaChu"
    const val REPO = "Cozy-Chat"
}

private class Release(val version: String, val notes: List<String>, val url: String, val size: Long)

/**
 * In-app updater.
 * phase: idle | checking | avail | dl | verify | ready | installing
 * Looks at https://github.com/OWNER/REPO/releases/latest, downloads the first *.apk asset
 * (pause / resume / cancel, speed, time left), checks it, then opens the system installer.
 */
class Updater private constructor(private val app: AppState) {
    companion object {
        private var inst: Updater? = null
        fun get(app: AppState): Updater = inst ?: Updater(app).also { inst = it }

        @Suppress("DEPRECATION")
        fun currentVersion(ctx: Context): String =
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
                ?: throw IllegalStateException("Installed app version is missing")

        fun isNewer(remote: String, local: String): Boolean {
            data class Parsed(val numbers: List<Long>, val prerelease: String?)
            fun parse(v: String): Parsed? {
                val match = Regex("""^[vV]?(\d+(?:\.\d+)*)(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""")
                    .matchEntire(v.trim()) ?: return null
                val numbers = match.groupValues[1].split('.').map { it.toLongOrNull() ?: return null }
                return Parsed(numbers, match.groupValues[2].ifEmpty { null })
            }
            val a = parse(remote) ?: return false
            val b = parse(local) ?: return false
            for (i in 0 until maxOf(a.numbers.size, b.numbers.size)) {
                val x = a.numbers.getOrElse(i) { 0L }
                val y = b.numbers.getOrElse(i) { 0L }
                if (x != y) return x > y
            }
            if (a.prerelease == b.prerelease) return false
            if (a.prerelease == null) return true
            if (b.prerelease == null) return false
            val remoteParts = a.prerelease.split('.')
            val localParts = b.prerelease.split('.')
            for (i in 0 until maxOf(remoteParts.size, localParts.size)) {
                val remotePart = remoteParts.getOrNull(i) ?: return false
                val localPart = localParts.getOrNull(i) ?: return true
                if (remotePart == localPart) continue
                val remoteNumber = remotePart.toLongOrNull()
                val localNumber = localPart.toLongOrNull()
                if (remoteNumber != null && localNumber != null) return remoteNumber > localNumber
                if (remoteNumber != null) return false
                if (localNumber != null) return true
                return remotePart > localPart
            }
            return false
        }
    }

    private val ctx: Context = app.ctx
    private val prefs = ctx.getSharedPreferences("cozy_update", Context.MODE_PRIVATE)

    var phase by mutableStateOf("idle")
        private set
    var latest by mutableStateOf("")
        private set
    var notes by mutableStateOf(listOf<String>())
        private set
    var total by mutableLongStateOf(0L)
        private set
    var done by mutableLongStateOf(0L)
        private set
    var speed by mutableDoubleStateOf(0.0)   // bytes / second (smoothed)
        private set
    var paused by mutableStateOf(false)
        private set
    var error by mutableStateOf("")
        private set
    var lastChecked by mutableStateOf(prefs.getString("last", "Never") ?: "Never")
        private set

    var wifiOnly by mutableStateOf(prefs.getBoolean("wifi", true))
        private set
    var notify by mutableStateOf(prefs.getBoolean("notify", true))
        private set
    var auto by mutableStateOf(prefs.getBoolean("auto", false))
        private set

    private var apkUrl = ""
    private var gen = 0
    private var didAuto = false

    fun updateWifiOnly(v: Boolean) { wifiOnly = v; prefs.edit().putBoolean("wifi", v).apply() }
    fun updateNotify(v: Boolean) { notify = v; prefs.edit().putBoolean("notify", v).apply() }
    fun updateAuto(v: Boolean) { auto = v; prefs.edit().putBoolean("auto", v).apply() }

    private fun apkFile() = File(File(ctx.filesDir, "updates"), "CozyChat-update.apk")

    private fun onWifi(): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun stampChecked() {
        lastChecked = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
        prefs.edit().putString("last", lastChecked).apply()
    }

    // ---------- 1) check ----------
    fun check(silent: Boolean = false) {
        if (phase == "checking" || phase == "dl" || phase == "verify" || phase == "installing") return
        if (!silent) { phase = "checking"; error = "" }
        app.scope.launch {
            try {
                val started = System.currentTimeMillis()
                val rel = withContext(Dispatchers.IO) { fetchLatest() }
                val wait = 900 - (System.currentTimeMillis() - started)
                if (!silent && wait > 0) delay(wait)
                stampChecked()
                if (rel != null && isNewer(rel.version, currentVersion(ctx))) {
                    if (phase == "checking" || phase == "idle" || phase == "avail") {
                        latest = rel.version; notes = rel.notes; total = rel.size; apkUrl = rel.url; done = 0L; speed = 0.0
                        val f = apkFile()
                        phase = if (total > 0 && f.exists() && f.length() == total && verify()) "ready" else "avail"
                    }
                    if (silent) onFoundSilently()
                } else {
                    apkFile().delete()
                    if (phase == "checking" || phase == "idle") phase = "idle"
                    if (!silent) app.toast("You’re up to date", "Version ${currentVersion(ctx)}", "✅")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (phase == "checking") phase = "idle"
                Log.e("CozyChatUpdater", "Update check failed", e)
                error = "Couldn’t check for updates. Check your internet and try again."
            }
        }
    }

    /** Call once after login (optional) to check quietly and show a banner / start a Wi-Fi download. */
    fun autoCheck() {
        if (didAuto) return
        didAuto = true
        if (notify || auto) check(silent = true)
    }

    private fun onFoundSilently() {
        if (phase != "avail") return
        if (notify) {
            app.toast("Update available", "Cozy Chat $latest · tap to open", "⬇️") {
                app.settingsStack.clear(); app.settingsStack.add("help"); app.settingsOpen = true
            }
        }
        if (auto && onWifi()) download()
    }

    private fun fetchLatest(): Release? {
        val c = URL("https://api.github.com/repos/${UpdateConfig.OWNER}/${UpdateConfig.REPO}/releases/latest").openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "CozyChat")
        try {
            val code = c.responseCode
            if (code == 404) return null
            if (code != 200) throw IOException("HTTP $code")
            val txt = c.inputStream.bufferedReader().use { reader ->
                val content = reader.readText()
                if (content.length > 1_000_000) throw IOException("Release metadata is too large")
                content
            }
            val j = JSONObject(txt)
            val tag = j.optString("tag_name", "")
            val body = j.optString("body", "")
            if (!isNewer(tag, currentVersion(ctx))) return null
            val assets = j.optJSONArray("assets")
            var url = ""
            var size = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) {
                        val assetUrl = a.optString("browser_download_url")
                        val parsedUrl = runCatching { URL(assetUrl) }.getOrNull()
                        val assetSize = a.optLong("size")
                        if (parsedUrl?.protocol == "https" && parsedUrl.host.equals("github.com", ignoreCase = true) && assetSize > 0) {
                            url = assetUrl
                            size = assetSize
                            break
                        }
                    }
                }
            }
            if (tag.isEmpty() || url.isEmpty() || !tag.matches(Regex("""[vV]?\d+(?:\.\d+)*(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?"""))) return null
            val notes = body.lines().map { it.trim().trimStart('-', '*', '•', '#', ' ') }.filter { it.isNotEmpty() }.take(6)
            return Release(tag.trimStart('v', 'V'), notes, url, size)
        } finally {
            c.disconnect()
        }
    }

    fun dismiss() { if (phase == "avail") { phase = "idle"; error = "" } }

    // ---------- 2) download (pause / resume / cancel) ----------
    fun download() {
        if (apkUrl.isEmpty() || phase == "verify" || phase == "installing") return
        try {
            if (wifiOnly && !onWifi()) {
                error = "“Wi-Fi only” is on. Connect to Wi-Fi or turn it off below."
                return
            }
        } catch (e: SecurityException) {
            error = "Network access is unavailable. Check your connection and try again."
            return
        }
        error = ""
        paused = false
        phase = "dl"
        val g = ++gen
        app.scope.launch {
            try {
                fetchApk(g)
                if (g != gen) return@launch
                phase = "verify"
                speed = 0.0
                delay(900)
                if (verify()) {
                    phase = "ready"
                } else {
                    apkFile().delete(); done = 0L; phase = "avail"
                    error = "The downloaded update failed package, version, or signature verification."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (g == gen) {
                    Log.e("CozyChatUpdater", "Update download failed", e)
                    paused = true
                    speed = 0.0
                    error = "Connection lost. Tap Resume to continue."
                }
            }
        }
    }

    fun pause() {
        if (phase != "dl" || paused) return
        paused = true
        speed = 0.0
        gen++            // stops the running download loop, the partial file is kept
    }

    fun resume() { if (phase == "dl" && paused) download() }

    fun cancel() {
        gen++
        paused = false
        speed = 0.0
        done = 0L
        error = ""
        apkFile().delete()
        phase = "avail"
    }

    private suspend fun fetchApk(g: Int) {
        withContext(Dispatchers.IO) {
            val f = apkFile()
            f.parentFile?.mkdirs()
            var start = if (f.exists()) f.length() else 0L
            if (total > 0 && start > total) { f.delete(); start = 0L }
            val c = openDownloadConnection(start)
            try {
                val code = c.responseCode
                if (code != 200 && code != 206) throw IOException("HTTP $code")
                val append = code == 206 && start > 0
                if (append) {
                    val range = Regex("""bytes (\d+)-(\d+)/(\d+)""").matchEntire(c.getHeaderField("Content-Range") ?: "")
                        ?: throw IOException("Invalid partial-content response")
                    if (range.groupValues[1].toLongOrNull() != start || range.groupValues[3].toLongOrNull() != total) {
                        throw IOException("Partial-content range does not match the requested update")
                    }
                }
                var got = if (append) start else 0L
                if (!append) {
                    if (c.contentLengthLong > 0 && total > 0 && c.contentLengthLong != total) throw IOException("Update size does not match release metadata")
                    if (c.contentLengthLong > 0) total = c.contentLengthLong
                }
                FileOutputStream(f, append).use { out ->
                    c.inputStream.use { input ->
                        val buf = ByteArray(32 * 1024)
                        var last = System.nanoTime()
                        var lastBytes = got
                        while (true) {
                            if (g != gen) throw CancellationException("stopped")
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            got += n
                            val now = System.nanoTime()
                            if (now - last >= 150_000_000L) {
                                val instant = (got - lastBytes) / ((now - last) / 1e9)
                                speed = if (speed <= 0.0) instant else speed * 0.7 + instant * 0.3
                                done = got
                                last = now
                                lastBytes = got
                            }
                        }
                        done = got
                    }
                }
                if (total > 0 && got < total) throw IOException("Incomplete download")
            } finally {
                c.disconnect()
            }
            Unit
        }
    }

    private fun openDownloadConnection(start: Long): HttpURLConnection {
        var url = URL(apkUrl)
        val allowedHosts = setOf(
            "github.com",
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )
        repeat(6) {
            if (url.protocol != "https" || !url.host.lowercase(Locale.ROOT).let(allowedHosts::contains)) {
                throw IOException("Untrusted update download URL")
            }
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", "CozyChat")
            if (start > 0) connection.setRequestProperty("Range", "bytes=$start-")
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: throw IOException("Redirect has no location")
                    url = URL(url, location)
                    connection.disconnect()
                } else if (code == 200 || code == 206) {
                    return connection
                } else {
                    throw IOException("HTTP $code")
                }
            } catch (e: Exception) {
                connection.disconnect()
                throw e
            }
        }
        throw IOException("Too many redirects while downloading update")
    }

    private fun verify(): Boolean {
        val f = apkFile()
        if (!f.exists() || (total > 0 && f.length() != total)) return false
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val update = ctx.packageManager.getPackageArchiveInfo(f.path, flags) ?: return false
        @Suppress("DEPRECATION")
        val installed = ctx.packageManager.getPackageInfo(ctx.packageName, flags)
        if (update.packageName != ctx.packageName || update.versionName?.trimStart('v', 'V') != latest) return false
        val installedCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.longVersionCode else installed.versionCode.toLong()
        val updateCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) update.longVersionCode else update.versionCode.toLong()
        if (updateCode <= installedCode) return false

        fun digests(info: PackageInfo, history: Boolean): Set<String> {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signing = info.signingInfo ?: return emptySet()
                if (history && !signing.hasMultipleSigners()) signing.signingCertificateHistory else signing.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                info.signatures ?: emptyArray()
            }
            return signatures.map { signature ->
                MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
            }.toSet()
        }

        val installedSigners = digests(installed, false)
        val updateSigners = digests(update, true)
        if (installedSigners.isEmpty() || updateSigners.isEmpty()) return false
        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) installed.signingInfo else null
        val updateInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) update.signingInfo else null
        return if (installedInfo?.hasMultipleSigners() == true || updateInfo?.hasMultipleSigners() == true) {
            installedSigners == updateSigners
        } else {
            updateSigners.containsAll(installedSigners)
        }
    }

    // ---------- 3) install ----------
    fun install() {
        val f = apkFile()
        if (!f.exists()) { phase = "avail"; return }
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            error = "Allow “Install unknown apps” for Cozy Chat, then come back and tap Install again."
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                Log.e("CozyChatUpdater", "Unable to open install permission settings", e)
                error = "Allow installs for Cozy Chat in Android Settings, then return and tap Install again."
            }
            return
        }
        error = ""
        try {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            phase = "installing"
            ctx.startActivity(i)
        } catch (e: Exception) {
            phase = "ready"
            Log.e("CozyChatUpdater", "Unable to launch package installer", e)
            error = "Couldn’t open the installer. Check Android’s app installation settings and try again."
            return
        }
        app.scope.launch { delay(3000); if (phase == "installing") phase = "ready" }
    }
}
