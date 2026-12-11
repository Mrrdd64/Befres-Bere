package ir.RSL.BefresBere.feature.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import ir.RSL.BefresBere.core.aiapi.*
import kotlinx.coroutines.launch
import java.util.UUID

private enum class AiSection { HOME, PROVIDERS, CHAT }

@Composable
fun AiModuleScreen(
    providers: List<AiProvider>,
    onProvidersChanged: (List<AiProvider>) -> Unit,
    aiClient: AiClient,
    chatContent: @Composable () -> Unit
) {
    var section by remember { mutableStateOf(AiSection.HOME) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (section != AiSection.HOME) TextButton(onClick = { section = AiSection.HOME }) {
            Text("‹  بازگشت به فضای هوش مصنوعی")
        }
        when (section) {
            AiSection.HOME -> {
                Text("هوش مصنوعی", style = MaterialTheme.typography.headlineMedium)
                Text("اتصال سرویس‌ها، شناسایی مدل‌ها و گفت‌وگو در یک فضای یکپارچه.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(onClick = { section = AiSection.PROVIDERS }, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("مدیریت Providerها", style = MaterialTheme.typography.titleLarge)
                        Text("اتصال سرویس، دریافت خودکار مدل‌ها و مدیریت مدل‌های سفارشی")
                    }
                }
                Card(onClick = { section = AiSection.CHAT }, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("گفت‌وگوی جدید", style = MaterialTheme.typography.titleLarge)
                        Text("انتخاب مستقل Provider و مدل، همراه با پیوست تصویر و فایل")
                    }
                }
                Text(providers.size.toString() + " اتصال ثبت‌شده", color = MaterialTheme.colorScheme.primary)
            }
            AiSection.PROVIDERS -> AiProvidersScreen(providers, onProvidersChanged, aiClient)
            AiSection.CHAT -> chatContent()
        }
    }
}

