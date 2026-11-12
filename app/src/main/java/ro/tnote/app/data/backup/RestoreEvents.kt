package ro.tnote.app.data.backup

import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Se incrementeaza dupa o restaurare: UI-ul isi reseteaza starea (notite deschise etc.). */
@Singleton
class RestoreEvents @Inject constructor() {
    val epoch = MutableStateFlow(0)
}
