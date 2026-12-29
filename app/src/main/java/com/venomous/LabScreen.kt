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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.venomous.core.ApkInstrumenter
import com.venomous.core.ApkRebuilder
import com.venomous.core.ApkVerification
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

    val auditFile = remember {
        File(context.filesDir, "venomous_audit.log")
    }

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
                        } ?: error("Cannot save APK")
                    }

                    status = "APK SAVED"
                    report = report + "Saved APK successfully"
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

    fun addAudit(message: String) {
        auditFile.appendText(
            "${System.currentTimeMillis()} | $message\n"
        )
    }

    fun execute(title: String, action: suspend () -> List<String>) {
        scope.launch {
            running = true
            status = title
            report = listOf("$title...")

            try {
                val result = withContext(Dispatchers.IO) {
                    action()
                }
                report = result
                status = "$title COMPLETE"
            } catch (e: Exception) {
                report = listOf(
                    "$title FAILED",
                    e.message ?: "Unknown error"
                )
                status = "ERROR"
            } finally {
                running = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "VENOMOUS LAB",
            style = MaterialTheme.typography.headlineMedium
        )

        Text("APK Inspection • Verification • Signing • Audit")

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
                val uri = apkUri ?: return@Button

                execute("APK INSPECTION") {
                    val work = File(context.cacheDir, "venomous")
                    work.mkdirs()
                    val temp = copySelected(uri)

                    try {
                        val result = ApkInstrumenter().inspect(temp, work)
                        addAudit(
                            "INSPECTION | SHA256=${result.sha256} | " +
                            "warnings=${result.suspicious}"
                        )
                        result.findings +
                            "SHA-256: ${result.sha256}"
                    } finally {
                        temp.delete()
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
                val uri = apkUri ?: return@Button

                execute("SIGNATURE VERIFICATION") {
                    val temp = copySelected(uri)
                    try {
                        val result = ApkVerification(context).verify(temp)
                        addAudit("SIGNATURE VERIFICATION | ${temp.name}")
                        result
                    } finally {
                        temp.delete()
                    }
                }
            },
            enabled = apkUri != null && !running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("VERIFY SIGNATURE + MANIFEST")
        }

        Button(
            onClick = {
                val uri = apkUri ?: return@Button
                signedFile = null

                execute("REBUILD AND SIGN") {
                    val temp = copySelected(uri)

                    try {
                        val output = File(
                            context.filesDir,
                            "venomous_exports"
                        )
                        output.mkdirs()

                        val result = ApkRebuilder()
                            .rebuildAndSign(temp, output)

                        signedFile = result
                        addAudit("REBUILD + SIGN | ${result.name}")

                        listOf(
                            "Rebuild completed",
                            "Signature verification passed",
                            "Original APK preserved",
                            "Output: ${result.name}",
                            "Use SAVE SIGNED APK to export"
                        )
                    } finally {
                        temp.delete()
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
            "AUDIT LOG",
            style = MaterialTheme.typography.titleMedium
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !running,
                onClick = {
                    execute("LOAD AUDIT LOG") {
                        if (!auditFile.exists()) {
                            listOf("No audit records yet")
                        } else {
                            auditFile.readLines()
                                .takeLast(300)
                                .reversed()
                        }
                    }
                }
            ) {
                Text("VIEW LOG")
            }

            OutlinedButton(
                enabled = !running,
                onClick = {
                    auditFile.writeText("")
                    report = listOf("Audit log cleared")
                    status = "LOG CLEARED"
                }
            ) {
                Text("CLEAR LOG")
            }
        }

        HorizontalDivider()

        Text(
            "RESULTS",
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
