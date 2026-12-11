package ir.RSL.BefresBere.feature.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ir.RSL.BefresBere.core.aiapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.io.ByteArrayOutputStream
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

@Composable
fun AiChatScreen(client: AiClient, providers: List<AiProvider>) {
    var selectedProviderId by remember(providers) { mutableStateOf(providers.firstOrNull()?.id) }
    val provider = providers.firstOrNull { it.id == selectedProviderId }
    var selectedModelId by remember(provider) { mutableStateOf(provider?.selectedModel()?.id) }
    val model = provider?.models?.firstOrNull { it.id == selectedModelId } ?: provider?.selectedModel()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val messages = remember { mutableStateListOf<AiMessage>() }
    var historyLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        val restored = withContext(Dispatchers.IO) { loadChatHistory(context) }
        messages.addAll(restored)
        historyLoaded = true
    }
    val pending = remember { mutableStateListOf<AiAttachment>() }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            error = null
            uris.forEach { uri ->
                try { pending.add(readAttachment(context, uri)) }
                catch (e: Exception) { error = e.message ?: "خواندن فایل ناموفق بود." }
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            var providerMenu by remember { mutableStateOf(false) }
            var modelMenu by remember { mutableStateOf(false) }
            var showClearHistory by remember { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { providerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(provider?.name ?: "انتخاب Provider", maxLines = 1)
                }
                DropdownMenu(providerMenu, { providerMenu = false }) {
                    providers.forEach { item ->
                        DropdownMenuItem(text = { Text(item.name) }, onClick = {
                            selectedProviderId = item.id
                            selectedModelId = item.selectedModel()?.id
                            providerMenu = false
                        })
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { modelMenu = true }, enabled = provider?.models?.isNotEmpty() == true,
                    modifier = Modifier.fillMaxWidth()) { Text(model?.name ?: "انتخاب مدل", maxLines = 1) }
                DropdownMenu(modelMenu, { modelMenu = false }) {
                    provider?.models?.forEach { item ->
                        DropdownMenuItem(text = { Text(item.name) }, onClick = {
                            selectedModelId = item.id
                            modelMenu = false
                        })
                    }
                }
            }
            TextButton(onClick = { showClearHistory = true }, enabled = messages.isNotEmpty() && !busy) { Text("پاک‌کردن") }
            if (showClearHistory) AlertDialog(
                onDismissRequest = { showClearHistory = false },
                title = { Text("پاک‌کردن تاریخچه") },
                text = { Text("تمام پیام‌های ذخیره‌شدهٔ این گفت‌وگو پاک شوند؟") },
                confirmButton = {
                    TextButton(onClick = {
                        messages.clear()
                        scope.launch(Dispatchers.IO) { clearChatHistory(context) }
                        showClearHistory = false
                    }) { Text("پاک‌کردن") }
                },
                dismissButton = { TextButton(onClick = { showClearHistory = false }) { Text("انصراف") } }
            )
        }

        if (providers.isEmpty()) {
            Card(Modifier.fillMaxWidth()) { Text("برای شروع، ابتدا یک Provider و مدل اضافه کن.", Modifier.padding(16.dp)) }
        } else {
            Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("گفت‌وگوی تازه", style = MaterialTheme.typography.headlineSmall)
                        Text("پیام بنویس یا تصویر و سند متنی پیوست کن.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(messages) { _, message ->
                            Column(Modifier.fillMaxWidth(),
                                horizontalAlignment = if (message.role == "user") Alignment.End else Alignment.Start) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (message.role == "user") MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(.92f)
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(if (message.role == "user") "شما" else "دستیار",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary)
                                        if (message.content.isNotBlank()) Text(message.content)
                                        message.attachments.forEach { Text("📎 " + it.name, style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (pending.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pending.forEach { attachment ->
                        AssistChip(onClick = { pending.remove(attachment) },
                            label = { Text("× " + attachment.name, maxLines = 1) })
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(),
                        placeholder = { Text("پیام خود را بنویس…") }, minLines = 1, maxLines = 5)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy) { Text("＋ پیوست") }
                        Button(
                            enabled = historyLoaded && !busy && (prompt.isNotBlank() || pending.isNotEmpty()) && provider != null && model != null,
                            onClick = {
                                val activeProvider = provider ?: return@Button
                                val activeModel = model ?: return@Button
                                messages.add(AiMessage("user", prompt.trim(), pending.toList()))
                                prompt = ""
                                pending.clear()
                                busy = true
                                error = null
                                scope.launch {
                                    withContext(Dispatchers.IO) { saveChatHistory(context, messages.toList()) }
                                    try {
                                        val response = client.complete(activeProvider, activeModel, messages.toList())
                                        messages.add(AiMessage("assistant", response.content))
                                        withContext(Dispatchers.IO) { saveChatHistory(context, messages.toList()) }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.IO) { saveChatHistory(context, messages.toList()) }
                                        error = e.message ?: "ارتباط با سرویس ناموفق بود."
                                    } finally { busy = false }
                                }
                            }
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("ارسال")
                        }
                    }
                }
            }
        }
    }
}

