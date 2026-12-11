package ir.RSL.BefresBere.feature.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date

data class UpdateConfig(
    val owner: String,
    val repository: String,
    val productName: String,
    val channel: String = "stable"
)

private data class ReleaseUpdate(
    val versionCode: Long,
    val versionName: String,
    val changelog: String,
    val apkUrl: String,
    val apkName: String,
    val sha256: String,
    val releaseDate: String
)

private data class InstalledVersion(val code: Long, val name: String)

private object UpdateService {
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    fun installedVersion(context: Context): InstalledVersion {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return InstalledVersion(info.longVersionCodeCompat(), info.versionName ?: "نامشخص")
    }

    fun checkForUpdate(config: UpdateConfig, installedCode: Long): Pair<ReleaseUpdate?, String> {
        require(config.owner.matches(Regex("[A-Za-z0-9-]+"))) { "مالک مخزن نامعتبر است." }
        require(config.repository.matches(Regex("[A-Za-z0-9_.-]+"))) { "نام مخزن نامعتبر است." }
        require(config.channel.equals("stable", true) || config.channel.equals("beta", true)) {
            "کانال به‌روزرسانی باید stable یا beta باشد."
        }
        val base = "https://api.github.com/repos/${config.owner}/${config.repository}/releases"
        // Stable updates use GitHub's latest-release asset redirect. This avoids
        // unauthenticated REST API rate limits (HTTP 403) on devices checking updates.
        // Beta releases still use the API because GitHub has no "latest prerelease" asset route.
        val releaseJson: JSONObject?
        val manifest: JSONObject
        val apkUrlFromRelease: String?
        if (config.channel.equals("beta", true)) {
            val releases = JSONArray(getText("$base?per_page=20"))
            releaseJson = (0 until releases.length()).map { releases.getJSONObject(it) }
                .firstOrNull { !it.optBoolean("draft", true) && it.optBoolean("prerelease", false) }
                ?: throw IOException("نسخه‌ای برای کانال آزمایشی منتشر نشده است.")
            val assets = releaseJson.optJSONArray("assets")
                ?: throw IOException("فهرست فایل‌های انتشار موجود نیست.")
            val urls = mutableMapOf<String, String>()
            var manifestUrl: String? = null
            for (index in 0 until assets.length()) {
                val asset = assets.getJSONObject(index)
                val name = asset.optString("name")
                val label = asset.optString("label")
                val url = asset.optString("browser_download_url")
                if (url.isNotBlank()) {
                    if (name.isNotBlank()) urls[name] = url
                    if (label.isNotBlank()) urls[label] = url
                }
                if (name == "update.json") manifestUrl = url
            }
            manifest = JSONObject(getText(manifestUrl
                ?: throw IOException("فایل اطلاعات نسخه در Release پیدا نشد.")))
            apkUrlFromRelease = urls[manifest.optString("apkName")]
                ?: throw IOException("فایل APK معرفی‌شده در انتشار آزمایشی پیدا نشد.")
        } else {
            releaseJson = null
            val manifestUrl = "https://github.com/${config.owner}/${config.repository}/releases/latest/download/update.json"
            manifest = JSONObject(getText(manifestUrl))
            apkUrlFromRelease = null
        }
        val tag = releaseJson?.optString("tag_name")
        val versionCode = manifest.getLong("versionCode")
        val versionName = manifest.getString("versionName")
        val apkName = manifest.getString("apkName")
        val checksum = manifest.getString("sha256").lowercase()
        if (versionCode <= 0L || versionName.isBlank()) throw IOException("شماره نسخه در فایل انتشار نامعتبر است.")
        if (tag != null && !tag.equals("v$versionName", ignoreCase = true)) throw IOException("برچسب انتشار با شماره نسخه هماهنگ نیست.")
        if (!checksum.matches(Regex("[a-f0-9]{64}"))) throw IOException("مقدار SHA-256 معتبر نیست.")
        if (!apkName.endsWith(".apk", ignoreCase = true) || apkName.contains('/') || apkName.contains('\\')) {
            throw IOException("نام فایل نصب نامعتبر است.")
        }
        val apkUrl = apkUrlFromRelease
            ?: "https://github.com/${config.owner}/${config.repository}/releases/latest/download/$apkName"
        validateReleaseAssetUrl(apkUrl)
        val update = ReleaseUpdate(
            versionCode, versionName,
            manifest.optString("changelog", releaseJson?.optString("body").orEmpty()),
            apkUrl, apkName, checksum,
            releaseJson?.optString("published_at").orEmpty()
        )
        return if (versionCode > installedCode) update to "نسخه جدید پیدا شد."
        else null to "برنامه شما به‌روز است."
    }

