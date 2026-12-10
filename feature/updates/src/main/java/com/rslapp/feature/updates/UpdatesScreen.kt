package com.rslapp.feature.updates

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
fun UpdatesScreen() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("مرکز به‌روزرسانی", style = MaterialTheme.typography.headlineSmall)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("نسخه نصب‌شده: 0.1.0", style = MaterialTheme.typography.titleMedium)
                Text(
                    "زیرساخت بررسی نسخه، دریافت فایل APK و نصب نسخه جدید در مرحله بعد پیاده‌سازی می‌شود.",
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Text(
            "برای نصب به‌روزرسانی روی نسخه فعلی، شناسه برنامه و کلید امضای نسخه‌های انتشار باید ثابت بمانند.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
