package org.localjournal.mobile.storage

import androidx.room.Room
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RoomInitializationTest {
    @Test fun upgradesV1WithoutReplacingJournalData() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        context.getDatabasePath(name).parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use {
            it.execSQL("CREATE TABLE experience (id TEXT NOT NULL PRIMARY KEY, title BLOB NOT NULL, body BLOB NOT NULL, createdAt INTEGER NOT NULL, sortAt INTEGER NOT NULL, favorite INTEGER NOT NULL)")
            it.execSQL("CREATE INDEX index_experience_sortAt_id ON experience(sortAt, id)")
            it.execSQL("INSERT INTO experience VALUES ('synthetic', X'00', X'01', 1, 2, 1)")
            it.version = 1
        }
        val db = Room.databaseBuilder(context, JournalDatabase::class.java, name).addMigrations(migration1To2).build()
        try {
            db.openHelper.writableDatabase.query("SELECT id FROM experience").use {
                assertTrue(it.moveToFirst())
                assertEquals("synthetic", it.getString(0))
            }
            assertTrue(db.medications().all().isEmpty())
            assertEquals(2, db.openHelper.writableDatabase.version)
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun createsV2AndRollsBackFailedTransaction() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            JournalDatabase::class.java).build()
        try {
            assertEquals(2, db.openHelper.writableDatabase.version)
            val medications = db.medications()
            val row = MedicationRow("m", byteArrayOf(0), 720, 1, 1, true)
            val failed = runCatching { db.withTransaction { medications.insert(row); error("rollback") } }
            assertTrue(failed.isFailure)
            assertTrue(medications.all().isEmpty())
            medications.insert(row)
            val event = MedicationEventRow("m", "2026-01-01", 2, 3, "TAKEN")
            assertNotEquals(-1L, medications.insertEvent(event))
            assertEquals(-1L, medications.insertEvent(event.copy(status = "MISSED")))
            assertEquals("TAKEN", medications.allEvents().single().status)
        } finally { db.close() }
    }
}
