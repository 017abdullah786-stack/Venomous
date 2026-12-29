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
import androidx.compose.ui.platform.LocalContext
import com.venomous.core.ApkInstrumenter
import com.venomous.core.ApkRebuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LabScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apkUri by remember { mutableStateOf<Uri?>(null) }
    var signedFile by remember { mutableStateOf<File?>(null) }
    var running by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("READY") }
    var report by remember { mutableStateOf<List<String>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        apkUri = uri
        signedFile = null
        report = emptyList()
        status = if (uri != null) "APK SELECTED" else "READY"
    }

    val saver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(
            "application/vnd.android.package-archive"
        )
    ) { uri ->
        val file = signedFile

        if (uri != null && file != null) {
            scope.launch {
                running = true
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            output ->
                            file.inputStream().use { input ->
                                input.copyTo(output)
                            }
                        } ?: error("Cannot write selected destination")
                    }

                    status = "SIGNED APK SAVED"
                    report = report + "Saved APK to selected location"
                } catch (e: Exception) {
                    status = "SAVE FAILED"
                    report = report + (e.message ?: "Save error")
                } finally {
                    running = false
                }
            }
        }
    }

    fun copySelected(uri: Uri): File {
        val work = File(context.cacheDir, "venomous")
        work.mkdirs()

        val temp = File.createTempFile("selected_", ".apk", work)

        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Cannot open selected APK")

        return temp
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

        Text("APK Inspection • Rebuilding • Signing")

        OutlinedButton(
            onClick = {
                picker.launch(
                    arrayOf("application/vnd.android.package-archive")
                )
            },
            enabled = !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (apkUri == null) "SELECT APK" else "CHANGE APK")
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
                            val work = File(context.cacheDir, "venomous")
                            work.mkdirs()
                            val temp = copySelected(selected)

                            try {
                                val inspection =
                                    ApkInstrumenter().inspect(temp, work)

                                File(
                                    context.filesDir,
                                    "venomous_audit.log"
                                ).appendText(
                                    "\n${System.currentTimeMillis()} " +
                                    "Inspection ${inspection.sha256}; " +
                                    "warnings=${inspection.suspicious}\n"
                                )

                                inspection.findings +
                                    listOf("SHA-256: ${inspection.sha256}")
                            } finally {
                                temp.delete()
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
            Text("INSPECT APK")
        }

        Button(
            onClick = {
                val selected = apkUri ?: return@Button

                scope.launch {
                    running = true
                    signedFile = null
                    status = "REBUILDING AND SIGNING"
                    report = listOf(
                        "Creating a separate APK copy...",
                        "Checking ZIP paths and duplicate entries...",
                        "Removing obsolete APK signature metadata...",
                        "Aligning and signing..."
                    )

                    try {
                        val result = withContext(Dispatchers.IO) {
                            val work = File(context.cacheDir, "venomous")
                            work.mkdirs()
                            val temp = copySelected(selected)

                            try {
                                val output = File(
                                    context.filesDir,
                                    "venomous_exports"
                                )
                                output.mkdirs()

                                ApkRebuilder().rebuildAndSign(temp, output)
                            } finally {
                                temp.delete()
                            }
                        }

                        signedFile = result
                        report = listOf(
                            "Rebuild completed",
                            "APK signed with local Android Keystore key",
                            "Signature verification passed",
                            "Native library alignment requested: 4096 bytes",
                            "Original APK was not modified",
                            "Output: ${result.name}",
                            "Press SAVE SIGNED APK to export it"
                        )
                        status = "REBUILD AND SIGN COMPLETE"
                    } catch (e: Exception) {
                        report = listOf(
                            "REBUILD FAILED",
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
            Text("REBUILD + ALIGN + SIGN")
        }

        OutlinedButton(
            onClick = {
                saver.launch("Venomous-rebuilt-signed.apk")
            },
            enabled = signedFile != null && !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SAVE SIGNED APK")
        }

        HorizontalDivider()

        Text(
            "SECURITY REPORT",
            style = MaterialTheme.typography.titleMedium
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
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
