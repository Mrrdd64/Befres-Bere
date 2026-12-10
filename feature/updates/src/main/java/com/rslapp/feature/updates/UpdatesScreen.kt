package com.rslapp.feature.updates

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private data class ReleaseUpdate(
    val versionCode: Int,
    val versionName: String,
    val changelog: String,
    val apkUrl: String,
    val sha256: String
)

private object UpdateService {
    private const val RELEASE_API = "https://api.github.com/repos/Mrrdd64/RSLapp/releases/latest"

    fun checkForUpdate(installedCode: Int): Pair<ReleaseUpdate?, String> {
        val releaseJson = getJson(RELEASE_API)
        val assets = releaseJson.getJSONArray("assets")
        var manifestUrl: String? = null
        var apkUrlFromRelease: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.getJSONObject(index)
            when (asset.optString("name")) {
                "update.json" -> manifestUrl = asset.optString("browser_download_url")
                else -> if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrlFromRelease = asset.optString("browser_download_url")
                }
            }
        }
        val manifestLink = manifestUrl ?: throw IOException("فایل اطلاعات نسخه در Release پیدا نشد.")
        val manifest = JSONObject(getText(manifestLink))
        val versionCode = manifest.getInt("versionCode")
        val versionName = manifest.getString("versionName")
        val apkName = manifest.getString("apkName")
        val checksum = manifest.getString("sha256").lowercase()
        val apkUrl = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name") == apkName }
            ?.optString("browser_download_url")
            ?.takeIf { it.isNotBlank() }
            ?: apkUrlFromRelease
            ?: throw IOException("فایل نصب این نسخه در Release پیدا نشد.")

        val update = ReleaseUpdate(
            versionCode = versionCode,
            versionName = versionName,
            changelog = manifest.optString("changelog", releaseJson.optString("body")),
            apkUrl = apkUrl,
            sha256 = checksum
        )
        return if (versionCode > installedCode) update to "نسخه جدید پیدا شد."
        else null to "برنامه شما به‌روز است."
    }

    fun downloadAndVerify(update: ReleaseUpdate, cacheDir: File): File {
        val directory = File(cacheDir, "updates").apply { mkdirs() }
        val apk = File(directory, "RSLapp-${update.versionName}.apk")
        URL(update.apkUrl).openConnection().apply {
            connectTimeout = 20000
            readTimeout = 60000
            setRequestProperty("User-Agent", "RSLAPP-Android")
        }.getInputStream().use { input ->
            apk.outputStream().use { output -> input.copyTo(output) }
        }
        val actual = MessageDigest.getInstance("SHA-256")
            .digest(apk.readBytes())
            .joinToString("") { "%02x".format(it) }
        if (!actual.equals(update.sha256, ignoreCase = true)) {
            apk.delete()
            throw IOException("بررسی صحت فایل نصب ناموفق بود؛ فایل حذف شد.")
        }
        return apk
    }

    private fun getJson(url: String): JSONObject = JSONObject(getText(url))

    private fun getText(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "RSLAPP-Android")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("خطای ارتباط با سرور: HTTP $code")
            return body
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
fun UpdatesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val packageInfo = remember {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    val installedCode = remember {
        if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode.toInt()
        else @Suppress("DEPRECATION") packageInfo.versionCode
    }
    val installedName = packageInfo.versionName ?: "نامشخص"

    var update by remember { mutableStateOf<ReleaseUpdate?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("در حال بررسی نسخه‌های منتشرشده…") }
    var changelog by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun check() {
        scope.launch {
            busy = true
            status = "در حال بررسی نسخه‌های منتشرشده…"
            try {
                val result = withContext(Dispatchers.IO) { UpdateService.checkForUpdate(installedCode) }
                update = result.first
                downloadedApk = null
                status = result.second
                changelog = result.first?.changelog.orEmpty()
            } catch (error: Exception) {
                status = error.message ?: "بررسی به‌روزرسانی انجام نشد."
            } finally {
                busy = false
            }
        }
    }

    fun download() {
        val selected = update ?: return
        scope.launch {
            busy = true
            status = "در حال دریافت و بررسی فایل نصب…"
            try {
                downloadedApk = withContext(Dispatchers.IO) {
                    UpdateService.downloadAndVerify(selected, context.cacheDir)
                }
                status = "فایل دریافت شد و صحت آن تأیید شد."
            } catch (error: Exception) {
                status = error.message ?: "دریافت فایل ناموفق بود."
            } finally {
                busy = false
            }
        }
    }

    fun install() {
        val apk = downloadedApk ?: return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            status = "اجازه نصب برنامه‌های ناشناس را فعال کن و سپس دوباره نصب را بزن."
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    LaunchedEffect(Unit) { check() }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("مرکز به‌روزرسانی", style = MaterialTheme.typography.headlineMedium)
            Text(
                "نسخه‌های رسمی RSLAPP را بررسی و نصب کن.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("نسخه نصب‌شده", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            "v$installedName",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                if (update != null) {
                    Text(
                        "نسخه جدید: ${update!!.versionName}",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (changelog.isNotBlank()) {
                        Text(changelog, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (downloadedApk == null && update != null) {
                    Button(onClick = { download() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("دریافت به‌روزرسانی")
                    }
                }
                if (downloadedApk != null) {
                    Button(onClick = { install() }, modifier = Modifier.fillMaxWidth()) {
                        Text("نصب نسخه جدید")
                    }
                }
                OutlinedButton(onClick = { check() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "لطفاً صبر کن…" else "بررسی دوباره")
                }
            }
        }

        Text(
            "برای نصب، اندروید تأیید نهایی را از شما می‌گیرد. فایل قبل از نصب با SHA-256 بررسی می‌شود.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
