package com.rslapp.feature.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rslapp.core.aiapi.AiModel
import com.rslapp.core.aiapi.AiProvider
import java.util.UUID

private enum class AiSection { HOME, PROVIDERS, CHAT }

@Composable
fun AiModuleScreen(
    providers: List<AiProvider>,
    onProvidersChanged: (List<AiProvider>) -> Unit,
    chatContent: @Composable () -> Unit
) {
    var section by remember { mutableStateOf(AiSection.HOME) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (section != AiSection.HOME) {
            TextButton(onClick = { section = AiSection.HOME }) { Text("← بازگشت به هوش مصنوعی") }
        }
        when (section) {
            AiSection.HOME -> {
                Text("هوش مصنوعی", style = MaterialTheme.typography.headlineMedium)
                Text("مدیریت اتصال‌ها و گفت‌وگوها در یک هسته مشترک",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(onClick = { section = AiSection.PROVIDERS }, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Providerها و مدل‌ها", style = MaterialTheme.typography.titleLarge)
                        Text("افزودن سرویس، ثبت کلید API و تعریف مدل‌های متعدد")
                    }
                }
                Card(onClick = { section = AiSection.CHAT }, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("فضای چت", style = MaterialTheme.typography.titleLarge)
                        Text("شروع مکالمه و انتخاب Provider و مدل برای هر گفت‌وگو")
                    }
                }
                Text("${providers.size} اتصال ثبت‌شده", color = MaterialTheme.colorScheme.primary)
            }
            AiSection.PROVIDERS -> AiProvidersScreen(providers, onProvidersChanged)
            AiSection.CHAT -> chatContent()
        }
    }
}

@Composable
private fun AiProvidersScreen(
    providers: List<AiProvider>,
    onChanged: (List<AiProvider>) -> Unit
) {
    var editingProvider by remember { mutableStateOf<AiProvider?>(null) }
    var addingProvider by remember { mutableStateOf(false) }
    var modelProviderId by remember { mutableStateOf<String?>(null) }
    var editingModel by remember { mutableStateOf<AiModel?>(null) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Providerها", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { addingProvider = true; editingProvider = null }) { Text("افزودن Provider") }
        }
        if (providers.isEmpty()) {
            Text("هنوز Providerی اضافه نشده است. ابتدا یک اتصال بساز.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(providers, key = { it.id }) { provider ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(provider.name, style = MaterialTheme.typography.titleMedium)
                            Text(provider.baseUrl, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${provider.models.size} مدل")
                            provider.models.forEach { model ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(model.name)
                                        Text(model.modelId, style = MaterialTheme.typography.bodySmall)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { modelProviderId = provider.id; editingModel = null }) { Text("افزودن مدل") }
                                OutlinedButton(onClick = { editingProvider = provider; addingProvider = true }) { Text("ویرایش Provider") }
                                TextButton(onClick = { onChanged(providers.filterNot { it.id == provider.id }) }) { Text("حذف") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addingProvider) ProviderDialog(
        initial = editingProvider,
        onDismiss = { addingProvider = false },
        onSave = { value ->
            onChanged(if (editingProvider == null) providers + value
                else providers.map { if (it.id == value.id) value else it })
            addingProvider = false
        }
    )
    modelProviderId?.let { providerId ->
        val provider = providers.firstOrNull { it.id == providerId }
        if (provider != null) ModelDialog(editingModel, { modelProviderId = null; editingModel = null }) { model ->
            onChanged(providers.map { p ->
                if (p.id != providerId) p else p.copy(
                    models = if (editingModel == null) p.models + model else p.models.map { if (it.id == model.id) model else it },
                    selectedModelId = p.selectedModelId ?: model.id
                )
            })
            modelProviderId = null; editingModel = null
        }
    }
}

@Composable
private fun ProviderDialog(initial: AiProvider?, onDismiss: () -> Unit, onSave: (AiProvider) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var key by remember(initial) { mutableStateOf(initial?.apiKey.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "افزودن Provider" else "ویرایش Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام Provider") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("Base URL") }, singleLine = true)
                OutlinedTextField(key, { key = it }, label = { Text("API Key") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && url.startsWith("https://") && key.isNotBlank(),
            onClick = { onSave(AiProvider(initial?.id ?: UUID.randomUUID().toString(), name.trim(), url.trim(), key, initial?.models ?: emptyList(), initial?.selectedModelId)) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } })
}

@Composable
private fun ModelDialog(initial: AiModel?, onDismiss: () -> Unit, onSave: (AiModel) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var modelId by remember(initial) { mutableStateOf(initial?.modelId.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "افزودن مدل" else "ویرایش مدل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام نمایشی مدل") }, singleLine = true)
                OutlinedTextField(modelId, { modelId = it }, label = { Text("شناسه دقیق مدل در API") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && modelId.isNotBlank(),
            onClick = { onSave(AiModel(initial?.id ?: UUID.randomUUID().toString(), name.trim(), modelId.trim())) }) { Text("ذخیره مدل") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } })
}
