package com.rslapp.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("پلتفرم شخصی و ماژولار شما", style = MaterialTheme.typography.headlineSmall)
        Text("ماژول‌های موردنیازتان به‌مرور به این فضا اضافه می‌شوند.")
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )) {
            Column(Modifier.padding(20.dp)) {
                Text("هسته‌ی RSLAPP آماده‌ی توسعه است", style = MaterialTheme.typography.titleMedium)
                Text("ساختار پایه ایجاد شده؛ قابلیت‌های جدید مستقل و مرحله‌ای اضافه خواهند شد.",
                    Modifier.padding(top = 8.dp))
            }
        }
        Text("ماژول‌های آینده", style = MaterialTheme.typography.titleMedium)
        ModuleCard("انتشار محتوا", "زمان‌بندی و مدیریت انتشار از طریق API رسمی")
        ModuleCard("ابزارهای تولید", "ابزارهای کمکی برای فرایندهای خلاقانه")
    }
}

@Composable
private fun ModuleCard(title: String, description: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}
