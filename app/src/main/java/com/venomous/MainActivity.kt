package com.venomous

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.venomous.ui.theme.VenomousTheme

enum class Tab(val label: String) {
    HOME("Home"),
    LAB("Lab"),
    PAYLOADS("Payloads"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences(
            "venomous_access",
            MODE_PRIVATE
        )

        setContent {
            VenomousTheme {
                var accepted by remember {
                    mutableStateOf(
                        preferences.getBoolean("adult_notice_accepted", false)
                    )
                }

                if (!accepted) {
                    AgeGateScreen(
                        onAccept = {
                            preferences.edit()
                                .putBoolean("adult_notice_accepted", true)
                                .apply()
                            accepted = true
                        },
                        onDecline = { finish() }
                    )
                } else {
                    var selectedTab by remember {
                        mutableStateOf(Tab.HOME)
                    }

                    Scaffold(
                        containerColor = Color.White,
                        bottomBar = {
                            NavigationBar(containerColor = Color.White) {
                                Tab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Text(
                                                when (tab) {
                                                    Tab.HOME -> "⌂"
                                                    Tab.LAB -> "▣"
                                                    Tab.PAYLOADS -> "◇"
                                                    Tab.SETTINGS -> "⚙"
                                                }
                                            )
                                        },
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
                                Tab.PAYLOADS -> PayloadScreen()
                                Tab.SETTINGS -> SettingsScreen()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgeGateScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    var adult by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(24.dp))

        Text(
            "VENOMOUS",
            style = MaterialTheme.typography.headlineLarge
        )
        Text(
            "18+ RESTRICTED CYBERSECURITY LAB",
            style = MaterialTheme.typography.titleMedium
        )

        HorizontalDivider()

        Text(
            "AGE AND AUTHORISED-USE NOTICE",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            "Venomous is intended for adults aged 18 or older " +
                "and for lawful cybersecurity education, research, " +
                "and testing."
        )

        Text(
            "Use the application only on devices, applications, " +
                "networks, and systems that you own or have explicit " +
                "permission to test."
        )

        Text(
            "Unauthorised access, disruption, surveillance, " +
                "or unlawful use is not authorised by the creator."
        )

        Text(
            "Users are responsible for their actions and for " +
                "complying with applicable laws. This notice does " +
                "not remove legal obligations or guarantee that " +
                "the creator has no legal liability."
        )

        HorizontalDivider()

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(
                checked = adult,
                onCheckedChange = { adult = it }
            )
            Text("I confirm that I am 18 or older and accept this notice.")
        }

        Button(
            onClick = onAccept,
            enabled = adult,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("ACCEPT AND ENTER")
        }

        OutlinedButton(
            onClick = onDecline,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("DECLINE AND EXIT")
        }

        Text(
            "This is a self-attestation screen, not identity or age verification.",
            style = MaterialTheme.typography.bodySmall
        )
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
        Text("Quick Payloads: Diagnostic only")
        Text("Recent Instrumentations: 0")
        Text("Security research environment: Ready")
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
        Text("Age notice: Accepted")
    }
}
