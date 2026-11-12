package ro.tnote.app.share

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow

/** Continut primit prin "Partajeaza -> TNote". */
object ShareIntake {
    class Shared(val title: String, val text: String, val images: List<Uri>)

    val content = MutableStateFlow<Shared?>(null)
    /** Fisier .tnote primit pentru import. */
    val importUri = MutableStateFlow<Uri?>(null)

    fun consume() { content.value = null }

    fun handle(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            // doar fisiere reale; scurtaturile si deep link-urile folosesc schema tnote://
            Intent.ACTION_VIEW -> intent.data?.takeIf { it.scheme == "content" || it.scheme == "file" }?.let { importUri.value = it }
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                when {
                    type.startsWith("image/") && stream != null -> content.value = Shared("", "", listOf(stream))
                    type == "application/octet-stream" && stream != null -> importUri.value = stream
                    type.startsWith("text/") -> {
                        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                        if (text.isNotBlank() || subject.isNotBlank()) content.value = Shared(subject, text, emptyList())
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val imgs = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                if (imgs.isNotEmpty()) content.value = Shared("", "", imgs)
            }
        }
        // evita reprocesarea la recreare
        val consumed = intent.action == Intent.ACTION_SEND || intent.action == Intent.ACTION_SEND_MULTIPLE ||
            (intent.action == Intent.ACTION_VIEW && (intent.data?.scheme == "content" || intent.data?.scheme == "file"))
        if (consumed) intent.action = null
    }
}