    fun downloadAndVerify(
        context: Context,
        update: ReleaseUpdate,
        onProgress: (Long, Long) -> Unit
    ): File {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val apk = File(directory, update.apkName)
        if (apk.exists()) apk.delete()
        val connection = URL(update.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "بفرس بره-Android")
            connection.connect()
            if (connection.responseCode !in 200..299) throw IOException("خطای دریافت فایل: HTTP ${connection.responseCode}")
            if (connection.url.protocol != "https") throw IOException("ارتباط دانلود امن نیست.")
            val total = connection.contentLengthLong
            if (total > MAX_APK_BYTES) throw IOException("حجم فایل از حد مجاز بیشتر است.")
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            connection.inputStream.use { input ->
                apk.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        received += count
                        if (received > MAX_APK_BYTES) throw IOException("حجم فایل از حد مجاز بیشتر است.")
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        onProgress(received, total)
                    }
                }
            }
            if (total > 0 && received != total) throw IOException("دریافت فایل کامل نشد.")
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(update.sha256, ignoreCase = true)) {
                throw IOException("بررسی SHA-256 ناموفق بود؛ فایل دریافت‌شده معتبر نیست.")
            }
            validateApk(context, apk, update.versionCode, update.versionName)
            return apk
        } catch (error: Exception) {
            apk.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun validateApk(
        context: Context,
        apk: File,
        expectedVersionCode: Long,
        expectedVersionName: String
    ) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val candidate = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: throw IOException("فایل دانلودشده APK معتبر اندروید نیست.")
        if (candidate.packageName != context.packageName) {
            throw IOException("این فایل متعلق به برنامه دیگری است و نصب نخواهد شد.")
        }
        if (candidate.longVersionCodeCompat() != expectedVersionCode ||
            candidate.versionName != expectedVersionName) {
            throw IOException("شماره نسخه APK با اطلاعات انتشار یکسان نیست.")
        }
        val minimumSdk = candidate.applicationInfo?.minSdkVersion ?: 1
        if (minimumSdk > Build.VERSION.SDK_INT) {
            throw IOException("این نسخه با اندروید دستگاه سازگار نیست.")
        }
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val installedSigners = signerDigests(installed)
        val candidateSigners = signerDigests(candidate)
        if (installedSigners.isEmpty() || candidateSigners.isEmpty() || installedSigners != candidateSigners) {
            throw IOException("امضای APK با برنامه نصب‌شده مطابقت ندارد؛ نصب به‌روزرسانی متوقف شد.")
        }
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.toList().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toList().orEmpty()
        }
        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun validateReleaseAssetUrl(value: String) {
        val uri = Uri.parse(value)
        if (uri.scheme != "https" || uri.host != "github.com") {
            throw IOException("آدرس فایل انتشار خارج از GitHub یا ناامن است.")
        }
    }

    private fun getJson(address: String): JSONObject = JSONObject(getText(address))

    private fun getText(address: String): String {
        val url = URL(address)
        if (url.protocol != "https" || url.host != "api.github.com" && url.host != "github.com") {
            throw IOException("آدرس سرور به‌روزرسانی مجاز نیست.")
        }
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "بفرس بره-Android")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("خطای ارتباط با سرور: HTTP $code")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun PackageInfo.longVersionCodeCompat(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else @Suppress("DEPRECATION") versionCode.toLong()
}

private class UpdateHistory(context: Context) {
    private val preferences = context.getSharedPreferences("update_history", Context.MODE_PRIVATE)

    fun record(version: InstalledVersion) {
        val entries = try { JSONArray(preferences.getString("entries", "[]")) } catch (_: Exception) { JSONArray() }
        if ((0 until entries.length()).any { entries.optJSONObject(it)?.optLong("code") == version.code }) return
        val next = JSONArray().put(JSONObject().put("code", version.code).put("name", version.name).put("time", System.currentTimeMillis()))
        for (index in 0 until minOf(entries.length(), 9)) next.put(entries.getJSONObject(index))
        preferences.edit().putString("entries", next.toString()).apply()
    }

    fun entries(): List<String> {
        val entries = try { JSONArray(preferences.getString("entries", "[]")) } catch (_: Exception) { JSONArray() }
        return (0 until entries.length()).mapNotNull { index ->
            entries.optJSONObject(index)?.let { item ->
                val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(Date(item.optLong("time")))
                "v${item.optString("name")}  •  $date"
            }
        }
    }
}

