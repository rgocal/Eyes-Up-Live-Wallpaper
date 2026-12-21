package com.gocalsd.eyesUpLive

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class AppVersion(
    val raw: String,
    val coreParts: List<Int>,
    val preReleaseParts: List<PreReleasePart>,
) : Comparable<AppVersion> {

    sealed interface PreReleasePart : Comparable<PreReleasePart> {
        data class Numeric(val value: Long) : PreReleasePart {
            override fun compareTo(other: PreReleasePart): Int = when (other) {
                is Numeric -> value.compareTo(other.value)
                is AlphaNumeric -> -1 // Numeric identifiers always have lower precedence than non-numeric
            }
        }

        data class AlphaNumeric(val value: String) : PreReleasePart {
            override fun compareTo(other: PreReleasePart): Int = when (other) {
                is Numeric -> 1
                is AlphaNumeric -> value.compareTo(other.value)
            }
        }
    }

    val isPreRelease: Boolean
        get() = preReleaseParts.isNotEmpty()

    val normalizedString: String
        get() = buildString {
            append(coreParts.joinToString("."))
            if (preReleaseParts.isNotEmpty()) {
                append('-')
                append(
                    preReleaseParts.joinToString(".") { part ->
                        when (part) {
                            is PreReleasePart.Numeric -> part.value.toString()
                            is PreReleasePart.AlphaNumeric -> part.value
                        }
                    },
                )
            }
        }

    override fun compareTo(other: AppVersion): Int {
        val maxCore = maxOf(coreParts.size, other.coreParts.size)
        for (i in 0 until maxCore) {
            val left = coreParts.getOrElse(i) { 0 }
            val right = other.coreParts.getOrElse(i) { 0 }
            if (left != right) return left.compareTo(right)
        }

        // Stable release has higher precedence than a pre-release of the same core version
        if (preReleaseParts.isEmpty() && other.preReleaseParts.isEmpty()) return 0
        if (preReleaseParts.isEmpty()) return 1
        if (other.preReleaseParts.isEmpty()) return -1

        val minPre = minOf(preReleaseParts.size, other.preReleaseParts.size)
        for (i in 0 until minPre) {
            val cmp = preReleaseParts[i].compareTo(other.preReleaseParts[i])
            if (cmp != 0) return cmp
        }
        return preReleaseParts.size.compareTo(other.preReleaseParts.size)
    }

    companion object {
        fun parseOrNull(input: String?): AppVersion? {
            if (input.isNullOrBlank()) return null
            var cleaned = input.trim()
            if (cleaned.startsWith("v", ignoreCase = true)) {
                cleaned = cleaned.substring(1).trimStart()
            }
            // Strip SemVer build metadata (+...)
            val withoutBuild = cleaned.substringBefore('+').trim()
            if (withoutBuild.isEmpty()) return null

            val dashIndex = withoutBuild.indexOf('-')
            val coreSegment = if (dashIndex >= 0) withoutBuild.substring(0, dashIndex) else withoutBuild
            val preSegment = if (dashIndex >= 0) withoutBuild.substring(dashIndex + 1) else ""

            if (coreSegment.isEmpty()) return null
            val rawCoreParts = coreSegment.split('.')
            if (rawCoreParts.isEmpty()) return null

            val coreParts = ArrayList<Int>(rawCoreParts.size)
            for (part in rawCoreParts) {
                if (part.isEmpty() || !part.all { it.isDigit() }) return null
                val parsed = part.toIntOrNull() ?: return null
                coreParts.add(parsed)
            }

            val preParts = if (dashIndex >= 0) {
                if (preSegment.isEmpty()) return null
                val tokens = preSegment.split('.')
                if (tokens.any { it.isEmpty() }) return null
                tokens.map { token ->
                    val asLong = if (token.all { it.isDigit() }) token.toLongOrNull() else null
                    if (asLong != null) {
                        PreReleasePart.Numeric(asLong)
                    } else {
                        PreReleasePart.AlphaNumeric(token.lowercase())
                    }
                }
            } else {
                emptyList()
            }

            return AppVersion(
                raw = input.trim(),
                coreParts = coreParts,
                preReleaseParts = preParts,
            )
        }
    }
}

enum class VersionRelation {
    NEWER,
    CURRENT,
    OLDER,
    UNKNOWN,
}

data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val contentType: String,
)

