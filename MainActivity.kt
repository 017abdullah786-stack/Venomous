
package com.venomous

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.venomous.ui.theme.VenomousTheme

enum class Tab(val label: String) {
    HOME("Home"),
    LAB("Lab"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            VenomousTheme {
                var selectedTab by remember {
                    mutableStateOf(Tab.HOME)
                }

                Scaffold(
                    containerColor = Color.White,
                    bottomBar = {
                        NavigationBar(
                            containerColor = Color.White
                        ) {
                            Tab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    icon = {},
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                ) { padding ->

                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        when (selectedTab) {
                            Tab.HOME -> HomeScreen()
                            Tab.LAB -> LabScreen()
                            Tab.SETTINGS -> SettingsScreen()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen() {
    Column(
        Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("VENOMOUS", style = MaterialTheme.typography.headlineMedium)
        HorizontalDivider()

        Text("Active Listeners: 0")
        Text("Quick Payloads: Disabled")
        Text("Recent Instrumentations: 0")
    }
}

@Composable
fun SettingsScreen() {
    Column(
        Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("SETTINGS", style = MaterialTheme.typography.headlineMedium)
        HorizontalDivider()
        Text("Architecture: ARM64")
        Text("Safety Guard: Enabled")
        Text("Native instrumentation: Disabled")
    }
}