@Composable
private fun AiProvidersScreen(
    providers: List<AiProvider>,
    onChanged: (List<AiProvider>) -> Unit,
    aiClient: AiClient
) {
    var editingProvider by remember { mutableStateOf<AiProvider?>(null) }
    var addingProvider by remember { mutableStateOf(false) }
    var modelProviderId by remember { mutableStateOf<String?>(null) }
    var editingModel by remember { mutableStateOf<AiModel?>(null) }
    var discoveringId by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Providerها", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { addingProvider = true; editingProvider = null }) { Text("افزودن") }
        }
        Text("پروتکل API را متناسب با سرویس انتخاب کن. مدل‌ها در صورت پشتیبانی از API کشف، به‌صورت خودکار خوانده می‌شوند.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("نکته امنیتی: کلیدها روی دستگاه رمزنگاری می‌شوند، اما برای حساب‌های اصلی از کلید محدود با سقف مصرف و دسترسی مدل استفاده کن. برای استقرار سازمانی، پراکسی امن سمت سرور بهتر است.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        feedback?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }

        if (providers.isEmpty()) {
            Card(Modifier.fillMaxWidth()) { Text("هنوز Providerی ثبت نشده است.", Modifier.padding(18.dp)) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(providers, key = { it.id }) { provider ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(provider.name, style = MaterialTheme.typography.titleMedium)
                                    Text(provider.protocol.name.replace("_", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(provider.baseUrl, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(provider.models.size.toString() + " مدل", color = MaterialTheme.colorScheme.primary)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = discoveringId == null && provider.apiKey.isNotBlank(),
                                    onClick = {
                                        discoveringId = provider.id
                                        feedback = null
                                        scope.launch {
                                            try {
                                                val found = aiClient.discoverModels(provider)
                                                val merged = (provider.models + found).distinctBy { it.modelId }
                                                onChanged(providers.map { p ->
                                                    if (p.id == provider.id) p.copy(
                                                        models = merged,
                                                        selectedModelId = p.selectedModelId ?: merged.firstOrNull()?.id
                                                    ) else p
                                                })
                                                feedback = found.size.toString() + " مدل از " + provider.name + " شناسایی شد."
                                            } catch (e: Exception) {
                                                feedback = e.message ?: "دریافت مدل‌ها ناموفق بود."
                                            } finally { discoveringId = null }
                                        }
                                    }
                                ) {
                                    if (discoveringId == provider.id) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Text("خواندن مدل‌ها")
                                }
                                OutlinedButton(onClick = { modelProviderId = provider.id; editingModel = null }) {
                                    Text("مدل سفارشی +")
                                }
                            }
                            provider.models.forEach { model ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(model.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(model.modelId, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { modelProviderId = provider.id; editingModel = model }) { Text("ویرایش") }
                                    TextButton(onClick = {
                                        onChanged(providers.map { p ->
                                            if (p.id == provider.id) p.copy(
                                                models = p.models.filterNot { it.id == model.id },
                                                selectedModelId = if (p.selectedModelId == model.id) null else p.selectedModelId
                                            ) else p
                                        })
                                    }) { Text("حذف") }
                                }
                            }
                            Row {
                                TextButton(onClick = { editingProvider = provider; addingProvider = true }) { Text("ویرایش اتصال") }
                                TextButton(onClick = { onChanged(providers.filterNot { it.id == provider.id }) }) { Text("حذف Provider") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addingProvider) ProviderDialog(editingProvider, { addingProvider = false }) { value ->
        onChanged(if (editingProvider == null) providers + value else providers.map { if (it.id == value.id) value else it })
        addingProvider = false
    }
    modelProviderId?.let { id ->
        if (providers.any { it.id == id }) ModelDialog(editingModel, { modelProviderId = null; editingModel = null }) { model ->
            onChanged(providers.map { p ->
                if (p.id != id) p else p.copy(
                    models = if (editingModel == null) p.models + model else p.models.map { if (it.id == model.id) model else it },
                    selectedModelId = p.selectedModelId ?: model.id
                )
            })
            modelProviderId = null
            editingModel = null
        }
    }
}

@Composable
private fun ProviderDialog(initial: AiProvider?, onDismiss: () -> Unit, onSave: (AiProvider) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var key by remember(initial) { mutableStateOf(initial?.apiKey.orEmpty()) }
    var showApiKey by remember(initial) { mutableStateOf(false) }
    var protocol by remember(initial) { mutableStateOf(initial?.protocol ?: AiProtocol.OPENAI_CHAT_COMPLETIONS) }
    var protocolMenu by remember { mutableStateOf(false) }
    var presetMenu by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "افزودن Provider" else "ویرایش Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { presetMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("انتخاب سرویس آماده") }
                    DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                        listOf(
                            Triple("OpenAI", "https://api.openai.com/v1", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("APIEx Cloud", "https://apiex.cloud/api/v1", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("OpenRouter", "https://openrouter.ai/api/v1", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("DeepSeek", "https://api.deepseek.com", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("Groq", "https://api.groq.com/openai/v1", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("Together AI", "https://api.together.xyz/v1", AiProtocol.OPENAI_CHAT_COMPLETIONS),
                            Triple("Anthropic", "https://api.anthropic.com/v1", AiProtocol.ANTHROPIC_MESSAGES),
                            Triple("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", AiProtocol.GEMINI_GENERATE_CONTENT)
                        ).forEach { preset ->
                            DropdownMenuItem(text = { Text(preset.first) }, onClick = {
                                name = preset.first
                                url = preset.second
                                protocol = preset.third
                                presetMenu = false
                            })
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("نام سرویس") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("Base URL") }, singleLine = true)
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showApiKey = !showApiKey }) {
                            Text(if (showApiKey) "پنهان" else "نمایش")
                        }
                    }
                )
                Box {
                    OutlinedButton(onClick = { protocolMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("پروتکل: " + when (protocol) {
                            AiProtocol.OPENAI_CHAT_COMPLETIONS -> "OpenAI Chat Completions"
                            AiProtocol.ANTHROPIC_MESSAGES -> "Anthropic Messages"
                            AiProtocol.GEMINI_GENERATE_CONTENT -> "Google Gemini"
                        })
                    }
                    DropdownMenu(expanded = protocolMenu, onDismissRequest = { protocolMenu = false }) {
                        DropdownMenuItem(text = { Text("OpenAI-compatible / Chat Completions") }, onClick = { protocol = AiProtocol.OPENAI_CHAT_COMPLETIONS; protocolMenu = false })
                        DropdownMenuItem(text = { Text("Anthropic Messages") }, onClick = { protocol = AiProtocol.ANTHROPIC_MESSAGES; protocolMenu = false })
                        DropdownMenuItem(text = { Text("Google Gemini generateContent") }, onClick = { protocol = AiProtocol.GEMINI_GENERATE_CONTENT; protocolMenu = false })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.trim().startsWith("https://", ignoreCase = true) && key.isNotBlank(),
                onClick = {
                    onSave(AiProvider(
                        initial?.id ?: UUID.randomUUID().toString(), name.trim(), url.trim().trimEnd('/'),
                        key.trim(), initial?.models ?: emptyList(), initial?.selectedModelId, protocol
                    ))
                }
            ) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun ModelDialog(initial: AiModel?, onDismiss: () -> Unit, onSave: (AiModel) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var modelId by remember(initial) { mutableStateOf(initial?.modelId.orEmpty()) }
    var supportsVision by remember(initial) { mutableStateOf(initial?.supportsVision ?: false) }
    var supportsTools by remember(initial) { mutableStateOf(initial?.supportsTools ?: false) }
    var contextWindow by remember(initial) { mutableStateOf(initial?.contextWindow?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "افزودن مدل سفارشی" else "ویرایش مدل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام نمایشی مدل") }, singleLine = true)
                OutlinedTextField(modelId, { modelId = it }, label = { Text("شناسه دقیق مدل در API") }, singleLine = true)
                OutlinedTextField(contextWindow, { contextWindow = it.filter(Char::isDigit) },
                    label = { Text("پنجره متنی (تعداد توکن، اختیاری)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = supportsVision, onCheckedChange = { supportsVision = it })
                    Text("مدل از تصویر پشتیبانی می‌کند")
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = supportsTools, onCheckedChange = { supportsTools = it })
                    Text("مدل از ابزارها پشتیبانی می‌کند")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && modelId.isNotBlank(), onClick = {
                onSave(AiModel(initial?.id ?: UUID.randomUUID().toString(), name.trim(), modelId.trim(),
                    supportsVision, supportsTools, contextWindow.toIntOrNull()))
            }) { Text("ذخیره مدل") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
