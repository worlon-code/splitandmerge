package com.splitandmerge.mkvslice.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import com.splitandmerge.mkvslice.domain.cleanup.OLD_RELEASE_GROUP_REGEX
import com.splitandmerge.mkvslice.domain.cleanup.RELEASE_GROUP_REGEX

/** Built-in rules are copied into the database at the first start, so a corrected one has to be put there. */
object CleanupRuleUpdates {
    /** A rule that the user changed is left alone. */
    fun apply(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE cleanup_patterns SET regex = ? WHERE id = 'release_group' AND regex = ?",
            arrayOf(RELEASE_GROUP_REGEX, OLD_RELEASE_GROUP_REGEX)
        )
    }
}
