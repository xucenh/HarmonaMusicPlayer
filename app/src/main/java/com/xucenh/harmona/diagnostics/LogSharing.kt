package com.xucenh.harmona.diagnostics

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.xucenh.harmona.R

object LogSharing {
    private const val FILE_PROVIDER_AUTHORITY_SUFFIX = ".fileprovider"
    private const val LOG_MIME_TYPE = "text/plain"

    fun share(context: Context): Boolean {
        val logFile = AppLog.prepareForSharing(context)
        if (logFile == null) {
            AppLog.warn("Share", "Could not prepare the log file for sharing")
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + FILE_PROVIDER_AUTHORITY_SUFFIX,
                logFile,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = LOG_MIME_TYPE
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
                clipData = ClipData.newUri(context.contentResolver, logFile.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                sendIntent,
                context.getString(R.string.action_share_logs),
            ).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            AppLog.warn("Share", "Failed to open the system share sheet for logs", e)
            false
        }
    }
}
