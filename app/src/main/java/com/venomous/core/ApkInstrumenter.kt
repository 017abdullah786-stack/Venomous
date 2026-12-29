package com.venomous.core

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class ApkInstrumenter {

    data class Report(
        val findings: List<String>,
        val entries: Int,
        val totalSize: Long,
        val sha256: String,
        val suspicious: Int,
        val arm64Libraries: Int
    )

    companion object {
        private const val MAX_APK_SIZE = 512L * 1024 * 1024
        private const val MAX_ENTRY_SIZE = 128L * 1024 * 1024
        private const val MAX_TOTAL_SIZE = 512L * 1024 * 1024
        private const val MAX_ENTRIES = 20000
    }

    fun inspect(apk: File, workDir: File): Report {
        require(apk.isFile) { "APK file does not exist" }
        require(apk.length() <= MAX_APK_SIZE) { "APK exceeds 512 MB limit" }

        val findings = mutableListOf<String>()
        val names = mutableSetOf<String>()
        var total = 0L
        var count = 0
        var suspicious = 0
        var arm64 = 0
        var manifestFound = false
        var dexFound = false
        var resourcesFound = false

        ZipFile(apk).use { zip ->
            val entries = zip.entries()

            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                count++

                require(count <= MAX_ENTRIES) {
                    "APK contains too many ZIP entries"
                }

                val name = entry.name

                val unsafePath =
                    name.startsWith("/") ||
                    name.startsWith("\\") ||
                    name.contains('\\') ||
                    name.split('/').any {
                        it == ".." || it == "."
                    }

                if (unsafePath) {
                    suspicious++
                    findings.add("WARNING: Unsafe ZIP path: $name")
                }

                if (!names.add(name)) {
                    suspicious++
                    findings.add("WARNING: Duplicate ZIP entry: $name")
                }

                if (entry.size < 0 || entry.compressedSize < 0) {
                    suspicious++
                    findings.add("WARNING: Invalid ZIP size metadata: $name")
                    continue
                }

                if (entry.size > MAX_ENTRY_SIZE) {
                    suspicious++
                    findings.add("WARNING: Oversized entry: $name")
                    continue
                }

                total += entry.size

                require(total <= MAX_TOTAL_SIZE) {
                    "APK uncompressed contents exceed 512 MB"
                }

                if (entry.compressedSize == 0L && entry.size > 0L) {
                    suspicious++
                    findings.add("WARNING: Suspicious compression metadata: $name")
                } else if (entry.compressedSize > 0L &&
                    entry.size / entry.compressedSize.coerceAtLeast(1L) > 200L
                ) {
                    suspicious++
                    findings.add("WARNING: High compression ratio: $name")
                }

                if (name == "AndroidManifest.xml") {
                    manifestFound = true
                    findings.add("Found AndroidManifest.xml")

                    if (entry.size <= 8L * 1024 * 1024) {
                        val temp = File.createTempFile(
                            "venomous_manifest_", ".bin", workDir
                        )

                        try {
                            zip.getInputStream(entry).use { input ->
                                temp.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }

                            try {
                                val chunks = AxmModifier().inspect(temp)
                                findings.add(
                                    "Binary XML: ${chunks.size} valid chunks"
                                )
                            } catch (e: Exception) {
                                findings.add(
                                    "Manifest XML inspection warning: ${e.message}"
                                )
                            }
                        } finally {
                            temp.delete()
                        }
                    } else {
                        findings.add("Manifest exceeds inspection size limit")
                    }
                }

                if (name == "classes.dex") {
                    dexFound = true
                    findings.add("Found classes.dex")
                }

                if (name == "resources.arsc") {
                    resourcesFound = true
                    findings.add("Found resources.arsc")
                }

                if (name.startsWith("lib/arm64-v8a/") &&
                    name.endsWith(".so") && !entry.isDirectory
                ) {
                    arm64++

                    val temp = File.createTempFile(
                        "venomous_elf_", ".so", workDir
                    )

                    try {
                        zip.getInputStream(entry).use { input ->
                            temp.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }

                        val result = ElfValidator.validate(temp)
                        findings.add(
                            "$name: ${result.message}"
                        )

                        if (!result.valid) suspicious++
                    } finally {
                        temp.delete()
                    }
                }
            }
        }

        findings.add("ZIP entries: $count")
        findings.add("Uncompressed size: $total bytes")
        findings.add("Manifest present: $manifestFound")
        findings.add("DEX present: $dexFound")
        findings.add("Resources present: $resourcesFound")
        findings.add("ARM64 libraries: $arm64")
        findings.add("Security warnings: $suspicious")

        return Report(
            findings = findings,
            entries = count,
            totalSize = total,
            sha256 = sha256(apk),
            suspicious = suspicious,
            arm64Libraries = arm64
        )
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")

        file.inputStream().use { input ->
            val buffer = ByteArray(65536)

            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }

        return digest.digest().joinToString("") {
            "%02x".format(it)
        }
    }
}
