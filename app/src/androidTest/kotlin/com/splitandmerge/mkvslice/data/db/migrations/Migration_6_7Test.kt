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
class Migration_6_7Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        listOf(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate_6_to_7_keeps_jobs_and_adds_an_empty_output_address() {
        helper.createDatabase("test-migration-6-7.db", 6).apply {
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

        val db = helper.runMigrationsAndValidate("test-migration-6-7.db", 7, true, Migration_6_7)

        db.query("SELECT outputBaseName, outputUri FROM jobs WHERE id = 'job-1'").use {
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
