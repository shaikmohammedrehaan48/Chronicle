package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.security.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        CategoryEntity::class,
        JournalEntryEntity::class,
        ChecklistItemEntity::class,
        JournalEntryFtsEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class ChronicleDatabase : RoomDatabase() {
    abstract fun chronicleDao(): ChronicleDao

    companion object {
        @Volatile
        private var INSTANCE: ChronicleDatabase? = null

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(name = "Personal", colorHex = 0xFF7C5DFA, isBuiltIn = true),
            CategoryEntity(name = "Family", colorHex = 0xFFE86F51, isBuiltIn = true),
            CategoryEntity(name = "Money", colorHex = 0xFF1F9D6B, isBuiltIn = true),
            CategoryEntity(name = "Work", colorHex = 0xFF2B6CB0, isBuiltIn = true),
            CategoryEntity(name = "Health", colorHex = 0xFF0E9AA7, isBuiltIn = true),
            CategoryEntity(name = "Study", colorHex = 0xFFD97706, isBuiltIn = true),
            CategoryEntity(name = "Fun", colorHex = 0xFFDB2777, isBuiltIn = true)
        )

        /**
         * Safely deduplicates categories case-insensitively, remaps entries.categoryId
         * to the surviving lowest id, and creates the UNIQUE index on categories(name).
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE entries
                    SET categoryId = (
                        SELECT MIN(c2.id)
                        FROM categories c2
                        WHERE LOWER(c2.name) = (
                            SELECT LOWER(c1.name) FROM categories c1 WHERE c1.id = entries.categoryId
                        )
                    )
                    WHERE categoryId IS NOT NULL
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    DELETE FROM categories
                    WHERE id NOT IN (SELECT MIN(id) FROM categories GROUP BY LOWER(name))
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_name ON categories (name)")
            }
        }

        /** Adds recurring reminder rules and optional local photo attachment paths. */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE entries ADD COLUMN attachmentPath TEXT")
            }
        }

        /** Adds FTS4 virtual table for fast offline full-text search over entry titles and bodies. */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS `entries_fts`
                    USING FTS4(`title` TEXT NOT NULL, `body` TEXT NOT NULL, content=`entries`)
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO `entries_fts`(`entries_fts`) VALUES('rebuild')")
            }
        }

        private const val DB_NAME = "chronicle.db"

        fun getInstance(context: Context): ChronicleDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    DatabaseKeyManager.loadNativeLibrary()
                    val passphrase = DatabaseKeyManager.getOrCreatePassphrase(appContext)
                    DatabaseKeyManager.migratePlaintextIfNeeded(appContext, DB_NAME, passphrase)
                    Room.databaseBuilder(
                        appContext,
                        ChronicleDatabase::class.java,
                        DB_NAME
                    )
                        .openHelperFactory(SupportOpenHelperFactory(passphrase))
                        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                        .build()
                        .also { INSTANCE = it }
                }
            }
        }
    }
}
