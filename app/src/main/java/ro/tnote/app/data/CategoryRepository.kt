package ro.tnote.app.data

import kotlinx.coroutines.flow.Flow
import ro.tnote.app.data.db.CalendarDao
import ro.tnote.app.data.db.CategoryDao
import ro.tnote.app.data.db.CategoryEntity
import ro.tnote.app.data.db.NoteDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val dao: CategoryDao,
    private val notes: NoteDao,
    private val calendar: CalendarDao,
) {
    fun observe(): Flow<List<CategoryEntity>> = dao.observeAll()

    suspend fun save(c: CategoryEntity): Long = dao.upsert(c.copy(name = c.name.trim()))

    /** Sterge categoria; notitele si taskurile ei raman, fara categorie. */
    suspend fun delete(id: Long) {
        notes.detachCategory(id)
        calendar.detachCategory(id)
        dao.deleteById(id)
    }
}
