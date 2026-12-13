package ir.RSL.BefresBere.feature.molazem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.RSL.BefresBere.core.integrationapi.IntegrationConnection
import ir.RSL.BefresBere.core.orchestrationapi.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private data class ActionDraft(
    val id: String = UUID.randomUUID().toString(),
    val connectionId: String = "",
    val method: String = "sendMessage",
    val body: String = "{{event.text}}"
)

@Composable
fun MolazemScreen(
    repository: AutomationRepository,
    availableConnections: List<IntegrationConnection> = emptyList(),
    modifier: Modifier = Modifier
) {
    var refresh by remember { mutableIntStateOf(0) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showDeleteId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var triggerConnectionId by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("") }
    var conditionPath by remember { mutableStateOf("") }
    var conditionOperator by remember { mutableStateOf("contains") }
    var conditionValue by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val actionDrafts = remember { mutableStateListOf<ActionDraft>() }
    val definitions = remember(refresh) { repository.all() }
    val triggerConnection = availableConnections.firstOrNull { it.id == triggerConnectionId }
    val triggerEvents = eventTypesFor(triggerConnection?.providerId.orEmpty())

    fun resetEditor(item: AutomationDefinition? = null) {
        editingId = item?.id
        name = item?.name.orEmpty()
        val source = item?.trigger
        triggerConnectionId = source?.connectionId
            ?: availableConnections.firstOrNull { it.providerId == source?.providerId }?.id
            ?: availableConnections.firstOrNull { it.providerId in setOf("bale.bot", "telegram.bot", "email.smtp", "website.rest") }?.id
            ?: ""
        eventType = source?.eventType
            ?: eventTypesFor(availableConnections.firstOrNull { it.id == triggerConnectionId }?.providerId.orEmpty()).firstOrNull().orEmpty()
        conditionPath = ""
        conditionOperator = "contains"
        conditionValue = ""
        if (source != null) {
            runCatching {
                val filter = JSONObject(source.filterJson)
                val conditions = filter.optJSONArray("\$conditions")
                if (conditions != null && conditions.length() > 0) {
                    val first = conditions.getJSONObject(0)
                    conditionPath = first.optString("path")
                    conditionOperator = first.optString("operator", "contains")
                    conditionValue = first.optString("value")
                }
            }
        }
        actionDrafts.clear()
        item?.actions?.forEach { action ->
            val connection = availableConnections.firstOrNull { it.id == action.connectionId }
            val isBot = connection?.providerId == "bale.bot" || connection?.providerId == "telegram.bot"
            val body = if (isBot) runCatching { JSONObject(action.bodyTemplate).optString("text", "") }.getOrDefault(action.bodyTemplate) else action.bodyTemplate
            actionDrafts.add(ActionDraft(action.id, action.connectionId, action.method, body))
        }
        if (actionDrafts.isEmpty()) {
            val first = availableConnections.firstOrNull { it.providerId in setOf("bale.bot", "telegram.bot") }
                ?: availableConnections.firstOrNull()
            if (first != null) actionDrafts.add(defaultAction(first))
        }
        error = null
    }

    val saveAutomation: () -> Unit = {
        runCatching {
            require(name.isNotBlank()) { "برای اتوماسیون یک نام وارد کن." }
            require(triggerConnection != null) { "اتصال مبدأ را انتخاب کن." }
            require(eventType.isNotBlank()) { "نوع رویداد را انتخاب کن." }
            require(actionDrafts.isNotEmpty()) { "حداقل یک اقدام اضافه کن." }
            val conditions = JSONArray()
            if (conditionPath.isNotBlank()) {
                require(conditionOperator == "exists" || conditionValue.isNotBlank()) { "مقدار شرط را وارد کن." }
                conditions.put(JSONObject()
                    .put("path", conditionPath.trim())
                    .put("operator", conditionOperator)
                    .put("value", conditionValue))
            }
            val filterJson = if (conditions.length() == 0) "{}" else JSONObject().put("\$conditions", conditions).toString()
            val actions = actionDrafts.map { draft ->
                val destination = availableConnections.firstOrNull { it.id == draft.connectionId }
                    ?: throw IllegalArgumentException("یکی از اتصال‌های مقصد انتخاب‌شده دیگر وجود ندارد.")
                require(draft.body.isNotBlank()) { "محتوای اقدام خالی است." }
                val isBot = destination.providerId in setOf("bale.bot", "telegram.bot")
                val body = if (isBot) JSONObject().put("text", draft.body).toString() else {
                    JSONObject(draft.body).toString()
                }
                AutomationAction(
                    id = draft.id,
                    connectionId = draft.connectionId,
                    method = if (isBot) "sendMessage" else draft.method.ifBlank { destination.method },
                    bodyTemplate = body
                )
            }
            val now = System.currentTimeMillis()
            val previous = editingId?.let(repository::find)
            repository.save(AutomationDefinition(
                id = previous?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                trigger = AutomationTrigger(
                    providerId = triggerConnection.providerId,
                    eventType = eventType,
                    filterJson = filterJson,
                    connectionId = triggerConnection.id
                ),
                actions = actions,
                enabled = previous?.enabled ?: true,
                createdAtEpochMillis = previous?.createdAtEpochMillis ?: now,
                updatedAtEpochMillis = now
            ))
            showEditor = false
            refresh++
            error = null
        }.onFailure { error = it.message ?: "ذخیره اتوماسیون انجام نشد." }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("مُلازِم", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "رویدادها را به کارهای خودکار تبدیل کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = {
                resetEditor()
                showEditor = true
            }, enabled = availableConnections.isNotEmpty()) {
                Text("ساخت اتوماسیون")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryTile("همه", definitions.size.toString(), Modifier.weight(1f))
            SummaryTile("فعال", definitions.count { it.enabled }.toString(), Modifier.weight(1f))
            SummaryTile("غیرفعال", definitions.count { !it.enabled }.toString(), Modifier.weight(1f))
        }

        if (availableConnections.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("هنوز اتصالی آماده نیست", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "ابتدا در بخش «کجا بره؟» حداقل یک اتصال بساز. برای شروع، یک ربات بله یا تلگرام می‌تواند مبدأ یا مقصد اتوماسیون باشد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (definitions.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اولین اتوماسیونت را بساز", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "مثلاً: وقتی ربات بله پیامی دریافت کرد، متن آن را برای یک مقصد دیگر بفرست.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = {
                        resetEditor()
                        showEditor = true
                    }) { Text("شروع ساخت") }
                }
            }
        } else {
            Text("اتوماسیون‌های من", style = MaterialTheme.typography.titleMedium)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(definitions, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        eventLabel(item.trigger.eventType) + "  ·  " +
                                            (availableConnections.firstOrNull { it.id == item.trigger.connectionId }?.name ?: item.trigger.providerId),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = item.enabled,
                                    onCheckedChange = { enabled ->
                                        repository.save(item.copy(enabled = enabled, updatedAtEpochMillis = System.currentTimeMillis()))
                                        refresh++
                                    }
                                )
                            }
                            Text(
                                "${item.actions.size} اقدام  ·  " +
                                    item.actions.joinToString { action ->
                                        availableConnections.firstOrNull { it.id == action.connectionId }?.name ?: "اتصال حذف‌شده"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider()
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { resetEditor(item); showEditor = true }) { Text("ویرایش") }
                                TextButton(onClick = { showDeleteId = item.id }) { Text("حذف") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingId == null) "ساخت اتوماسیون" else "ویرایش اتوماسیون") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("نام اتوماسیون") },
                        placeholder = { Text("مثلاً پاسخ‌گویی پیام‌های بله") },
                        singleLine = true
                    )

                    EditorSection("۱. چه اتفاقی بیفتد؟", "اتصال و رویدادی را انتخاب کن که شروع‌کننده اتوماسیون است.") {
                        ConnectionPicker(
                            label = "اتصال مبدأ",
                            connections = availableConnections.filter { it.providerId in setOf("bale.bot", "telegram.bot", "email.smtp", "website.rest") },
                            selectedId = triggerConnectionId,
                            onSelect = { selected ->
                                triggerConnectionId = selected
                                val provider = availableConnections.firstOrNull { it.id == selected }?.providerId.orEmpty()
                                eventType = eventTypesFor(provider).firstOrNull().orEmpty()
                            }
                        )
                        if (triggerEvents.isNotEmpty()) {
                            ChoicePicker(
                                label = "نوع رویداد",
                                options = triggerEvents,
                                selected = eventType,
                                onSelect = { eventType = it },
                                optionLabel = ::eventLabel
                            )
                        } else {
                            Text(
                                "این اتصال در حال حاضر رویداد ورودی قابل استفاده در مُلازِم ندارد.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    EditorSection("۲. چه شرطی داشته باشد؟", "اختیاری؛ اگر شرطی نگذاری، هر رویداد انتخاب‌شده اجرا می‌شود.") {
                        OutlinedTextField(
                            value = conditionPath,
                            onValueChange = { conditionPath = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("مسیر فیلد (اختیاری)") },
                            placeholder = { Text("مثلاً text یا chat.id یا from.username") },
                            singleLine = true
                        )
                        if (conditionPath.isNotBlank()) {
                            ChoicePicker(
                                label = "نوع شرط",
                                options = listOf("contains", "equals", "exists"),
                                selected = conditionOperator,
                                onSelect = { conditionOperator = it },
                                optionLabel = { when (it) {
                                    "contains" -> "شامل این عبارت باشد"
                                    "equals" -> "برابر باشد با"
                                    else -> "وجود داشته باشد"
                                } }
                            )
                            if (conditionOperator != "exists") {
                                OutlinedTextField(
                                    value = conditionValue,
                                    onValueChange = { conditionValue = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("مقدار شرط") },
                                    singleLine = true
                                )
                            }
                        }
                    }

                    EditorSection("۳. چه کاری انجام شود؟", "می‌توانی چند اقدام پشت سر هم اضافه کنی.") {
                        actionDrafts.forEachIndexed { index, draft ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("اقدام ${index + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        if (actionDrafts.size > 1) {
                                            TextButton(onClick = { actionDrafts.removeAt(index) }) { Text("حذف") }
                                        }
                                    }
                                    ConnectionPicker(
                                        label = "اتصال مقصد",
                                        connections = availableConnections,
                                        selectedId = draft.connectionId,
                                        onSelect = { selected ->
                                            val destination = availableConnections.firstOrNull { it.id == selected }
                                            val updated = if (destination?.providerId == "bale.bot" || destination?.providerId == "telegram.bot") {
                                                draft.copy(connectionId = selected, method = "sendMessage", body = "{{event.text}}")
                                            } else {
                                                draft.copy(connectionId = selected, method = destination?.method ?: "POST", body = destination?.bodyTemplate ?: "{}")
                                            }
                                            actionDrafts[index] = updated
                                        }
                                    )
                                    val destination = availableConnections.firstOrNull { it.id == draft.connectionId }
                                    val isBot = destination?.providerId == "bale.bot" || destination?.providerId == "telegram.bot"
                                    if (!isBot) {
                                        OutlinedTextField(
                                            value = draft.method,
                                            onValueChange = { actionDrafts[index] = draft.copy(method = it) },
                                            modifier = Modifier.fillMaxWidth(),
                                            label = { Text("متد درخواست") },
                                            singleLine = true
                                        )
                                    }
                                    OutlinedTextField(
                                        value = draft.body,
                                        onValueChange = { actionDrafts[index] = draft.copy(body = it) },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(if (isBot) "متن پیام" else "بدنه درخواست JSON") },
                                        placeholder = { Text(if (isBot) "متن پیام یا متغیرهایی مثل {{event.text}}" else """{"key":"value"}""") },
                                        minLines = if (isBot) 2 else 3
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val first = availableConnections.firstOrNull()
                                if (first != null) actionDrafts.add(defaultAction(first))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("افزودن اقدام دیگر") }
                        Text(
                            "متغیرهای قابل استفاده: {{event.text}}، {{event.chat.id}}، {{event.from.username}}، {{event.id}}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = saveAutomation) { Text("ذخیره اتوماسیون") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("انصراف") }
            }
        )
    }

    showDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { showDeleteId = null },
            title = { Text("حذف اتوماسیون؟") },
            text = { Text("این اتوماسیون و تنظیمات آن حذف می‌شود.") },
            confirmButton = {
                TextButton(onClick = {
                    repository.delete(id)
                    showDeleteId = null
                    refresh++
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { showDeleteId = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EditorSection(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        })
    }
}

@Composable
private fun ConnectionPicker(
    label: String,
    connections: List<IntegrationConnection>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = connections.firstOrNull { it.id == selectedId }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = connections.isNotEmpty()) {
            Text(if (selected == null) label else "$label: ${selected.name}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            connections.forEach { connection ->
                DropdownMenuItem(
                    text = { Text("${connection.name} · ${providerLabel(connection.providerId)}") },
                    onClick = { onSelect(connection.id); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun ChoicePicker(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    optionLabel: (String) -> String = { it }
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${options.firstOrNull { it == selected }?.let(optionLabel) ?: label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

private fun defaultAction(connection: IntegrationConnection) = if (connection.providerId in setOf("bale.bot", "telegram.bot")) {
    ActionDraft(connectionId = connection.id, method = "sendMessage", body = "{{event.text}}")
} else {
    ActionDraft(connectionId = connection.id, method = connection.method.ifBlank { "POST" }, body = connection.bodyTemplate.ifBlank { "{}" })
}

private fun providerLabel(id: String) = when (id) {
    "bale.bot" -> "بله"
    "telegram.bot" -> "تلگرام"
    "email.smtp" -> "ایمیل"
    "website.rest" -> "سایت"
    "custom.http" -> "REST سفارشی"
    "sms.gateway" -> "پیامک"
    "instagram.graph" -> "اینستاگرام"
    "whatsapp.cloud" -> "واتساپ"
    else -> id
}

private fun eventTypesFor(providerId: String): List<String> = when (providerId) {
    "bale.bot", "telegram.bot" -> listOf(
        "${providerId}.message",
        "${providerId}.edited_message",
        "${providerId}.channel_post",
        "${providerId}.callback_query",
        "${providerId}.pre_checkout_query"
    )
    "email.smtp" -> listOf("email.message")
    "website.rest" -> listOf("website.event")
    else -> emptyList()
}

private fun eventLabel(type: String) = when {
    type.endsWith(".message") -> "پیام جدید"
    type.endsWith(".edited_message") -> "ویرایش پیام"
    type.endsWith(".channel_post") -> "پست جدید کانال"
    type.endsWith(".callback_query") -> "فشار دکمه شیشه‌ای"
    type.endsWith(".pre_checkout_query") -> "درخواست پیش‌پرداخت"
    type == "email.message" -> "ایمیل جدید"
    type == "website.event" -> "رویداد سایت"
    else -> type
}
