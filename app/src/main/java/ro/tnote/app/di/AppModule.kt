package ro.tnote.app.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ro.tnote.app.data.db.TNoteDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): TNoteDatabase =
        Room.databaseBuilder(ctx, TNoteDatabase::class.java, "tnote.db").build()

    @Provides fun categoryDao(db: TNoteDatabase) = db.categoryDao()
    @Provides fun noteDao(db: TNoteDatabase) = db.noteDao()
    @Provides fun todoDao(db: TNoteDatabase) = db.todoDao()
    @Provides fun calendarDao(db: TNoteDatabase) = db.calendarDao()
}
