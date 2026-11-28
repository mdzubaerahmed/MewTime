package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.OpenableColumns
import android.text.Html
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.data.SemesterWithCourses
import java.io.File
import java.util.UUID

private const val MAX_ATTACHMENT_BYTES = 3_000_000L

fun copyTextToClipboard(context: Context, label: String, text: String): Boolean {
    return try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    } catch (_: Exception) {
        false
    }
}

fun sharePlainText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

fun openExternalUrl(context: Context, rawUrl: String): Boolean {
    val normalized = rawUrl.trim().let {
        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
    }
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Copies a user-picked photo or PDF into app-private storage (<= 3 MB) without storage permissions.
 * Returns Pair(displayName, relativePathUnderFilesDir) or null if oversized/unreadable.
 */
fun saveAttachmentLocally(
    context: Context,
    uri: Uri,
    fallbackPrefix: String,
): Pair<String, String>? {
    val resolver = context.contentResolver
    var displayName = "${fallbackPrefix}_${System.currentTimeMillis()}"
    var sizeBytes = -1L

    resolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0) {
                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
            if (sizeIdx >= 0) {
                sizeBytes = cursor.getLong(sizeIdx)
            }
        }
    }

    if (sizeBytes > MAX_ATTACHMENT_BYTES) {
        return null
    }

    val attachmentsDir = File(context.filesDir, "attachments").apply { mkdirs() }
    val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val targetFile = File(attachmentsDir, "${UUID.randomUUID().toString().take(8)}_$safeName")

    resolver.openInputStream(uri)?.use { input ->
        val bytes = input.readBytes()
        if (bytes.size.toLong() > MAX_ATTACHMENT_BYTES) {
            return null
        }
        targetFile.writeBytes(bytes)
    } ?: return null

    return displayName to "attachments/${targetFile.name}"
}

fun resolveAttachmentFile(context: Context, relativePath: String): File {
    return File(context.filesDir, relativePath)
}

fun openLocalAttachment(context: Context, relativePath: String): Boolean {
    return try {
        val file = resolveAttachmentFile(context, relativePath)
        if (!file.exists()) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mime = if (relativePath.endsWith(".pdf", ignoreCase = true)) {
            "application/pdf"
        } else {
            "image/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

fun saveAndShareBackupJson(context: Context, json: String, emailMode: Boolean) {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val backupFile = File(exportDir, "mewtime-backup.json")
    backupFile.writeText(json)

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        backupFile,
    )

    val intent = if (emailMode) {
        Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "MewTime backup ${todayDateKey()}")
            putExtra(Intent.EXTRA_TEXT, "Attached is my MewTime backup (${todayDateKey()}).")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(
        Intent.createChooser(
            intent,
            if (emailMode) "Email MewTime Backup" else "Save or Share MewTime Backup"
        )
    )
}

fun printSemesterPlanPdf(
    context: Context,
    profileName: String,
    semesters: List<SemesterWithCourses>,
) {
    val htmlBody = buildString {
        append("<html><head><style>")
        append("body{font-family:sans-serif;padding:24px;color:#1b1f2e;}")
        append("h1{margin:0 0 6px;color:#262c44;} p.sub{color:#555;margin:0 0 20px;}")
        append(".sem{margin-bottom:22px;border:1px solid #d7dce8;border-radius:12px;padding:16px;}")
        append(".sem h2{margin:0 0 12px;color:#353d5e;}")
        append(".course{padding:10px 0;border-top:1px solid #eee;}")
        append(".badge{display:inline-block;background:#ffd08a;padding:3px 8px;border-radius:6px;font-size:12px;font-weight:bold;margin-top:4px;}")
        append("</style></head><body>")
        append("<h1>MewTime Semester Plan</h1>")
        append("<p class='sub'>Student: ${Html.escapeHtml(profileName)} &middot; Exported ${todayDateKey()}</p>")
        if (semesters.isEmpty()) {
            append("<p>No semesters added yet.</p>")
        } else {
            semesters.forEach { swc ->
                append("<div class='sem'><h2>${Html.escapeHtml(swc.semester.name)}</h2>")
                if (swc.courses.isEmpty()) {
                    append("<p>No courses yet.</p>")
                } else {
                    swc.courses.forEach { c ->
                        append("<div class='course'><strong>${Html.escapeHtml(c.name)}</strong>")
                        if (c.examDate.isNotBlank()) {
                            append("<br><span class='badge'>Exam: ${Html.escapeHtml(c.examDate)}</span>")
                        }
                        if (c.syllabus.isNotBlank()) {
                            append("<p>${Html.escapeHtml(c.syllabus)}</p>")
                        }
                        if (c.link.isNotBlank()) {
                            append("<p>Reference: ${Html.escapeHtml(c.link)}</p>")
                        }
                        append("</div>")
                    }
                }
                append("</div>")
            }
        }
        append("</body></html>")
    }

    val webView = WebView(context)
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView?, url: String?) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
            val jobName = "MewTime_Semester_Plan_${todayDateKey()}"
            val adapter = webView.createPrintDocumentAdapter(jobName)
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        }
    }
    webView.loadDataWithBaseURL(null, htmlBody, "text/html", "UTF-8", null)
}
