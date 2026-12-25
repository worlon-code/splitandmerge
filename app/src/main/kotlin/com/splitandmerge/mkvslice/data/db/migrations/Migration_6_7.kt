package com.splitandmerge.mkvslice.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the address of the file a merge wrote, so that the result screen can open and share it. */
object Migration_6_7 : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `jobs` ADD COLUMN `outputUri` TEXT")
    }
}
