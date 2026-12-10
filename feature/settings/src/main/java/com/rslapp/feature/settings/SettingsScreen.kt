package com.rslapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("اطلاعات برنامه", style = MaterialTheme.typography.titleMedium)
                Text("نام: RSLAPP", Modifier.padding(top = 8.dp))
                Text("نسخه: 0.1.0")
                Text("حداقل اندروید: Android 8.0 (API 26)")
            }
        }
        Text("تنظیمات عمومی، امنیت و مدیریت ماژول‌ها در مراحل بعدی اضافه می‌شوند.")
    }
}
