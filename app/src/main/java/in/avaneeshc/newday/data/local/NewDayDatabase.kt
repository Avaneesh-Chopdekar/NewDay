package `in`.avaneeshc.newday.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import `in`.avaneeshc.newday.data.local.dao.DocumentDao
import `in`.avaneeshc.newday.data.local.entity.DocumentEntity
import `in`.avaneeshc.newday.data.local.entity.DocumentNoteEntity
import `in`.avaneeshc.newday.data.local.entity.PageAnnotationEntity
import `in`.avaneeshc.newday.data.local.entity.ReadingProgressEntity

@Database(
    entities = [
        DocumentEntity::class,
        ReadingProgressEntity::class,
        DocumentNoteEntity::class,
        PageAnnotationEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class NewDayDatabase : RoomDatabase() {

    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: NewDayDatabase? = null

        fun getDatabase(context: Context): NewDayDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NewDayDatabase::class.java,
                    "newday_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS page_annotations (
                        id TEXT NOT NULL PRIMARY KEY,
                        documentId TEXT NOT NULL,
                        pageNumber INTEGER NOT NULL,
                        tool TEXT NOT NULL,
                        points TEXT NOT NULL,
                        FOREIGN KEY(documentId) REFERENCES documents(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_page_annotations_documentId_pageNumber " +
                        "ON page_annotations(documentId, pageNumber)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE documents SET lastOpenedTimestamp = 0 " +
                        "WHERE lastOpenedTimestamp = creationTimestamp"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE documents ADD COLUMN contentHash TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE documents ADD COLUMN textToSpeechEnabled INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }
}
