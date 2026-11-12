package ro.tnote.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class Attachment(val fileName: String, val displayName: String, val mime: String)

/** Atasamentele traiesc in filesDir/attachments (intern, supravietuiesc in backup). */
@Singleton
class AttachmentStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    val dir: File get() = File(ctx.filesDir, "attachments").also { it.mkdirs() }

    fun file(name: String) = File(dir, name)

    suspend fun import(uri: Uri): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
            var display = "file"
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) display = it.getString(0) ?: display
            }
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?: display.substringAfterLast('.', "bin")
            val name = "${UUID.randomUUID()}.$ext"
            ctx.contentResolver.openInputStream(uri)!!.use { input ->
                file(name).outputStream().use { input.copyTo(it) }
            }
            Attachment(name, display, mime)
        }.getOrNull()
    }

    fun delete(names: Collection<String>) = names.forEach { runCatching { file(it).delete() } }
}
