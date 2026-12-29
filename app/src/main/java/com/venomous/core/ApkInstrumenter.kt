package com.venomous.core


import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import java.io.FileOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.security.MessageDigest

class ApkInstrumenter {

    fun extract(apk: File, destination: File) {
        require(apk.isFile) { "APK missing" }
        destination.mkdirs()

        val root = destination.canonicalFile

        ZipFile(apk).use { zip ->
            val names = mutableSetOf<String>()

            val entries = zip.entries()

            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name

                require(!name.startsWith("/"))
                require(!name.startsWith("\\"))
                require(!name.contains('\\'))
                require(name.split('/').none {
                    it == ".." || it == "."
                })
                require(names.add(name)) {
                    "Duplicate ZIP entry: $name"
                }

                val output = File(root, name).canonicalFile

                require(
                    output.toPath().startsWith(root.toPath())
                ) { "ZIP Slip detected" }

                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()

                    zip.getInputStream(entry).use { input ->
                        output.outputStream().use { out ->
                            input.copyTo(out, 64 * 1024)
                        }
                    }
                }
            }
        }
    }

    fun sha256(file: File): String {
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
