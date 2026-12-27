package com.splitandmerge.mkvslice.data.db.migrations

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.splitandmerge.mkvslice.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration_9_10Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        listOf(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate_9_to_10_keeps_older_jobs() {
        helper.createDatabase("test-migration-9-10.db", 9).apply {
            execSQL("""
                INSERT INTO jobs
                (id, type, createdAt, updatedAt, status, progressPct, sourceUri, outputDirUri, outputBaseName, outputContainer, splitFormat)
                VALUES
                ('job-1', 'MERGE', 1718300000000, 1718300000000, 'DONE', 100, '', 'content://output', 'film', '.mkv', 'STRUCTURAL')
            """.trimIndent())
            execSQL("""
                INSERT INTO parts (id, jobId, `index`, name, sourceUri, startSec, endSec, status)
                VALUES ('part-1', 'job-1', 1, 'film.part001.mkv', 'content://part1', 0.0, 10.0, 'DONE')
            """.trimIndent())
            close()
        }

        val db = helper.runMigrationsAndValidate("test-migration-9-10.db", 10, true, Migration_9_10)

        db.query("SELECT outputBaseName, jobDetails FROM jobs WHERE id = 'job-1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("film", it.getString(0))
            assertTrue(it.isNull(1))
        }
        db.query("SELECT sourceUri FROM parts WHERE jobId = 'job-1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("content://part1", it.getString(0))
        }
    }
}
