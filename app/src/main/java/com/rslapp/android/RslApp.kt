package com.rslapp.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rslapp.feature.home.HomeScreen
import com.rslapp.feature.settings.SettingsScreen
import com.rslapp.feature.updates.UpdatesScreen

private enum class Destination(val title: String, val symbol: String) {
    HOME("خانه", "⌂"), UPDATES("به‌روزرسانی", "↻"), SETTINGS("تنظیمات", "⚙")
}

@Composable
fun RslApp() {
    var selected by rememberSaveable { mutableStateOf(Destination.HOME) }
    Scaffold(bottomBar = {
        NavigationBar {
            Destination.entries.forEach { destination ->
                NavigationBarItem(
                    selected = selected == destination,
                    onClick = { selected = destination },
                    icon = { Text(destination.symbol) },
                    label = { Text(destination.title) }
                )
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("RSLAPP", modifier = Modifier.padding(bottom = 20.dp))
            when (selected) {
                Destination.HOME -> HomeScreen()
                Destination.SETTINGS -> SettingsScreen()
                Destination.UPDATES -> UpdatesScreen()
            }
        }
    }
}
