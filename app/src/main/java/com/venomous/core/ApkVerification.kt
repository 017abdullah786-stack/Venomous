package com.venomous.core

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.android.apksig.ApkVerifier
import java.io.File
import java.security.MessageDigest

class ApkVerification(private val context: Context) {

    fun verify(apk: File): List<String> {
        require(apk.isFile) { "APK file not found" }

        val output = mutableListOf<String>()

        val result = ApkVerifier.Builder(apk)
            .build()
            .verify()

        output.add(
            if (result.isVerified) {
                "SIGNATURE: VERIFIED"
            } else {
                "SIGNATURE: NOT VERIFIED"
            }
        )

        output.add("V1 signature: ${result.isVerifiedUsingV1Scheme}")
        output.add("V2 signature: ${result.isVerifiedUsingV2Scheme}")
        output.add("V3 signature: ${result.isVerifiedUsingV3Scheme}")
        output.add("V4 signature: ${result.isVerifiedUsingV4Scheme}")

        result.errors.forEach {
            output.add("ERROR: $it")
        }

        result.warnings.forEach {
            output.add("WARNING: $it")
        }

        result.signerCertificates.forEachIndexed { index, cert ->
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(cert.encoded)
                .joinToString("") { "%02x".format(it) }

            output.add("Signer ${index + 1} SHA-256: $digest")
            output.add("Signer subject: ${cert.subjectX500Principal.name}")
        }

        val packageInfo = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.PackageInfoFlags.of(
                    PackageManager.GET_META_DATA.toLong()
                )
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.GET_META_DATA
            )
        }

        if (packageInfo == null) {
            output.add("MANIFEST: Android could not parse APK metadata")
        } else {
            output.add("Package: ${packageInfo.packageName}")

            val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }

            output.add("Version code: $versionCode")
            output.add("Version name: ${packageInfo.versionName ?: "Unknown"}")

            val app = packageInfo.applicationInfo

            if (app != null) {
                val label = context.packageManager
                    .getApplicationLabel(app)

                output.add("Application label: $label")

                if (Build.VERSION.SDK_INT >= 24) {
                    output.add("Minimum SDK: ${app.minSdkVersion}")
                    output.add("Target SDK: ${app.targetSdkVersion}")
                }
            }
        }

        return output
    }
}
