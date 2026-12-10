package com.rslapp.feature.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rslapp.core.aiapi.*
import kotlinx.coroutines.launch

@Composable
fun AiChatScreen(
    client: AiClient,
    providers: List<AiProvider>
) {
    var selectedProviderId by remember(providers) { mutableStateOf(providers.firstOrNull()?.id) }
    val provider = providers.firstOrNull { it.id == selectedProviderId }
    var selectedModelId by remember(provider) { mutableStateOf(provider?.selectedModel()?.id) }
    val model = provider?.models?.firstOrNull { it.id == selectedModelId } ?: provider?.selectedModel()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val messages = remember { mutableStateListOf<AiMessage>() }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("چت هوش مصنوعی", style = MaterialTheme.typography.headlineSmall)
        if (providers.isEmpty()) {
            Text("ابتدا در بخش Providerها یک سرویس و حداقل یک مدل اضافه کن.")
        } else {
            var providerMenu by remember { mutableStateOf(false) }
            var modelMenu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { providerMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(provider?.name ?: "انتخاب Provider")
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
                        modifier = Modifier.fillMaxWidth()) { Text(model?.name ?: "انتخاب مدل") }
                    DropdownMenu(modelMenu, { modelMenu = false }) {
                        provider?.models?.forEach { item ->
                            DropdownMenuItem(text = { Text(item.name) }, onClick = {
                                selectedModelId = item.id; modelMenu = false
                            })
                        }
                    }
                }
            }
            Card(Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.Center) {
                        Text("گفت‌وگو را شروع کن", style = MaterialTheme.typography.titleLarge)
                        Text("Provider و مدل را برای این چت انتخاب کن.")
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(messages) { message ->
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
                                containerColor = if (message.role == "user") MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(if (message.role == "user") "شما" else "دستیار")
                                    Text(message.content)
                                }
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(prompt, { prompt = it }, Modifier.weight(1f),
                    label = { Text("پیام خود را بنویس…") }, maxLines = 4)
                Button(enabled = prompt.isNotBlank() && !busy && provider != null && model != null,
                    onClick = {
                        val currentProvider = provider ?: return@Button
                        val currentModel = model ?: return@Button
                        val text = prompt.trim(); prompt = ""
                        messages.add(AiMessage("user", text)); busy = true; error = null
                        scope.launch {
                            try {
                                val response = client.complete(currentProvider, currentModel, messages.toList())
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
