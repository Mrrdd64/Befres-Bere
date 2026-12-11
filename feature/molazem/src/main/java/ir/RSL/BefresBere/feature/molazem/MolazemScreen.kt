package ir.RSL.BefresBere.feature.molazem

import ir.RSL.BefresBere.core.orchestrationapi.*
import ir.RSL.BefresBere.core.integrationapi.IntegrationConnection
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID

@Composable
fun MolazemScreen(repository: AutomationRepository, availableConnections: List<IntegrationConnection> = emptyList(), modifier: Modifier = Modifier) {
    var refresh by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("telegram.bot") }
    var eventType by remember { mutableStateOf("telegram.bot.message") }
    var filter by remember { mutableStateOf("{}") }
    var connection by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("sendMessage") }
    var body by remember { mutableStateOf("{\"text\":\"پیام جدید دریافت شد\"}") }
    var error by remember { mutableStateOf<String?>(null) }
    var connectionMenu by remember { mutableStateOf(false) }
    val definitions = remember(refresh) { repository.all() }

    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("مُلازِم", style = MaterialTheme.typography.headlineSmall)
        Text("ساخت و مدیریت قواعدی که رویدادهای ورودی را به درخواست اجرایی تبدیل می‌کنند.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("نام اتوماسیون") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(provider, { provider = it }, Modifier.weight(1f), label = { Text("شناسه Provider") }, singleLine = true)
            OutlinedTextField(eventType, { eventType = it }, Modifier.weight(1f), label = { Text("نوع رویداد") }, singleLine = true)
        }
        OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), label = { Text("شرط رویداد (JSON)") }, singleLine = true)
        if (availableConnections.isNotEmpty()) {
            Box {
                OutlinedButton(onClick = { connectionMenu = true }) {
                    Text(availableConnections.firstOrNull { it.id == connection }?.let { it.name + " • " + it.providerId } ?: "انتخاب اتصال مقصد")
                }
                DropdownMenu(expanded = connectionMenu, onDismissRequest = { connectionMenu = false }) {
                    availableConnections.forEach { item ->
                        DropdownMenuItem(text = { Text(item.name + " • " + item.providerId) }, onClick = {
                            connection = item.id
                            provider = item.providerId
                            eventType = item.providerId + ".message"
                            method = if (item.providerId == "telegram.bot" || item.providerId == "bale.bot") "sendMessage" else item.method
                            connectionMenu = false
                        })
                    }
                }
            }
        }
        OutlinedTextField(connection, { connection = it }, Modifier.fillMaxWidth(), label = { Text("شناسه اتصال مقصد") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(method, { method = it }, Modifier.weight(.35f), label = { Text("متد") }, singleLine = true)
            OutlinedTextField(body, { body = it }, Modifier.weight(.65f), label = { Text("بدنه درخواست JSON") }, minLines = 2)
        }
        Text("متغیرها: {{event.id}}، {{event.provider}}، {{event.type}}، {{event.payload}}",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                runCatching {
                    require(name.isNotBlank()) { "نام اتوماسیون الزامی است." }
                    require(provider.isNotBlank() && eventType.isNotBlank()) { "Provider و نوع رویداد الزامی‌اند." }
                    require(connection.isNotBlank()) { "شناسه اتصال مقصد الزامی است." }
                    org.json.JSONObject(filter)
                    org.json.JSONObject(body)
                    val now = System.currentTimeMillis()
                    val previous = editingId?.let(repository::find)
                    val actionId = previous?.actions?.firstOrNull()?.id ?: UUID.randomUUID().toString()
                    repository.save(AutomationDefinition(
                        previous?.id ?: UUID.randomUUID().toString(), name.trim(),
                        AutomationTrigger(provider.trim(), eventType.trim(), filter.trim()),
                        listOf(AutomationAction(actionId, connection.trim(), method.trim().uppercase(), body)),
                        previous?.enabled ?: true, previous?.createdAtEpochMillis ?: now, now
                    ))
                    editingId = null; name = ""; error = null; refresh++
                }.onFailure { error = it.message ?: "ذخیره‌سازی ناموفق بود." }
            }, enabled = name.isNotBlank() && connection.isNotBlank()) {
                Text(if (editingId == null) "ذخیره اتوماسیون" else "ثبت تغییرات")
            }
            if (editingId != null) OutlinedButton(onClick = {
                editingId = null; name = ""; error = null
            }) { Text("انصراف") }
        }
        HorizontalDivider()
        Text("اتوماسیون‌های ثبت‌شده (${definitions.size})", style = MaterialTheme.typography.titleMedium)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(definitions, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        Text(item.trigger.providerId + " • " + item.trigger.eventType, style = MaterialTheme.typography.bodySmall)
                        Text("مقصد: " + item.actions.joinToString { it.connectionId }, style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Switch(item.enabled, { enabled ->
                                repository.save(item.copy(enabled = enabled, updatedAtEpochMillis = System.currentTimeMillis())); refresh++
                            })
                            Text(if (item.enabled) "فعال" else "غیرفعال")
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                editingId = item.id; name = item.name; provider = item.trigger.providerId
                                eventType = item.trigger.eventType; filter = item.trigger.filterJson
                                item.actions.firstOrNull()?.let { connection = it.connectionId; method = it.method; body = it.bodyTemplate }
                                error = null
                            }) { Text("ویرایش") }
                            TextButton(onClick = { repository.delete(item.id); refresh++ }) { Text("حذف") }
                        }
                    }
                }
            }
        }
    }
}