private suspend fun readAttachment(context: Context, uri: Uri): AiAttachment = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: "attachment"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 10 * 1024 * 1024) { "حجم فایل " + name + " بیشتر از ۱۰ مگابایت است." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IllegalArgumentException("فایل " + name + " قابل خواندن نیست.")
    when {
        mime.startsWith("image/") -> AiAttachment(name, mime, base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP))
        mime == "application/pdf" || name.endsWith(".pdf", ignoreCase = true) -> {
            PDFBoxResourceLoader.init(context)
            val document = PDDocument.load(bytes)
            val extracted = try { PDFTextStripper().getText(document) } finally { document.close() }
            require(extracted.isNotBlank()) { "متنی از PDF استخراج نشد؛ ممکن است فایل اسکن‌شده باشد." }
            AiAttachment(name, "text/plain", textContent = extracted)
        }
        mime.startsWith("text/") || name.substringAfterLast('.', "").lowercase(Locale.ROOT) in
            setOf("txt", "md", "csv", "json", "xml", "html", "log") ->
            AiAttachment(name, mime, textContent = String(bytes, Charsets.UTF_8))
        else -> throw IllegalArgumentException("فعلاً تصویر و فایل‌های متنی پشتیبانی می‌شوند؛ فایل " + name + " از نوع " + mime + " قابل استخراج نیست.")
    }
}


/**
 * Encrypted local chat transcript. Binary attachment payloads are intentionally not
 * persisted; only their names and extracted text are retained to keep storage bounded.
 */
private fun saveChatHistory(context: Context, messages: List<AiMessage>) {
    val array = JSONArray()
    messages.takeLast(100).forEach { message ->
        array.put(JSONObject().apply {
            put("role", message.role)
            put("content", message.content)
            put("attachments", JSONArray().apply {
                message.attachments.forEach { attachment ->
                    put(JSONObject().put("name", attachment.name).put("mimeType", attachment.mimeType)
                        .put("textContent", attachment.textContent ?: "[محتوای فایل باینری در تاریخچه ذخیره نشده است]"))
                }
            })
        })
    }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, chatHistoryKey())
    val encrypted = cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
    context.getSharedPreferences("befresbere_ai_chat", Context.MODE_PRIVATE).edit()
        .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
        .putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
}

private fun loadChatHistory(context: Context): List<AiMessage> {
    val prefs = context.getSharedPreferences("befresbere_ai_chat", Context.MODE_PRIVATE)
    val iv = prefs.getString("iv", null) ?: return emptyList()
    val data = prefs.getString("data", null) ?: return emptyList()
    return runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, chatHistoryKey(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        val array = JSONArray(String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8))
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            val attachmentArray = item.optJSONArray("attachments") ?: JSONArray()
            val attachments = (0 until attachmentArray.length()).map { j ->
                val attachment = attachmentArray.getJSONObject(j)
                AiAttachment(attachment.getString("name"), attachment.getString("mimeType"),
                    textContent = attachment.optString("textContent").takeIf { it.isNotBlank() })
            }
            AiMessage(item.getString("role"), item.optString("content"), attachments)
        }
    }.getOrDefault(emptyList())
}

private fun clearChatHistory(context: Context) {
    context.getSharedPreferences("befresbere_ai_chat", Context.MODE_PRIVATE).edit().clear().apply()
}

private fun chatHistoryKey(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey("befresbere.ai.chat.history.v1", null) as? SecretKey)?.let { return it }
    val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
    generator.init(KeyGenParameterSpec.Builder("befresbere.ai.chat.history.v1",
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true).build())
    return generator.generateKey()
}
