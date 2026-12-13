package ir.RSL.BefresBere.feature.molazem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    modifier: Modifier = Modifier,
    onAutomationChanged: (String, AutomationDefinition?) -> Unit = { _, _ -> },
    onOpenDoghole: () -> Unit = {}
) {
    var refresh by remember { mutableIntStateOf(0) }
    var selectedKind by remember { mutableStateOf(AutomationKind.EVENT) }
    var menuExpanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var triggerConnectionId by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("") }
    var conditionPath by remember { mutableStateOf("") }
    var conditionOperator by remember { mutableStateOf("contains") }
    var conditionValue by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(ScheduleFrequency.DAILY) }
    var hour by remember { mutableStateOf("9") }
    var minute by remember { mutableStateOf("0") }
    var weekday by remember { mutableStateOf("1") }
    var monthday by remember { mutableStateOf("1") }
    var error by remember { mutableStateOf<String?>(null) }
    val actions = remember { mutableStateListOf<ActionDraft>() }
    val definitions = remember(refresh) { repository.all() }
    val filtered = definitions.filter { it.kind == selectedKind }
    val sourceConnection = availableConnections.firstOrNull { it.id == triggerConnectionId }
    val sourceEvents = eventTypesFor(sourceConnection?.providerId.orEmpty())

    fun openEditor(kind: AutomationKind, item: AutomationDefinition? = null) {
        selectedKind = kind
        editingId = item?.id
        name = item?.name.orEmpty()
        triggerConnectionId = item?.trigger?.connectionId
            ?: availableConnections.firstOrNull { it.providerId in setOf("bale.bot", "telegram.bot", "email.smtp", "website.rest") }?.id.orEmpty()
        eventType = item?.trigger?.eventType
            ?: eventTypesFor(availableConnections.firstOrNull { it.id == triggerConnectionId }?.providerId.orEmpty()).firstOrNull().orEmpty()
        conditionPath = ""
        conditionOperator = "contains"
        conditionValue = ""
        if (item != null) runCatching {
            val conditions = JSONObject(item.trigger.filterJson).optJSONArray("$" + "conditions")
            if (conditions != null && conditions.length() > 0) {
                val c = conditions.getJSONObject(0)
                conditionPath = c.optString("path")
                conditionOperator = c.optString("operator", "contains")
                conditionValue = c.optString("value")
            }
        }
        frequency = item?.schedule?.frequency ?: ScheduleFrequency.DAILY
        hour = (item?.schedule?.hour ?: 9).toString()
        minute = (item?.schedule?.minute ?: 0).toString()
        weekday = (item?.schedule?.dayOfWeek ?: 1).toString()
        monthday = (item?.schedule?.dayOfMonth ?: 1).toString()
        actions.clear()
        item?.actions?.forEach { action ->
            val connection = availableConnections.firstOrNull { it.id == action.connectionId }
            val bot = connection?.providerId == "bale.bot" || connection?.providerId == "telegram.bot"
            val body = if (bot) runCatching { JSONObject(action.bodyTemplate).optString("text", "") }.getOrDefault(action.bodyTemplate) else action.bodyTemplate
            actions.add(ActionDraft(action.id, action.connectionId, action.method, body))
        }
        if (actions.isEmpty()) availableConnections.firstOrNull()?.let { actions.add(defaultAction(it, kind)) }
        error = null
        editing = true
    }

    fun save() {
        runCatching {
            require(name.isNotBlank()) { "برای مُلازِم یک نام وارد کن." }
            require(actions.isNotEmpty()) { "حداقل یک اقدام اضافه کن." }
            val trigger: AutomationTrigger
            val schedule: AutomationSchedule?
            if (selectedKind == AutomationKind.EVENT) {
                require(sourceConnection != null) { "اتصال مبدأ را انتخاب کن." }
                require(eventType.isNotBlank()) { "نوع رویداد را انتخاب کن." }
                val conditions = JSONArray()
                if (conditionPath.isNotBlank()) {
                    require(conditionOperator == "exists" || conditionValue.isNotBlank()) { "مقدار شرط را وارد کن." }
                    conditions.put(JSONObject().put("path", conditionPath.trim()).put("operator", conditionOperator).put("value", conditionValue))
                }
                val filter = if (conditions.length() == 0) "{}" else JSONObject().put("$" + "conditions", conditions).toString()
                trigger = AutomationTrigger(sourceConnection.providerId, eventType, filter, sourceConnection.id)
                schedule = null
            } else {
                val h = hour.toIntOrNull()
                val m = minute.toIntOrNull()
                require(m != null && m in 0..59) { "دقیقه باید بین ۰ تا ۵۹ باشد." }
                require(frequency == ScheduleFrequency.HOURLY || (h != null && h in 0..23)) { "ساعت باید بین ۰ تا ۲۳ باشد." }
                val w = weekday.toIntOrNull() ?: 1
                val d = monthday.toIntOrNull() ?: 1
                require(frequency != ScheduleFrequency.WEEKLY || w in 1..7) { "روز هفته معتبر نیست." }
                require(frequency != ScheduleFrequency.MONTHLY || d in 1..31) { "روز ماه باید بین ۱ تا ۳۱ باشد." }
                trigger = AutomationTrigger("internal.schedule", "internal.schedule")
                schedule = AutomationSchedule(frequency, m, h ?: 0, w, d)
            }
            val savedActions = actions.map { draft ->
                val destination = availableConnections.firstOrNull { it.id == draft.connectionId }
                    ?: throw IllegalArgumentException("اتصال مقصد انتخاب‌شده وجود ندارد.")
                require(draft.body.isNotBlank()) { "محتوای اقدام خالی است." }
                val bot = destination.providerId in setOf("bale.bot", "telegram.bot")
                val body = if (bot) JSONObject().put("text", draft.body).toString() else JSONObject(draft.body).toString()
                AutomationAction(draft.id, draft.connectionId, if (bot) "sendMessage" else draft.method.ifBlank { destination.method }, body)
            }
            val now = System.currentTimeMillis()
            val old = editingId?.let(repository::find)
            val definition = AutomationDefinition(
                id = old?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                trigger = trigger,
                actions = savedActions,
                enabled = old?.enabled ?: true,
                createdAtEpochMillis = old?.createdAtEpochMillis ?: now,
                updatedAtEpochMillis = now,
                kind = selectedKind,
                schedule = schedule
            )
            repository.save(definition)
            onAutomationChanged(definition.id, definition)
            editing = false
            refresh++
        }.onFailure { error = it.message ?: "ذخیره مُلازِم انجام نشد." }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (editing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { editing = false }) { Text("بازگشت") }
                Column {
                    Text(if (editingId == null) "ساخت مُلازِم جدید" else "ویرایش مُلازِم", style = MaterialTheme.typography.titleLarge)
                    Text(kindLabel(selectedKind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("نام مُلازِم") }, singleLine = true)
                if (selectedKind == AutomationKind.EVENT) {
                    Section("۱. رویداد آغازگر", "اتصال و رویدادی را انتخاب کن که مُلازِم به آن واکنش نشان دهد.") {
                        ConnectionPicker("اتصال مبدأ", availableConnections.filter { it.providerId in setOf("bale.bot", "telegram.bot", "email.smtp", "website.rest") }, triggerConnectionId) {
                            triggerConnectionId = it
                            eventType = eventTypesFor(availableConnections.firstOrNull { c -> c.id == it }?.providerId.orEmpty()).firstOrNull().orEmpty()
                        }
                        if (sourceEvents.isNotEmpty()) ChoicePicker("نوع رویداد", sourceEvents, eventType, { eventType = it }, ::eventLabel)
                        else Text("این اتصال رویداد ورودی قابل استفاده ندارد.", color = MaterialTheme.colorScheme.error)
                    }
                    Section("۲. شرط اجرا", "اختیاری؛ بدون شرط، همه رویدادهای انتخاب‌شده اجرا می‌شوند.") {
                        OutlinedTextField(conditionPath, { conditionPath = it }, Modifier.fillMaxWidth(), label = { Text("مسیر فیلد (اختیاری)") }, placeholder = { Text("text یا chat.id") }, singleLine = true)
                        if (conditionPath.isNotBlank()) {
                            ChoicePicker("نوع شرط", listOf("contains", "equals", "exists"), conditionOperator, { conditionOperator = it }) {
                                when (it) { "contains" -> "شامل عبارت"; "equals" -> "برابر باشد"; else -> "وجود داشته باشد" }
                            }
                            if (conditionOperator != "exists") OutlinedTextField(conditionValue, { conditionValue = it }, Modifier.fillMaxWidth(), label = { Text("مقدار شرط") }, singleLine = true)
                        }
                    }
                } else {
                    Section("۱. زمان‌بندی", "زمان‌ها بر اساس منطقه زمانی فعلی گوشی محاسبه می‌شوند.") {
                        ChoicePicker("تکرار", ScheduleFrequency.values().map { it.name }, frequency.name, { frequency = ScheduleFrequency.valueOf(it) }, ::frequencyLabel)
                        if (frequency != ScheduleFrequency.HOURLY) OutlinedTextField(hour, { hour = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), label = { Text("ساعت (۰ تا ۲۳)") }, singleLine = true)
                        OutlinedTextField(minute, { minute = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), label = { Text("دقیقه (۰ تا ۵۹)") }, singleLine = true)
                        if (frequency == ScheduleFrequency.WEEKLY) ChoicePicker("روز هفته", (1..7).map(Int::toString), weekday, { weekday = it }, ::weekdayLabel)
                        if (frequency == ScheduleFrequency.MONTHLY) OutlinedTextField(monthday, { monthday = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), label = { Text("روز ماه (۱ تا ۳۱)") }, singleLine = true)
                        Text("توجه: اندروید ممکن است اجرای پس‌زمینه را به‌دلیل باتری یا محدودیت‌های سیستم کمی عقب بیندازد؛ اجرای دقیق دقیقه‌ای تضمین‌شده نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Section(if (selectedKind == AutomationKind.EVENT) "۳. اقدام‌ها" else "۲. اقدام‌ها", "یک یا چند مقصد برای اجرای عملیات انتخاب کن.") {
                    actions.forEachIndexed { index, draft ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("اقدام " + (index + 1), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                    if (actions.size > 1) TextButton(onClick = { actions.removeAt(index) }) { Text("حذف") }
                                }
                                ConnectionPicker("اتصال مقصد", availableConnections, draft.connectionId) { selected ->
                                    val dest = availableConnections.firstOrNull { it.id == selected }
                                    val bot = dest?.providerId == "bale.bot" || dest?.providerId == "telegram.bot"
                                    actions[index] = if (bot) draft.copy(connectionId = selected, method = "sendMessage", body = if (selectedKind == AutomationKind.EVENT) "{{event.text}}" else "گزارش زمان‌بندی‌شده")
                                    else draft.copy(connectionId = selected, method = dest?.method ?: "POST", body = dest?.bodyTemplate ?: "{}")
                                }
                                val dest = availableConnections.firstOrNull { it.id == draft.connectionId }
                                val bot = dest?.providerId == "bale.bot" || dest?.providerId == "telegram.bot"
                                if (!bot) OutlinedTextField(draft.method, { actions[index] = draft.copy(method = it) }, Modifier.fillMaxWidth(), label = { Text("متد درخواست") }, singleLine = true)
                                OutlinedTextField(draft.body, { actions[index] = draft.copy(body = it) }, Modifier.fillMaxWidth(), label = { Text(if (bot) "متن پیام" else "بدنه درخواست JSON") }, minLines = if (bot) 2 else 3)
                            }
                        }
                    }
                    OutlinedButton(onClick = { availableConnections.firstOrNull()?.let { actions.add(defaultAction(it, selectedKind)) } }, modifier = Modifier.fillMaxWidth()) { Text("افزودن اقدام") }
                    Text(if (selectedKind == AutomationKind.EVENT) "متغیرها: {{event.text}}، {{event.chat.id}}، {{event.id}}" else "متغیرها: {{event.id}}، {{event.type}}، {{event.scheduledAt}}", style = MaterialTheme.typography.labelSmall)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = false }, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(onClick = { save() }, enabled = availableConnections.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("ذخیره مُلازِم") }
            }
        } else {
            Column {
                Text("مُلازِم", style = MaterialTheme.typography.headlineSmall)
                Text("کارهای خودکار را بساز و مدیریت کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onOpenDoghole, modifier = Modifier.fillMaxWidth()) { Text("دوگوله · کتابخانه امریه‌ها") }
            Box(Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { menuExpanded = true }, modifier = Modifier.fillMaxWidth()) { Text("دسته مُلازِم: " + kindLabel(selectedKind)) }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    AutomationKind.values().forEach { kind -> DropdownMenuItem(text = { Text(kindLabel(kind)) }, onClick = { selectedKind = kind; menuExpanded = false }) }
                }
            }
            Button(onClick = { openEditor(selectedKind) }, enabled = availableConnections.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("＋  ساخت مُلازِم جدید") }
            val active = filtered.count { it.enabled }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("همه", filtered.size.toString(), Modifier.weight(1f))
                Tile("فعال", active.toString(), Modifier.weight(1f))
                Tile("غیرفعال", (filtered.size - active).toString(), Modifier.weight(1f))
            }
            Text(if (selectedKind == AutomationKind.EVENT) "غلام‌های حلقه‌به‌گوش" else "کفترهای کاکول‌به‌سر", style = MaterialTheme.typography.titleMedium)
            if (availableConnections.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                    Text("هنوز اتصالی آماده نیست", style = MaterialTheme.typography.titleMedium)
                    Text("ابتدا در بخش «کجا بره؟» یک اتصال بساز.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            } else if (filtered.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                    Text("هنوز مُلازِمی در این دسته نساخته‌ای", style = MaterialTheme.typography.titleMedium)
                    Text(if (selectedKind == AutomationKind.EVENT) "برای واکنش به رویدادها یک غلام حلقه‌به‌گوش بساز." else "برای اجرای خودکار در زمان مشخص یک کفتر کاکول‌به‌سر بساز.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        Text(if (item.kind == AutomationKind.EVENT) eventLabel(item.trigger.eventType) + " · " + (availableConnections.firstOrNull { it.id == item.trigger.connectionId }?.name ?: item.trigger.providerId) else scheduleDescription(item.schedule), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(item.enabled, { enabled ->
                                        val updated = item.copy(enabled = enabled, updatedAtEpochMillis = System.currentTimeMillis())
                                        repository.save(updated)
                                        onAutomationChanged(updated.id, updated)
                                        refresh++
                                    })
                                }
                                Text(item.actions.size.toString() + " اقدام · " + item.actions.joinToString { a -> availableConnections.firstOrNull { it.id == a.connectionId }?.name ?: "اتصال حذف‌شده" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { openEditor(item.kind, item) }) { Text("ویرایش") }
                                    TextButton(onClick = { deleteId = item.id }) { Text("حذف") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("حذف مُلازِم؟") },
            text = { Text("این مُلازِم و تنظیمات آن حذف می‌شود.") },
            confirmButton = { TextButton(onClick = {
                repository.delete(id)
                onAutomationChanged(id, null)
                deleteId = null
                refresh++
            }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) { Column(Modifier.padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

@Composable
private fun Section(title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    } }
}

@Composable
private fun ConnectionPicker(label: String, connections: List<IntegrationConnection>, selectedId: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = connections.firstOrNull { it.id == selectedId }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = connections.isNotEmpty()) { Text(if (selected == null) label else label + ": " + selected.name) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            connections.forEach { c -> DropdownMenuItem(text = { Text(c.name + " · " + providerLabel(c.providerId)) }, onClick = { onSelect(c.id); expanded = false }) }
        }
    }
}

