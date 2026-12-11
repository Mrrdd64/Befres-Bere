package ir.RSL.BefresBere.feature.kojabere

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import ir.RSL.BefresBere.core.integrationapi.*
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun KojaBereScreen() {
    val context = LocalContext.current
    val client = remember(context) { IntegrationRuntime.get(context) }
    val connections = remember { mutableStateListOf<IntegrationConnection>().apply { addAll(client.connections()) } }
    val scope = rememberCoroutineScope()
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<IntegrationConnection?>(null) }
    var runningId by remember { mutableStateOf<String?>(null) }
    var resultId by remember { mutableStateOf<String?>(null) }
    var resultText by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("کجا بره؟", style = MaterialTheme.typography.headlineMedium)
        Text("مرکز اتصال سرویس‌ها و APIهای خارجی به بفرس بره.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("چندحسابی و چنداتصالی", style = MaterialTheme.typography.titleMedium)
                Text("برای یک Provider می‌توانی چند اتصال مستقل با توکن و تنظیمات جداگانه بسازی.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("اتصال‌های من (" + connections.size + ")", style = MaterialTheme.typography.titleLarge)
            Button(onClick = { editing = null; editorOpen = true }) { Text("اتصال جدید") }
        }
        if (connections.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("هنوز اتصالی نساخته‌ای.")
                    Text("یک اتصال Custom REST با آدرس HTTPS بساز.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(connections, key = { it.id }) { connection ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(connection.name, style = MaterialTheme.typography.titleMedium)
                                    Text(connection.method + " • Custom REST API",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = connection.enabled, onCheckedChange = {
                                    val updated = connection.copy(enabled = it)
                                    client.saveConnection(updated)
                                    updateConnection(connections, updated)
                                })
                            }
                            Text(connection.baseUrl, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (resultId == connection.id && resultText != null) {
                                Text(resultText!!, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = connection.enabled && runningId == null, onClick = {
                                    runningId = connection.id
                                    scope.launch {
                                        val result = client.execute(IntegrationAction(connection.id))
                                        resultId = connection.id
                                        resultText = if (result.success) {
                                            "موفق • HTTP " + result.statusCode + "\n" + result.responseBody.take(900)
                                        } else {
                                            "ناموفق • " + (result.error ?: "خطا") + "\n" + result.responseBody.take(500)
                                        }
                                        runningId = null
                                    }
                                }) { Text(if (runningId == connection.id) "در حال اجرا" else "آزمایش") }
                                OutlinedButton(onClick = { editing = connection; editorOpen = true }) { Text("ویرایش") }
                                TextButton(onClick = {
                                    client.deleteConnection(connection.id)
                                    connections.removeAll { it.id == connection.id }
                                    if (resultId == connection.id) { resultId = null; resultText = null }
                                }) { Text("حذف") }
                            }
                        }
                    }
                }
            }
        }
        Text("نسخه ۱.۰.۲: Custom REST خروجی و API داخلی رویدادها فعال است. دریافت رویداد از سرویس‌های خارجی و Polling در توسعه Providerهای بعدی تکمیل می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (editorOpen) {
        ConnectionEditor(editing, onDismiss = { editorOpen = false }, onSave = {
            client.saveConnection(it)
            updateConnection(connections, it)
            editorOpen = false
        })
    }
}

private fun updateConnection(list: SnapshotStateList<IntegrationConnection>, item: IntegrationConnection) {
    val index = list.indexOfFirst { it.id == item.id }
    if (index >= 0) list[index] = item else list.add(0, item)
}

@Composable
private fun ConnectionEditor(
    initial: IntegrationConnection?,
    onDismiss: () -> Unit,
    onSave: (IntegrationConnection) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var method by remember(initial) { mutableStateOf(initial?.method ?: "GET") }
    var authText by remember(initial) { mutableStateOf(initial?.authType?.name ?: "NONE") }
    var secret by remember(initial) { mutableStateOf(initial?.secret.orEmpty()) }
    var keyHeader by remember(initial) { mutableStateOf(initial?.apiKeyHeader ?: "X-API-Key") }
    var headers by remember(initial) { mutableStateOf(initial?.headersJson ?: "{}") }
    var body by remember(initial) { mutableStateOf(initial?.bodyTemplate ?: "{}") }
    var error by remember { mutableStateOf<String?>(null) }
    val auth = runCatching { IntegrationAuthType.valueOf(authText.trim().uppercase()) }
        .getOrDefault(IntegrationAuthType.NONE)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "اتصال سفارشی جدید" else "ویرایش اتصال") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام اتصال") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("آدرس کامل API (HTTPS)") }, singleLine = true)
                OutlinedTextField(method, { method = it.uppercase() }, label = { Text("متد: GET / POST / PUT / DELETE") }, singleLine = true)
                OutlinedTextField(authText, { authText = it.uppercase() }, label = { Text("احراز هویت: NONE / BEARER / API_KEY") }, singleLine = true)
                if (auth == IntegrationAuthType.API_KEY) {
                    OutlinedTextField(keyHeader, { keyHeader = it }, label = { Text("نام Header کلید") }, singleLine = true)
                }
                if (auth != IntegrationAuthType.NONE) {
                    OutlinedTextField(secret, { secret = it }, label = { Text("کلید / توکن") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                }
                OutlinedTextField(headers, { headers = it }, label = { Text("Headers در قالب JSON") }, minLines = 2, maxLines = 3)
                OutlinedTextField(body, { body = it }, label = { Text("بدنه درخواست JSON") }, minLines = 2, maxLines = 4)
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = when {
                    name.isBlank() -> "نام اتصال را وارد کن."
                    !url.startsWith("https://", true) -> "آدرس باید HTTPS باشد."
                    method !in setOf("GET", "POST", "PUT", "DELETE") -> "متد درخواست معتبر نیست."
                    authText.trim().uppercase() !in setOf("NONE", "BEARER", "API_KEY") -> "نوع احراز هویت معتبر نیست."
                    runCatching { org.json.JSONObject(headers.ifBlank { "{}" }) }.isFailure -> "Headers باید JSON معتبر باشد."
                    method != "GET" && runCatching { org.json.JSONObject(body.ifBlank { "{}" }) }.isFailure -> "بدنه باید JSON معتبر باشد."
                    auth != IntegrationAuthType.NONE && secret.isBlank() -> "کلید یا توکن را وارد کن."
                    else -> null
                }
                if (error == null) onSave(IntegrationConnection(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    providerId = "custom.http", name = name.trim(), baseUrl = url.trim(),
                    method = method, authType = auth, secret = secret, apiKeyHeader = keyHeader.trim(),
                    headersJson = headers.ifBlank { "{}" }, bodyTemplate = body.ifBlank { "{}" },
                    enabled = initial?.enabled ?: true
                ))
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
