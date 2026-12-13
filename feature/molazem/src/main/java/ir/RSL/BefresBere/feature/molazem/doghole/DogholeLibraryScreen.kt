package ir.RSL.BefresBere.feature.molazem.doghole

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.UUID

@Composable
fun DogholeLibraryScreen(
    repository: DogholeRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var refresh by remember { mutableIntStateOf(0) }
    var editorOpen by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var inputKind by remember { mutableStateOf(DogholeInputKind.TEXT) }
    var inputValue by remember { mutableStateOf("") }
    var textMatch by remember { mutableStateOf(DogholeTextMatch.CONTAINS) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    val commands = remember(refresh) { repository.all() }

    fun edit(item: DogholeCommand? = null) {
        editorOpen = true
        editingId = item?.id
        name = item?.name.orEmpty()
        inputKind = item?.inputKind ?: DogholeInputKind.TEXT
        inputValue = item?.inputValue.orEmpty()
        textMatch = item?.textMatch ?: DogholeTextMatch.CONTAINS
        error = null
    }
    fun save() {
        runCatching {
            require(name.isNotBlank()) { "نام امریه را وارد کن." }
            require(inputValue.isNotBlank()) { "ورودی فراخوان را وارد کن." }
            val now = System.currentTimeMillis()
            val old = editingId?.let(repository::find)
            repository.save(DogholeCommand(
                id = old?.id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                inputKind = inputKind,
                inputValue = inputValue.trim(),
                textMatch = textMatch,
                enabled = old?.enabled ?: true,
                createdAtEpochMillis = old?.createdAtEpochMillis ?: now,
                updatedAtEpochMillis = now
            ))
            editorOpen = false
            editingId = null
            refresh++
        }.onFailure { error = it.message ?: "ذخیره امریه انجام نشد." }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("بازگشت") }
            Column {
                Text("دوگوله", style = MaterialTheme.typography.titleLarge)
                Text("کتابخانه امریه‌ها", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider()
        if (editorOpen) {
            Text(if (editingId == null) "ساخت امریه" else "ویرایش امریه", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("نام امریه") }, singleLine = true)
            Text("نوع ورودی", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = inputKind == DogholeInputKind.TEXT, onClick = { inputKind = DogholeInputKind.TEXT }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("نوشتاری") }
                SegmentedButton(selected = inputKind == DogholeInputKind.BUTTON, onClick = { inputKind = DogholeInputKind.BUTTON }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("دکمه‌ای") }
            }
            OutlinedTextField(inputValue, { inputValue = it }, Modifier.fillMaxWidth(), label = { Text(if (inputKind == DogholeInputKind.TEXT) "عبارت ورودی" else "شناسه یا مقدار دکمه") }, singleLine = true)
            if (inputKind == DogholeInputKind.TEXT) {
                Text("روش تشخیص متن", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = textMatch == DogholeTextMatch.CONTAINS, onClick = { textMatch = DogholeTextMatch.CONTAINS }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("شامل عبارت") }
                    SegmentedButton(selected = textMatch == DogholeTextMatch.EQUALS, onClick = { textMatch = DogholeTextMatch.EQUALS }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("برابر باشد") }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editorOpen = false; editingId = null; name = ""; inputValue = ""; error = null }, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(onClick = ::save, modifier = Modifier.weight(1f)) { Text("ذخیره امریه") }
            }
        } else {
            Button(onClick = { edit() }, modifier = Modifier.fillMaxWidth()) { Text("＋ ساخت امریه جدید") }
            Text("هر امریه مستقل است؛ یک ورودی می‌تواند چند امریه فعال را هم‌زمان فراخوانی کند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (commands.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text("هنوز امریه‌ای ساخته نشده است.", Modifier.padding(16.dp)) }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(commands, key = { it.id }) { item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            (if (item.inputKind == DogholeInputKind.TEXT) "نوشتاری" else "دکمه‌ای") +
                                                " · " + item.inputValue +
                                                if (item.inputKind == DogholeInputKind.TEXT) " · " + if (item.textMatch == DogholeTextMatch.CONTAINS) "شامل" else "برابر" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(item.enabled, { enabled ->
                                        repository.save(item.copy(enabled = enabled, updatedAtEpochMillis = System.currentTimeMillis()))
                                        refresh++
                                    })
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { edit(item) }) { Text("ویرایش") }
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
            title = { Text("حذف امریه؟") },
            text = { Text("این امریه از کتابخانه دوگوله حذف می‌شود.") },
            confirmButton = { TextButton(onClick = { repository.delete(id); deleteId = null; refresh++ }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("انصراف") } }
        )
    }
}
