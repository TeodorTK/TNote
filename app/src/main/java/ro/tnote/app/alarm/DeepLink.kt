package ro.tnote.app.alarm

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/** Tinta de navigare ceruta din exterior (tap pe notificare). */
object DeepLink {
    data class Target(val type: String, val id: Long)

    const val EXTRA_TYPE = "tnote.type"
    const val EXTRA_ID = "tnote.id"
    const val TYPE_NOTE = "note"
    const val TYPE_TODO = "todo"
    const val TYPE_CAL = "cal"
    /** id = epochDay: deschide calendarul pe acea zi. */
    const val TYPE_DAY = "day"
    const val TYPE_NEW_NOTE = "new_note"
    const val TYPE_NEW_LIST = "new_list"
    const val TYPE_NEW_TASK = "new_task"

    val target = MutableStateFlow<Target?>(null)

    fun fromIntent(intent: Intent?) {
        val t = intent?.getStringExtra(EXTRA_TYPE) ?: return
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (t.startsWith("new_")) target.value = Target(t, 0)
        else if (id >= 0) target.value = Target(t, id)
        intent.removeExtra(EXTRA_TYPE)
    }

    fun consume() { target.value = null }
}