@Composable
fun UpdatesScreen(config: UpdateConfig) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val history = remember { UpdateHistory(context) }
    var installed by remember { mutableStateOf(UpdateService.installedVersion(context)) }
    var update by remember { mutableStateOf<ReleaseUpdate?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("در حال بررسی نسخه‌های منتشرشده…") }
    var changelog by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var receivedBytes by remember { mutableStateOf(0L) }
    var totalBytes by remember { mutableStateOf(0L) }
    var historyItems by remember { mutableStateOf(history.entries()) }

    fun refreshInstalledVersion() {
        installed = UpdateService.installedVersion(context)
        history.record(installed)
        historyItems = history.entries()
    }

    fun check() {
        if (busy) return
        scope.launch {
            busy = true
            status = "در حال بررسی نسخه‌های منتشرشده…"
            try {
                refreshInstalledVersion()
                val result = withContext(Dispatchers.IO) {
                    UpdateService.checkForUpdate(config, installed.code)
                }
                update = result.first
                downloadedApk = null
                progress = 0f
                status = result.second
                changelog = result.first?.changelog.orEmpty()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                status = error.message ?: "بررسی به‌روزرسانی انجام نشد."
            } finally {
                busy = false
            }
        }
    }

    fun download() {
        val selected = update ?: return
        if (busy) return
        scope.launch {
            busy = true
            progress = 0f
            receivedBytes = 0L
            totalBytes = 0L
            status = "در حال دریافت فایل نصب…"
            try {
                downloadedApk = withContext(Dispatchers.IO) {
                    UpdateService.downloadAndVerify(context, selected) { received, total ->
                        receivedBytes = received
                        totalBytes = total
                        progress = if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else 0f
                    }
                }
                progress = 1f
                status = "فایل دریافت شد؛ SHA-256، شناسه برنامه، نسخه و امضای آن تأیید شد."
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                status = error.message ?: "دریافت فایل ناموفق بود."
                downloadedApk = null
            } finally {
                busy = false
            }
        }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()) {
            status = "اجازه نصب فعال شد؛ اکنون نصب را انتخاب کن."
        } else {
            status = "اجازه نصب هنوز فعال نشده است."
        }
    }

    fun install() {
        val apk = downloadedApk ?: return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            installPermissionLauncher.launch(intent)
            status = "پس از فعال‌کردن اجازه نصب، به همین صفحه برگرد."
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
        } catch (error: Exception) {
            status = error.message ?: "بازکردن نصب‌کننده اندروید ممکن نشد."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshInstalledVersion()
                if (downloadedApk != null && Build.VERSION.SDK_INT >= 26 &&
                    context.packageManager.canRequestPackageInstalls() && status.contains("اجازه نصب")) {
                    status = "اجازه نصب فعال شد؛ اکنون نصب را انتخاب کن."
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        history.record(installed)
        historyItems = history.entries()
        check()
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("مرکز به‌روزرسانی", style = MaterialTheme.typography.headlineMedium)
            Text(
                "${config.productName}  •  کانال ${config.channel}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("نسخه نصب‌شده", style = MaterialTheme.typography.titleMedium)
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                        Text("v${installed.name}", modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                if (busy && totalBytes > 0L) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("${(progress * 100).toInt()}٪  •  ${receivedBytes / 1024} از ${totalBytes / 1024} کیلوبایت",
                        style = MaterialTheme.typography.labelSmall)
                } else if (busy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (update != null) {
                    Text("نسخه جدید: ${update!!.versionName}", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge)
                    if (update!!.releaseDate.isNotBlank()) {
                        Text("تاریخ انتشار: ${update!!.releaseDate.take(10)}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (changelog.isNotBlank()) Text(changelog, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (downloadedApk == null) {
                        Button(onClick = { download() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("دریافت به‌روزرسانی")
                        }
                    } else {
                        Button(onClick = { install() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text("نصب نسخه جدید")
                        }
                    }
                }
                OutlinedButton(onClick = { check() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "لطفاً صبر کن…" else "بررسی دوباره")
                }
            }
        }
        if (historyItems.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تاریخچه نسخه‌های ثبت‌شده", style = MaterialTheme.typography.titleMedium)
                    historyItems.forEach { Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        Text(
            "فایل پیش از نصب از نظر صحت، شناسه بسته، شماره نسخه و امضای دیجیتال بررسی می‌شود. نصب نهایی با تأیید اندروید انجام می‌شود.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
