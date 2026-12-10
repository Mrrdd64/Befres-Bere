package com.rslapp.feature.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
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
import com.rslapp.core.aiapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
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
    val messages = remember { mutableStateListOf<AiMessage>() }
    val pending = remember { mutableStateListOf<AiAttachment>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var providerMenu by remember { mutableStateOf(false) }
            var modelMenu by remember { mutableStateOf(false) }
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
                            enabled = !busy && (prompt.isNotBlank() || pending.isNotEmpty()) && provider != null && model != null,
                            onClick = {
                                val activeProvider = provider ?: return@Button
                                val activeModel = model ?: return@Button
                                messages.add(AiMessage("user", prompt.trim(), pending.toList()))
                                prompt = ""
                                pending.clear()
                                busy = true
                                error = null
                                scope.launch {
                                    try {
                                        val response = client.complete(activeProvider, activeModel, messages.toList())
                                        messages.add(AiMessage("assistant", response.content))
                                    } catch (e: Exception) {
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
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalArgumentException("فایل " + name + " قابل خواندن نیست.")
    require(bytes.size <= 10 * 1024 * 1024) { "حجم فایل " + name + " بیشتر از ۱۰ مگابایت است." }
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
