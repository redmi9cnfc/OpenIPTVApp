package com.kraftplay.openiptv.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kraftplay.openiptv.model.EpgProgram

@Database(
    entities = [EpgProgram::class, CachedChannelEntity::class],
    version = 3,
    exportSchema = true
)
abstract class EpgDatabase : RoomDatabase() {
    abstract fun epgDao(): EpgDao
    abstract fun channelDao(): ChannelDao

    /** Trims the WAL and reclaims pages after pruning the rolling EPG window. */
    fun compactStorage() {
        val db = openHelper.writableDatabase
        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").close() }
        runCatching { db.execSQL("VACUUM") }
    }

    companion object {
        @Volatile
        private var INSTANCE: EpgDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v2 added nullable sourceUrl column on epg_programs.
                runCatching {
                    db.execSQL("ALTER TABLE epg_programs ADD COLUMN sourceUrl TEXT")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE epg_programs ADD COLUMN channelIdLower TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE epg_programs ADD COLUMN titleLower TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE epg_programs ADD COLUMN sourceUrlLower TEXT")

                db.execSQL(
                    "UPDATE epg_programs SET " +
                        "channelIdLower = LOWER(TRIM(channelId)), " +
                        "titleLower = LOWER(title), " +
                        "sourceUrlLower = LOWER(sourceUrl)"
                )

                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_epg_programs_channelIdLower_startTime_endTime " +
                        "ON epg_programs(channelIdLower, startTime, endTime)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_epg_programs_sourceUrlLower " +
                        "ON epg_programs(sourceUrlLower)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_epg_programs_endTime_startTime " +
                        "ON epg_programs(endTime, startTime)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_channels (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        position INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        url TEXT NOT NULL,
                        logoUrl TEXT,
                        category TEXT,
                        epgId TEXT,
                        tvgName TEXT,
                        catchup TEXT,
                        catchupSource TEXT,
                        catchupDays INTEGER,
                        customOrder INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_cached_channels_position ON cached_channels(position)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_cached_channels_category ON cached_channels(category)"
                )
            }
        }

        fun getDatabase(context: Context): EpgDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    EpgDatabase::class.java,
                    "epg_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
