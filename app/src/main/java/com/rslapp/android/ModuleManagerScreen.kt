package com.rslapp.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class ProductModuleOption(
    val id: String,
    val title: String,
    val description: String,
    val required: Boolean = false
)

internal val productModuleOptions = listOf(
    ProductModuleOption("home", "خانه", "صفحه اصلی و نقطه ورود برنامه", required = true),
    ProductModuleOption("ai", "هوش مصنوعی", "مدیریت Providerها، مدل‌ها و گفت‌وگو"),
    ProductModuleOption("updates", "به‌روزرسانی", "دریافت و نصب نسخه‌های جدید"),
    ProductModuleOption("settings", "تنظیمات", "ظاهر و تنظیمات عمومی برنامه")
)

@Composable
internal fun ModuleManagerScreen(
    enabledIds: Set<String>,
    onEnabledIdsChanged: (Set<String>) -> Unit
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("مدیریت ماژول‌ها", style = MaterialTheme.typography.headlineSmall)
        Text(
            "ماژول‌های فعال در منوی برنامه نمایش داده می‌شوند. ماژول خانه برای عملکرد پایه همیشه فعال می‌ماند.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(productModuleOptions, key = { it.id }) { module ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(module.title, style = MaterialTheme.typography.titleMedium)
                            Text(module.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = module.id in enabledIds,
                            enabled = !module.required,
                            onCheckedChange = { enabled ->
                                val next = if (enabled) enabledIds + module.id else enabledIds - module.id
                                onEnabledIdsChanged(next + "home")
                            }
                        )
                    }
                }
            }
        }
        Text(
            "توجه: خاموش‌کردن ماژول، دسترسی و نمایش آن را در این نصب غیرفعال می‌کند. حذف کامل کد از APK در مرحله انتخاب ماژول هنگام Build انجام می‌شود.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
