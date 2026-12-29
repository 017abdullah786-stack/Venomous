package com.venomous

import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

@Composable
fun PayloadScreen() {
    var message by remember { mutableStateOf("VENOMOUS diagnostic test") }
    var hex by remember { mutableStateOf("") }
    var base64 by remember { mutableStateOf("") }
    var hash by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("READY") }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("PAYLOAD LAB", style = MaterialTheme.typography.headlineMedium)
        Text("Diagnostic record generator — non-executable")

        OutlinedTextField(
            value = message,
            onValueChange = { message = it.take(500) },
            label = { Text("Diagnostic message") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                try {
                    val body = message.toByteArray(Charsets.UTF_8)
                    require(body.size <= 2048) {
                        "Message is too large"
                    }

                    val output = ByteArrayOutputStream()
                    DataOutputStream(output).use { data ->
                        data.writeBytes("VNM1")
                        data.writeByte(1)
                        data.writeByte(1)
                        data.writeShort(body.size)
                        data.write(body)
                    }

                    val record = output.toByteArray()

                    hex = record.joinToString(" ") {
                        "%02X".format(it.toInt() and 0xFF)
                    }

                    base64 = Base64.encodeToString(
                        record,
                        Base64.NO_WRAP
                    )

                    hash = MessageDigest
                        .getInstance("SHA-256")
                        .digest(record)
                        .joinToString("") {
                            "%02x".format(it.toInt() and 0xFF)
                        }

                    status = "DIAGNOSTIC RECORD GENERATED"
                } catch (e: Exception) {
                    status = "ERROR: ${e.message ?: "Generation failed"}"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("GENERATE DIAGNOSTIC RECORD")
        }

        Text("Status: $status")

        HorizontalDivider()

        Text("HEX OUTPUT", style = MaterialTheme.typography.titleMedium)
        SelectionContainer {
            Text(
                if (hex.isEmpty()) "No record generated" else hex,
                style = MaterialTheme.typography.bodySmall
            )
        }
        OutlinedButton(
            enabled = hex.isNotEmpty(),
            onClick = { clipboard.setText(AnnotatedString(hex)) }
        ) {
            Text("COPY HEX")
        }

        HorizontalDivider()

        Text("BASE64 OUTPUT", style = MaterialTheme.typography.titleMedium)
        SelectionContainer {
            Text(
                if (base64.isEmpty()) "No record generated" else base64,
                style = MaterialTheme.typography.bodySmall
            )
        }
        OutlinedButton(
            enabled = base64.isNotEmpty(),
            onClick = { clipboard.setText(AnnotatedString(base64)) }
        ) {
            Text("COPY BASE64")
        }

        HorizontalDivider()

        Text("SHA-256", style = MaterialTheme.typography.titleMedium)
        SelectionContainer {
            Text(
                if (hash.isEmpty()) "No hash generated" else hash,
                style = MaterialTheme.typography.bodySmall
            )
        }
        OutlinedButton(
            enabled = hash.isNotEmpty(),
            onClick = { clipboard.setText(AnnotatedString(hash)) }
        ) {
            Text("COPY SHA-256")
        }

        Text(
            "Format: VNM1 header, version, record type, body length, " +
                "and UTF-8 diagnostic message. This record is data only; " +
                "it contains no executable instructions or network access.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
