package com.rslapp.feature.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rslapp.core.aiapi.*
import kotlinx.coroutines.launch

@Composable
fun AiChatScreen(
    client: AiClient,
    initialProvider: AiProviderConfig,
    initialApiKey: String,
    onSaveSettings: (AiProviderConfig, String) -> Unit
) {
    var providerName by remember { mutableStateOf(initialProvider.name) }
    var baseUrl by remember { mutableStateOf(initialProvider.baseUrl) }
    var modelId by remember { mutableStateOf(initialProvider.modelId) }
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var prompt by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(initialApiKey.isBlank()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<AiMessage>() }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("دستیار هوشمند", style = MaterialTheme.typography.headlineMedium)
                Text("موتور مشترک هوش مصنوعی RSLAPP", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { showSettings = !showSettings }) {
                Text(if (showSettings) "بازگشت به چت" else "تنظیمات اتصال")
            }
        }
        if (showSettings) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تنظیم Provider و Model", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(providerName, { providerName = it }, label = { Text("نام Provider") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(baseUrl, { baseUrl = it }, label = { Text("Base URL") },
                        placeholder = { Text("https://api.example.com/v1") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(modelId, { modelId = it }, label = { Text("Model ID") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(apiKey, { apiKey = it }, label = { Text("API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Text("کلید با Android Keystore رمزگذاری و در حافظه خصوصی برنامه ذخیره می‌شود.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        runCatching { AiProviderConfig(providerName.trim(), baseUrl.trim(), modelId.trim()) }
                            .onSuccess { onSaveSettings(it, apiKey); error = null; showSettings = false }
                            .onFailure { error = it.message ?: "تنظیمات نامعتبر است." }
                    }, modifier = Modifier.fillMaxWidth(),
                        enabled = providerName.isNotBlank() && baseUrl.isNotBlank() && modelId.isNotBlank() && apiKey.isNotBlank()
                    ) { Text("ذخیره تنظیمات") }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        } else {
            Card(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
                        Text("گفت‌وگو را شروع کن", style = MaterialTheme.typography.titleLarge)
                        Text("$providerName  •  $modelId", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(messages) { message ->
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                                containerColor = if (message.role == "user") MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(if (message.role == "user") "شما" else "هوش مصنوعی",
                                        style = MaterialTheme.typography.labelMedium)
                                    Text(message.content, Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(prompt, { prompt = it }, Modifier.weight(1f),
                    label = { Text("پیام خود را بنویس…") }, maxLines = 4)
                Button(enabled = prompt.isNotBlank() && !busy, onClick = {
                    val text = prompt.trim()
                    prompt = ""
                    messages.add(AiMessage("user", text))
                    busy = true; error = null
                    scope.launch {
                        try {
                            val response = client.complete(
                                AiProviderConfig(providerName.trim(), baseUrl.trim(), modelId.trim()),
                                apiKey, messages.toList()
                            )
                            messages.add(AiMessage("assistant", response.content))
                        } catch (e: Exception) {
                            error = e.message ?: "ارتباط با سرویس ناموفق بود."
                        } finally { busy = false }
                    }
                }) { if (busy) CircularProgressIndicator() else Text("ارسال") }
            }
        }
    }
}
