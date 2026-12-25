package com.everybuy.mobile.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ApkVerificationResult {
    data object Valid : ApkVerificationResult
    data class Invalid(val message: String) : ApkVerificationResult
}

@Singleton
class ApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val updatesDir: File
        get() = File(context.cacheDir, "updates").also { it.mkdirs() }

    fun apkFileFor(tag: String): File {
        val safeName = tag.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(updatesDir, "everybuy-$safeName.apk")
    }

    /** Deletes stale APK and partial download files from app cache. */
    fun cleanupOldFiles(keepFile: File? = null) {
        val dir = updatesDir
        val files = dir.listFiles() ?: return
        val keepPath = keepFile?.absolutePath
        files.forEach { file ->
            if (file.absolutePath != keepPath) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Verifies optional SHA-256 digest, APK archive validity, matching package name,
     * and strictly higher versionCode compared to the currently installed app.
     */
    suspend fun verifyApk(
        file: File,
        expectedDigest: String?,
        installedVersionCode: Int,
    ): ApkVerificationResult = withContext(Dispatchers.IO) {
        if (!file.isFile || file.length() == 0L) {
            return@withContext ApkVerificationResult.Invalid("The downloaded APK file is missing or empty.")
        }

        val expectedSha256 = UpdateVersionLogic.parseSha256Digest(expectedDigest)
        if (expectedSha256 != null) {
            val actualSha256 = sha256Hex(file)
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                file.delete()
                return@withContext ApkVerificationResult.Invalid(
                    "The downloaded APK failed integrity verification (SHA-256 mismatch).",
                )
            }
        }

        val archiveInfo: PackageInfo = try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, 0)
            }
        } catch (_: Exception) {
            null
        } ?: run {
            file.delete()
            return@withContext ApkVerificationResult.Invalid("The downloaded file is not a valid Android APK.")
        }

        if (archiveInfo.packageName != context.packageName) {
            file.delete()
            return@withContext ApkVerificationResult.Invalid(
                "This APK is for a different app package (${archiveInfo.packageName}) and cannot update Everybuy.",
            )
        }

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        if (archiveVersionCode <= installedVersionCode.toLong()) {
            file.delete()
            return@withContext ApkVerificationResult.Invalid(
                "This APK version ($archiveVersionCode) is not newer than the installed build ($installedVersionCode).",
            )
        }

        ApkVerificationResult.Valid
    }

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    /** Opens Android's "Install unknown apps" setting specifically for Everybuy. */
    fun openUnknownAppSourcesSettings(): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    /** Hands the verified APK to the system package installer via FileProvider. */
    fun launchInstaller(file: File): Result<Unit> = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
