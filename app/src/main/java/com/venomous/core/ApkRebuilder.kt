package com.venomous.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import java.io.File
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

class ApkRebuilder {

    companion object {
        private const val ALIAS = "VenomousLocalSigningKey"
        private const val MAX_ENTRIES = 20000
        private const val MAX_ENTRY_SIZE = 128L * 1024 * 1024
        private const val MAX_TOTAL_SIZE = 512L * 1024 * 1024
    }

    fun rebuildAndSign(input: File, outputDir: File): File {
        require(input.isFile) { "Input APK not found" }
        require(input.length() <= MAX_TOTAL_SIZE) {
            "Input APK exceeds size limit"
        }

        require(outputDir.exists() || outputDir.mkdirs()) {
            "Cannot create output directory"
        }

        val unsigned = File.createTempFile(
            "venomous_unsigned_", ".apk", outputDir
        )

        val signed = File(
            outputDir,
            "Venomous-rebuilt-${System.currentTimeMillis()}.apk"
        )

        try {
            rebuildZip(input, unsigned)

            val (privateKey, certificate) = getSigningIdentity()

            val signerConfig = ApkSigner.SignerConfig.Builder(
                "Venomous",
                privateKey,
                listOf(certificate)
            ).build()

            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(unsigned)
                .setOutputApk(signed)
                .setMinSdkVersion(23)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setV4SigningEnabled(false)
                .setLibraryPageAlignmentBytes(4096)
                .build()
                .sign()

            val verification = ApkVerifier.Builder(signed)
                .build()
                .verify()

            check(verification.isVerified) {
                "APK signature verification failed"
            }

            File(
                outputDir.parentFile ?: outputDir,
                "venomous_audit.log"
            ).appendText(
                "\n${System.currentTimeMillis()} " +
                "APK rebuilt, aligned and signed. " +
                "Signature verified. Output=${signed.name}\n"
            )

            return signed
        } catch (e: Exception) {
            signed.delete()
            throw e
        } finally {
            unsigned.delete()
        }
    }

    private fun rebuildZip(input: File, output: File) {
        val names = mutableSetOf<String>()
        var entryCount = 0
        var totalBytes = 0L

        ZipFile(input).use { zip ->
            ZipOutputStream(output.outputStream().buffered()).use { out ->
                val entries = zip.entries()

                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++

                    require(entryCount <= MAX_ENTRIES) {
                        "Too many ZIP entries"
                    }

                    val name = entry.name

                    require(
                        !name.startsWith("/") &&
                        !name.startsWith("\\") &&
                        !name.contains('\\') &&
                        name.split('/').none {
                            it == ".." || it == "."
                        }
                    ) {
                        "Unsafe ZIP entry: $name"
                    }

                    require(names.add(name)) {
                        "Duplicate ZIP entry: $name"
                    }

                    if (isOldSignature(name)) {
                        continue
                    }

                    require(entry.size <= MAX_ENTRY_SIZE) {
                        "ZIP entry too large: $name"
                    }

                    val newEntry = ZipEntry(name).apply {
                        if (entry.time >= 0) time = entry.time
                        comment = entry.comment
                        method = ZipEntry.DEFLATED
                    }

                    out.putNextEntry(newEntry)

                    if (!entry.isDirectory) {
                        zip.getInputStream(entry).use { stream ->
                            val buffer = ByteArray(65536)
                            var entryBytes = 0L

                            while (true) {
                                val count = stream.read(buffer)
                                if (count < 0) break

                                entryBytes += count
                                totalBytes += count

                                require(entryBytes <= MAX_ENTRY_SIZE) {
                                    "Entry exceeds extraction limit: $name"
                                }

                                require(totalBytes <= MAX_TOTAL_SIZE) {
                                    "Total ZIP contents exceed limit"
                                }

                                out.write(buffer, 0, count)
                            }
                        }
                    }

                    out.closeEntry()
                }
            }
        }
    }

    private fun isOldSignature(name: String): Boolean {
        val upper = name.uppercase(Locale.ROOT)

        if (!upper.startsWith("META-INF/")) return false

        val base = upper.substringAfterLast('/')

        return base == "MANIFEST.MF" ||
            base.endsWith(".SF") ||
            base.endsWith(".RSA") ||
            base.endsWith(".DSA") ||
            base.endsWith(".EC") ||
            base.startsWith("SIG-")
    }

    private fun getSigningIdentity(): Pair<PrivateKey, X509Certificate> {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        if (!keyStore.containsAlias(ALIAS)) {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_RSA,
                "AndroidKeyStore"
            )

            val now = System.currentTimeMillis()

            val spec = KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setSignaturePaddings(
                    KeyProperties.SIGNATURE_PADDING_RSA_PKCS1
                )
                .setCertificateSubject(
                    X500Principal("CN=Venomous Local APK Signing")
                )
                .setCertificateSerialNumber(BigInteger.ONE)
                .setCertificateNotBefore(Date(now - 86400000L))
                .setCertificateNotAfter(
                    Date(now + 10L * 365 * 86400000L)
                )
                .setUserAuthenticationRequired(false)
                .build()

            generator.initialize(spec)
            generator.generateKeyPair()
        }

        val privateKey = keyStore.getKey(ALIAS, null) as PrivateKey
        val certificate = keyStore.getCertificate(ALIAS) as X509Certificate

        return Pair(privateKey, certificate)
    }
}