@Composable
private fun ChoicePicker(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit, optionLabel: (String) -> String = { it }) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(label + ": " + (options.firstOrNull { it == selected }?.let(optionLabel) ?: label)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(optionLabel(option)) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

private fun defaultAction(c: IntegrationConnection, kind: AutomationKind) =
    if (c.providerId in setOf("bale.bot", "telegram.bot")) ActionDraft(connectionId = c.id, method = "sendMessage", body = if (kind == AutomationKind.EVENT) "{{event.text}}" else "گزارش زمان‌بندی‌شده")
    else ActionDraft(connectionId = c.id, method = c.method.ifBlank { "POST" }, body = c.bodyTemplate.ifBlank { "{}" })

private fun kindLabel(kind: AutomationKind) = if (kind == AutomationKind.EVENT) "غلام حلقه‌به‌گوش" else "کفتر کاکول‌به‌سر"
private fun frequencyLabel(s: String) = when (s) { "HOURLY" -> "ساعتی"; "DAILY" -> "روزانه"; "WEEKLY" -> "هفتگی"; "MONTHLY" -> "ماهانه"; else -> s }
private fun weekdayLabel(s: String) = when (s) { "1" -> "دوشنبه"; "2" -> "سه‌شنبه"; "3" -> "چهارشنبه"; "4" -> "پنج‌شنبه"; "5" -> "جمعه"; "6" -> "شنبه"; "7" -> "یکشنبه"; else -> s }
private fun scheduleDescription(s: AutomationSchedule?): String {
    if (s == null) return "زمان‌بندی تنظیم نشده"
    val time = "%02d:%02d".format(s.hour, s.minute)
    return when (s.frequency) {
        ScheduleFrequency.HOURLY -> "هر ساعت، دقیقه " + s.minute
        ScheduleFrequency.DAILY -> "هر روز ساعت " + time
        ScheduleFrequency.WEEKLY -> "هر " + weekdayLabel(s.dayOfWeek.toString()) + " ساعت " + time
        ScheduleFrequency.MONTHLY -> "روز " + s.dayOfMonth + " هر ماه ساعت " + time
    }
}
private fun providerLabel(id: String) = when (id) {
    "bale.bot" -> "بله"; "telegram.bot" -> "تلگرام"; "email.smtp" -> "ایمیل"; "website.rest" -> "سایت"
    "custom.http" -> "REST سفارشی"; "sms.gateway" -> "پیامک"; "instagram.graph" -> "اینستاگرام"; "whatsapp.cloud" -> "واتساپ"; else -> id
}
private fun eventTypesFor(providerId: String): List<String> = when (providerId) {
    "bale.bot", "telegram.bot" -> listOf(providerId + ".message", providerId + ".edited_message", providerId + ".channel_post", providerId + ".callback_query", providerId + ".pre_checkout_query")
    "email.smtp" -> listOf("email.message")
    "website.rest" -> listOf("website.event")
    else -> emptyList()
}
private fun eventLabel(type: String) = when {
    type == "email.message" -> "ایمیل جدید"
    type.endsWith(".message") -> "پیام جدید"
    type.endsWith(".edited_message") -> "ویرایش پیام"
    type.endsWith(".channel_post") -> "پست جدید کانال"
    type.endsWith(".callback_query") -> "فشار دکمه شیشه‌ای"
    type.endsWith(".pre_checkout_query") -> "درخواست پیش‌پرداخت"
    type == "website.event" -> "رویداد سایت"
    else -> type
}