data class GitHubRelease(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val publishedAt: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val parsedVersion: AppVersion?,
    val assets: List<ReleaseAsset>,
) {
    val displayTitle: String
        get() = name.ifBlank { tagName }

    val apkAsset: ReleaseAsset?
        get() {
            val apks = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) ||
                    asset.contentType.equals("application/vnd.android.package-archive", ignoreCase = true)
            }
            return apks.firstOrNull { it.name.contains("release", ignoreCase = true) }
                ?: apks.firstOrNull()
        }

    fun relationTo(currentVersion: AppVersion?): VersionRelation {
        val candidate = parsedVersion ?: return VersionRelation.UNKNOWN
        val current = currentVersion ?: return VersionRelation.UNKNOWN
        val cmp = candidate.compareTo(current)
        return when {
            cmp > 0 -> VersionRelation.NEWER
            cmp == 0 -> VersionRelation.CURRENT
            else -> VersionRelation.OLDER
        }
    }
}

sealed interface UpdateCheckOutcome {
    val currentVersionName: String
    val currentVersion: AppVersion?
    val recentReleases: List<GitHubRelease>

    data class UpdateAvailable(
        override val currentVersionName: String,
        override val currentVersion: AppVersion?,
        val latestRelease: GitHubRelease,
        override val recentReleases: List<GitHubRelease>,
    ) : UpdateCheckOutcome

    data class UpToDate(
        override val currentVersionName: String,
        override val currentVersion: AppVersion?,
        val latestRelease: GitHubRelease,
        override val recentReleases: List<GitHubRelease>,
    ) : UpdateCheckOutcome

    data class NoReleasesFound(
        override val currentVersionName: String,
        override val currentVersion: AppVersion?,
        override val recentReleases: List<GitHubRelease> = emptyList(),
    ) : UpdateCheckOutcome

    data class Error(
        override val currentVersionName: String,
        override val currentVersion: AppVersion?,
        val message: String,
        override val recentReleases: List<GitHubRelease> = emptyList(),
    ) : UpdateCheckOutcome
}

sealed interface ApkInstallLaunchResult {
    data object LaunchedInstaller : ApkInstallLaunchResult
    data object NeedsUnknownSourcesPermission : ApkInstallLaunchResult
    data class Failed(val message: String) : ApkInstallLaunchResult
}

data class OtaUiState(
    val currentVersionName: String = "1.0",
    val isChecking: Boolean = false,
    val autoCheckEnabled: Boolean = true,
    val includePrereleases: Boolean = false,
    val outcome: UpdateCheckOutcome? = null,
    val isDownloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadError: String? = null,
    val pendingInstallApk: File? = null,
    val needsInstallPermission: Boolean = false,
) {
    val hasUpdateAvailable: Boolean
        get() = outcome is UpdateCheckOutcome.UpdateAvailable

    val latestAvailableRelease: GitHubRelease?
        get() = (outcome as? UpdateCheckOutcome.UpdateAvailable)?.latestRelease
}

internal object SimpleJsonParser {
    fun parse(json: String): Any? {
        val reader = Reader(json)
        val value = reader.readValue()
        reader.skipWhitespace()
        if (!reader.isAtEnd()) {
            throw IllegalArgumentException("Unexpected trailing character at index ${reader.pos}")
        }
        return value
    }

    private class Reader(private val text: String) {
        var pos: Int = 0

        fun isAtEnd(): Boolean = pos >= text.length

        fun skipWhitespace() {
            while (pos < text.length && text[pos].isWhitespace()) {
                pos++
            }
        }

        fun readValue(): Any? {
            skipWhitespace()
            if (isAtEnd()) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Unexpected character '$ch' at index $pos")
            }
        }

        private fun readObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                expect(':')
                val value = readValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in object at index $pos")
                }
            }
        }

        private fun readArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                val value = readValue()
                list.add(value)
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in array at index $pos")
                }
            }
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < text.length) {
                val ch = text[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalArgumentException("Unterminated escape at $pos")
                        when (val esc = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) {
                                    throw IllegalArgumentException("Invalid unicode escape at $pos")
                                }
                                val hex = text.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Invalid hex '$hex' at $pos")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc' at $pos")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun readBoolean(): Boolean {
            return if (text.startsWith("true", pos)) {
                pos += 4
                true
            } else if (text.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean at index $pos")
            }
        }

        private fun readNull(): Any? {
            if (text.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalArgumentException("Invalid null literal at index $pos")
        }

        private fun readNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            while (pos < text.length && text[pos].isDigit()) pos++
            var isFloating = false
            if (pos < text.length && text[pos] == '.') {
                isFloating = true
                pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
                isFloating = true
                pos++
                if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
                while (pos < text.length && text[pos].isDigit()) pos++
            }
            val token = text.substring(start, pos)
            return if (isFloating) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$token'")
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number '$token'")
            }
        }

        private fun peek(expected: Char): Boolean = pos < text.length && text[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= text.length || text[pos] != expected) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos++
        }
    }
}

