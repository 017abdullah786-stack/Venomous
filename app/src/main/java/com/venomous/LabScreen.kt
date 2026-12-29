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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LabScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current

    var apkUri by remember { mutableStateOf<Uri?>(null) }
    var running by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("READY") }

    val scope = rememberCoroutineScope()

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        apkUri = uri
        report = emptyList()
        status = if (uri != null) "APK SELECTED" else "READY"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "VENOMOUS LAB",
            style = MaterialTheme.typography.headlineMedium
        )

        Text("APK Security Inspection")

        OutlinedButton(
            onClick = {
                launcher.launch(
                    arrayOf("application/vnd.android.package-archive")
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (apkUri == null) "SELECT APK"
                else "CHANGE SELECTED APK"
            )
        }

        Text("Status: $status")

        Button(
            onClick = {
                val selected = apkUri ?: return@Button

                scope.launch {
                    running = true
                    status = "INSPECTING"
                    report = listOf("Starting APK inspection...")

                    try {
                        val result = withContext(Dispatchers.IO) {
                            val workDir = File(context.cacheDir, "venomous")
                            workDir.mkdirs()

                            val apkFile = File.createTempFile(
                                "selected_", ".apk", workDir
                            )

                            try {
                                context.contentResolver
                                    .openInputStream(selected)
                                    ?.use { input ->
                                        apkFile.outputStream().use { output ->
                                            input.copyTo(output)
                                        }
                                    } ?: error("Unable to open selected APK")

                                val inspection =
                                    ApkInstrumenter().inspect(apkFile, workDir)

                                val log = File(
                                    context.filesDir,
                                    "venomous_audit.log"
                                )

                                log.appendText(
                                    "\n${System.currentTimeMillis()} " +
                                    "APK inspection: ${inspection.sha256} " +
                                    "Warnings: ${inspection.suspicious}\n"
                                )

                                inspection.findings +
                                    listOf(
                                        "SHA-256: ${inspection.sha256}",
                                        "Audit log saved",
                                        "Inspection completed"
                                    )
                            } finally {
                                apkFile.delete()
                            }
                        }

                        report = result
                        status = "INSPECTION COMPLETE"
                    } catch (e: Exception) {
                        report = listOf(
                            "INSPECTION FAILED",
                            e.message ?: "Unknown error"
                        )
                        status = "ERROR"
                    } finally {
                        running = false
                    }
                }
            },
            enabled = apkUri != null && !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (running) "INSPECTING..." else "INSPECT APK")
        }

        HorizontalDivider()

        Text(
            "SECURITY ANALYSIS",
            style = MaterialTheme.typography.titleMedium
        )

        LazyColumn(
            modifier = Modifier.weight(1f)
        ) {
            items(report) { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 5.dp)
                )
                HorizontalDivider()
            }
        }
    }
}
