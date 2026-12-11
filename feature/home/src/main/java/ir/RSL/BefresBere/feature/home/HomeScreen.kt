package ir.RSL.BefresBere.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    onOpenAi: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenKojaBere: () -> Unit,
    showAi: Boolean = true,
    showUpdates: Boolean = true,
    showSettings: Boolean = true,
    showKojaBere: Boolean = true
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("خوش آمدی", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
            Text(
                "همه ابزارهایت، در یک فضای منظم.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        WorkspaceHero()

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusTile("هسته اصلی", "فعال", "01", Modifier.weight(1f))
            StatusTile("معماری", "ماژولار", "02", Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("دسترسی سریع", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("بفرس بره", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showAi) ActionTile("هوش مصنوعی", "مدیریت اتصال‌ها و چت", "✦", Color(0xFF6957E8),
                    Modifier.weight(1f), onOpenAi)
                if (showUpdates) ActionTile("به‌روزرسانی", "نسخه‌های جدید برنامه", "↻", Color(0xFF1687D9),
                    Modifier.weight(1f), onOpenUpdates)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (showSettings) ActionTile("تنظیمات", "شخصی‌سازی برنامه", "⚙", Color(0xFF64748B),
                    Modifier.weight(1f), onOpenSettings)
                ActionTile("ماژول‌ها", "مدیریت قابلیت‌های برنامه", "▦", MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f), onOpenModules)
            }
            if (showKojaBere) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionTile("کجا بره؟", "مدیریت اتصال‌ها و APIها", "⇄", Color(0xFF0D9488),
                        Modifier.weight(1f), onOpenKojaBere)
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("✓", modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("همه‌چیز آماده است", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold)
                    Text("هسته برنامه با موفقیت اجرا شده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("آنلاین", style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF159B68), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WorkspaceHero() {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(shape).background(
            Brush.linearGradient(
                listOf(Color(0xFF172B55), Color(0xFF234A91), Color(0xFF493C9B))
            )
        ).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color.White.copy(alpha = 0.13f), shape = RoundedCornerShape(8.dp)) {
                Text("SMART WORKSPACE", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    color = Color.White, style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold)
            }
            Text("R", color = Color.White.copy(alpha = 0.22f),
                style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black)
        }
        Text("یک هسته،\nبی‌نهایت امکان.", color = Color.White,
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "بفرس بره برای کنار هم قرار دادن ابزارها و قابلیت‌های مستقل ساخته شده است.",
            color = Color.White.copy(alpha = 0.82f),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(Color(0xFF52D6A0)))
            Text("هسته برنامه فعال است", color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StatusTile(number: String, title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(value, color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(number, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(title, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ActionTile(
    title: String,
    description: String,
    symbol: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(symbol, color = accent, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