object OtaUpdater {
    const val GITHUB_OWNER: String = "rgocal"
    const val GITHUB_REPO: String = "Eyes-Up-Live-Wallpaper"
    const val RELEASES_API_URL: String =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
    const val RELEASES_PAGE_URL: String =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"
    const val AUTO_CHECK_INTERVAL_MS: Long = 6L * 60L * 60L * 1000L

    private const val PREFS_NAME = "ota_updater"
    private const val KEY_AUTO_CHECK = "auto_check_enabled"
    private const val KEY_INCLUDE_PRERELEASES = "include_prereleases"
    private const val KEY_LAST_CHECK_MS = "last_check_epoch_ms"

    fun isAutoCheckEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_CHECK, true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun isIncludePrereleases(context: Context): Boolean =
        prefs(context).getBoolean(KEY_INCLUDE_PRERELEASES, false)

    fun setIncludePrereleases(context: Context, include: Boolean) {
        prefs(context).edit().putBoolean(KEY_INCLUDE_PRERELEASES, include).apply()
    }

    fun shouldRunAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isAutoCheckEnabled(context)) return false
        val last = prefs(context).getLong(KEY_LAST_CHECK_MS, 0L)
        return nowMs - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun recordCheckTimestamp(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_CHECK_MS, nowMs).apply()
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    fun parseReleasesJson(json: String): List<GitHubRelease> {
        val root = SimpleJsonParser.parse(json) as? List<*>
            ?: throw IllegalArgumentException("Expected JSON array of releases")

        val results = ArrayList<GitHubRelease>(root.size)
        for (entry in root) {
            val obj = entry as? Map<*, *> ?: continue
            val tagName = (obj["tag_name"] as? String).orEmpty().trim()
            val name = (obj["name"] as? String).orEmpty().trim()
            val body = (obj["body"] as? String).orEmpty().trim()
            val htmlUrl = (obj["html_url"] as? String).orEmpty().trim()
            val publishedAt = ((obj["published_at"] as? String) ?: (obj["created_at"] as? String))
                .orEmpty()
                .trim()
            val isDraft = (obj["draft"] as? Boolean) ?: false
            val isPrerelease = (obj["prerelease"] as? Boolean) ?: false

            val rawAssets = obj["assets"] as? List<*> ?: emptyList<Any?>()
            val assets = rawAssets.mapNotNull { rawAsset ->
                val assetObj = rawAsset as? Map<*, *> ?: return@mapNotNull null
                val assetName = (assetObj["name"] as? String).orEmpty().trim()
                val downloadUrl = (assetObj["browser_download_url"] as? String).orEmpty().trim()
                if (assetName.isEmpty() || downloadUrl.isEmpty()) return@mapNotNull null
                val sizeBytes = (assetObj["size"] as? Number)?.toLong() ?: 0L
                val contentType = (assetObj["content_type"] as? String).orEmpty().trim()
                ReleaseAsset(
                    name = assetName,
                    downloadUrl = downloadUrl,
                    sizeBytes = sizeBytes,
                    contentType = contentType,
                )
            }

            val parsedVersion = AppVersion.parseOrNull(tagName) ?: AppVersion.parseOrNull(name)
            results.add(
                GitHubRelease(
                    tagName = tagName,
                    name = name,
                    body = body,
                    htmlUrl = htmlUrl.ifBlank { RELEASES_PAGE_URL },
                    publishedAt = publishedAt,
                    isDraft = isDraft,
                    isPrerelease = isPrerelease,
                    parsedVersion = parsedVersion,
                    assets = assets,
                ),
            )
        }
        return results
    }

    fun evaluateReleases(
        releases: List<GitHubRelease>,
        currentVersionName: String,
        includePrereleases: Boolean = false,
    ): UpdateCheckOutcome {
        val currentVersion = AppVersion.parseOrNull(currentVersionName)
        val nonDraftReleases = releases.filter { !it.isDraft }
        val eligibleReleases = nonDraftReleases.filter { includePrereleases || !it.isPrerelease }

        if (eligibleReleases.isEmpty()) {
            return UpdateCheckOutcome.NoReleasesFound(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                recentReleases = nonDraftReleases,
            )
        }

        val latestRelease = eligibleReleases
            .filter { it.parsedVersion != null }
            .maxWithOrNull { a, b ->
                val aVer = requireNotNull(a.parsedVersion)
                val bVer = requireNotNull(b.parsedVersion)
                aVer.compareTo(bVer)
            } ?: eligibleReleases.first()

        val latestVersion = latestRelease.parsedVersion
        val isNewer = if (latestVersion != null && currentVersion != null) {
            latestVersion > currentVersion
        } else {
            false
        }

        return if (isNewer) {
            UpdateCheckOutcome.UpdateAvailable(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                latestRelease = latestRelease,
                recentReleases = eligibleReleases,
            )
        } else {
            UpdateCheckOutcome.UpToDate(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                latestRelease = latestRelease,
                recentReleases = eligibleReleases,
            )
        }
    }

    suspend fun checkForUpdates(
        context: Context,
        includePrereleases: Boolean = isIncludePrereleases(context),
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        val currentVersionName = getCurrentVersionName(context)
        val currentVersion = AppVersion.parseOrNull(currentVersionName)
        try {
            val json = fetchUrlText(
                urlString = RELEASES_API_URL,
                userAgent = "EyesUpLive-Android/$currentVersionName",
            )
            val releases = parseReleasesJson(json)
            recordCheckTimestamp(context)
            evaluateReleases(
                releases = releases,
                currentVersionName = currentVersionName,
                includePrereleases = includePrereleases,
            )
        } catch (e: HttpStatusException) {
            val msg = when {
                e.statusCode == 403 || e.statusCode == 429 ->
                    "GitHub API rate limit reached. Try again later or open Releases on GitHub."
                e.statusCode == 404 ->
                    "GitHub repository releases could not be found."
                else ->
                    "GitHub returned HTTP ${e.statusCode} while checking releases."
            }
            UpdateCheckOutcome.Error(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                message = msg,
            )
        } catch (_: IOException) {
            UpdateCheckOutcome.Error(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                message = "Unable to reach GitHub. Check your internet connection.",
            )
        } catch (e: Exception) {
            UpdateCheckOutcome.Error(
                currentVersionName = currentVersionName,
                currentVersion = currentVersion,
                message = e.message ?: "Unexpected error while checking for updates.",
            )
        }
    }

    suspend fun downloadApk(
        context: Context,
        asset: ReleaseAsset,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous cached APKs so storage does not accumulate
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.isFile) existing.delete()
        }

        val safeName = asset.name
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "update.apk" }
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

        val targetFile = File(updatesDir, safeName)
        val tempFile = File(updatesDir, "$safeName.part")

        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionWithRedirects(
                urlString = asset.downloadUrl,
                accept = "application/octet-stream",
                userAgent = "EyesUpLive-Android/${getCurrentVersionName(context)}",
            )
            val code = connection.responseCode
            if (code !in 200..299) {
                throw HttpStatusException(code, "HTTP $code downloading APK")
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
            var downloaded = 0L
            onProgress(0L, totalBytes)

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > 0) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                throw IOException("Downloaded APK file was empty.")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        } finally {
            connection?.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkInstallLaunchResult.Failed("Downloaded APK is missing or empty.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return ApkInstallLaunchResult.NeedsUnknownSourcesPermission
        }
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ApkInstallLaunchResult.LaunchedInstaller
        } catch (e: Exception) {
            ApkInstallLaunchResult.Failed(e.message ?: "Could not open package installer.")
        }
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun formatPublishedDate(isoTimestamp: String): String {
        if (isoTimestamp.isBlank()) return ""
        return isoTimestamp.substringBefore('T').trim()
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f MB", mb)
        } else {
            String.format(java.util.Locale.US, "%.0f KB", kb)
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun fetchUrlText(urlString: String, userAgent: String): String {
        val connection = openConnectionWithRedirects(
            urlString = urlString,
            accept = "application/vnd.github+json",
            userAgent = userAgent,
            extraHeaders = mapOf("X-GitHub-Api-Version" to "2022-11-28"),
        )
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw HttpStatusException(code, "HTTP $code")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnectionWithRedirects(
        urlString: String,
        accept: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): HttpURLConnection {
        var currentUrl = urlString
        var redirects = 0
        while (true) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", userAgent)
                for ((key, value) in extraHeaders) {
                    setRequestProperty(key, value)
                }
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirects >= 5) {
                    throw HttpStatusException(code, "Too many or invalid redirects")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return connection
        }
    }

    private class HttpStatusException(
        val statusCode: Int,
        message: String,
    ) : IOException(message)
}
