package com.splitandmerge.mkvslice.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the tracks that a split leaves out. Empty means that every track is kept, as before. */
object Migration_7_8 : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `jobs` ADD COLUMN `leftOutTracks` TEXT")
    }
}
