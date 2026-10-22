package com.kdvc.mobile.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.User
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CsvExporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun buildCourseSummaryCsv(students: List<User>, classes: List<ClassSession>): String =
        CsvBuilder.buildCourseSummaryCsv(students, classes)

    fun buildAttendanceCsv(students: List<User>, klass: ClassSession): String =
        CsvBuilder.buildAttendanceCsv(students, klass)

    fun shareCsv(content: String, filename: String, title: String) {
        val safeName = filename.replace(Regex("[^a-zA-Z0-9_.-]"), "_")
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, safeName).apply { writeText(content, Charsets.UTF_8) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
