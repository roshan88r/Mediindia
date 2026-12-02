package com.example.data.network

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

data class AppIdentityInfo(
    val packageName: String,
    val sha1ColonSeparated: String?,
    val sha1HeaderHex: String?
)

object AppSignatureHelper {

    fun getAppIdentity(context: Context): AppIdentityInfo {
        val packageName = context.packageName
        val certBytes = getFirstSigningCertificateBytes(context, packageName)
        if (certBytes == null) {
            return AppIdentityInfo(
                packageName = packageName,
                sha1ColonSeparated = null,
                sha1HeaderHex = null
            )
        }
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        val colonSeparated = digest.joinToString(":") { byte -> "%02X".format(byte) }
        val compactHex = digest.joinToString("") { byte -> "%02X".format(byte) }
        return AppIdentityInfo(
            packageName = packageName,
            sha1ColonSeparated = colonSeparated,
            sha1HeaderHex = compactHex
        )
    }

    @Suppress("DEPRECATION")
    private fun getFirstSigningCertificateBytes(context: Context, packageName: String): ByteArray? {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                val signatures = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signatures?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }
}
