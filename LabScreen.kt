
package com.venomous

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.InetAddress

private fun isPrivateIPv4(host: String): Boolean {
    val address = try {
        InetAddress.getByName(host)
    } catch (_: Exception) {
        return false
    }

    if (address !is Inet4Address) return false

    val b = address.address.map { it.toInt() and 255 }

    return b[0] == 10 ||
        (b[0] == 172 && b[1] in 16..31) ||
        (b[0] == 192 && b[1] == 168)
}

@Composable
fun LabScreen() {
    var apkUri by remember { mutableStateOf<Uri?>(null) }
    var host by remember { mutableStateOf("127.0.0.1") }
    var port by remember { mutableStateOf("4444") }
    var payload by remember { mutableStateOf("Reverse TCP") }
    var running by remember { mutableStateOf(false) }

    val logs = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        apkUri = uri
        uri?.let { logs.add("APK selected: $it") }
    }

    val privateAddress = isPrivateIPv4(host)

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("VENOMOUS LAB", style = MaterialTheme.typography.headlineMedium)

        OutlinedButton(
            onClick = { launcher.launch(arrayOf("application/vnd.android.package-archive")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(apkUri?.lastPathSegment ?: "SELECT APK")
        }

        Text("Payload Configuration")

        var expanded by remember { mutableStateOf(false) }

        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(payload)
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                listOf("Reverse TCP", "Reverse UDP").forEach {
                    DropdownMenuItem(
                        text = { Text(it) },
                        onClick = {
                            payload = it
                            expanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = host,
            onValueChange = { host = it },
            label = { Text("LHOST") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = port,
            onValueChange = { port = it },
            label = { Text("LPORT") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (!privateAddress) {
            Surface(
                color = Color(0xFFCC0000),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "SECURITY ALERT: Non-private bind address detected.",
                    color = Color.White,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    running = true
                    logs.add("Starting safe APK inspection...")
                    logs.add("Checking APK selection...")
                    logs.add("Binary instrumentation disabled.")
                    logs.add("No executable payload generated.")
                    running = false
                }
            },
            enabled = apkUri != null && !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (running) "PROCESSING..." else "INSPECT APK")
        }

        HorizontalDivider()

        Text("INJECTION / INSPECTION LOG")

        LazyColumn(
            modifier = Modifier.weight(1f),
            reverseLayout = true
        ) {
            items(logs.reversed()) { entry ->
                Text(
                    entry,
                    modifier = Modifier.padding(vertical = 5.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
