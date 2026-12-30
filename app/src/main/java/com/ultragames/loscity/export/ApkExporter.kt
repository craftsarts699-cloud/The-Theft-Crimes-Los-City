package com.ultragames.loscity.export

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.ultragames.loscity.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.DecimalFormat

data class ApkInfo(
    val fileName: String,
    val versionName: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val isGoogleDriveInstalled: Boolean
)

sealed interface ApkExportResult {
    data class Saved(val locationLabel: String) : ApkExportResult
    data class Error(val message: String) : ApkExportResult
}

object ApkExporter {
    const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    const val GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs"
    private const val SHARED_DIR_NAME = "shared_apk"
    private const val BUFFER_SIZE = 64 * 1024

    fun readApkInfo(context: Context): ApkInfo {
        val versionName = BuildConfig.VERSION_NAME
        val fileName = "The-Theft-Crimes-Los-City-v${versionName}.apk"
        val sourceFile = File(context.applicationInfo.sourceDir)
        val sizeBytes = if (sourceFile.exists()) sourceFile.length() else 0L
        return ApkInfo(
            fileName = fileName,
            versionName = versionName,
            sizeBytes = sizeBytes,
            sizeLabel = formatSize(sizeBytes),
            isGoogleDriveInstalled = isPackageInstalled(context, GOOGLE_DRIVE_PACKAGE)
        )
    }

    suspend fun saveToDownloads(
        context: Context,
        fileName: String,
        onProgress: (Float) -> Unit
    ): ApkExportResult = withContext(Dispatchers.IO) {
        val sourceFile = File(context.applicationInfo.sourceDir)
        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return@withContext ApkExportResult.Error("Installed APK package could not be accessed.")
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext ApkExportResult.Error("Use the file picker to choose a save folder.")
        }

        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, APK_MIME_TYPE)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext ApkExportResult.Error("Could not create file in Downloads.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    copyWithProgress(sourceFile, out, onProgress)
                } ?: return@withContext ApkExportResult.Error("Could not open Downloads stream.")

                val finishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, finishValues, null, null)
                ApkExportResult.Saved("Downloads/$fileName")
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }.getOrElse { err ->
            ApkExportResult.Error(err.localizedMessage ?: "Failed to save APK.")
        }
    }

    suspend fun saveToDocumentUri(
        context: Context,
        targetUri: Uri,
        onProgress: (Float) -> Unit
    ): ApkExportResult = withContext(Dispatchers.IO) {
        val sourceFile = File(context.applicationInfo.sourceDir)
        if (!sourceFile.exists() || !sourceFile.canRead()) {
            return@withContext ApkExportResult.Error("Installed APK package could not be accessed.")
        }

        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                copyWithProgress(sourceFile, out, onProgress)
            } ?: return@withContext ApkExportResult.Error("Could not open destination file.")
            ApkExportResult.Saved("Selected folder")
        }.getOrElse { err ->
            ApkExportResult.Error(err.localizedMessage ?: "Failed to save APK.")
        }
    }

    suspend fun prepareSharedApkUri(
        context: Context,
        fileName: String,
        onProgress: (Float) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(context.applicationInfo.sourceDir)
            require(sourceFile.exists() && sourceFile.canRead()) {
                "Installed APK package could not be accessed."
            }
            val sharedDir = File(context.cacheDir, SHARED_DIR_NAME)
            if (!sharedDir.exists()) {
                sharedDir.mkdirs()
            } else {
                sharedDir.listFiles()?.forEach { it.delete() }
            }
            val destFile = File(sharedDir, fileName)
            FileOutputStream(destFile).use { out ->
                copyWithProgress(sourceFile, out, onProgress)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )
        }
    }

    fun buildShareIntent(
        apkUri: Uri,
        fileName: String,
        preferGoogleDrive: Boolean,
        googleDriveInstalled: Boolean
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = APK_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, apkUri)
            putExtra(Intent.EXTRA_SUBJECT, "The Theft Crimes : Los City APK")
            putExtra(Intent.EXTRA_TEXT, "Install $fileName — The Theft Crimes : Los City.")
            clipData = ClipData.newUri(null, fileName, apkUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (preferGoogleDrive && googleDriveInstalled) {
                setPackage(GOOGLE_DRIVE_PACKAGE)
            }
        }
        return if (preferGoogleDrive && googleDriveInstalled) {
            sendIntent
        } else {
            Intent.createChooser(sendIntent, "Share Los City APK")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun copyWithProgress(
        sourceFile: File,
        output: OutputStream,
        onProgress: (Float) -> Unit
    ) {
        val total = sourceFile.length().coerceAtLeast(1L)
        var copied = 0L
        var lastReported = -1f
        val buffer = ByteArray(BUFFER_SIZE)
        FileInputStream(sourceFile).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                output.write(buffer, 0, read)
                copied += read
                val fraction = (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                if (fraction - lastReported >= 0.02f || fraction >= 1f) {
                    lastReported = fraction
                    onProgress(fraction)
                }
            }
            output.flush()
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return "${DecimalFormat("0.0").format(mb)} MB"
    }
}
