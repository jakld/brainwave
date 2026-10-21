package com.jakld.brainwave.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jakld.brainwave.data.db.BrainwaveDatabase
import com.jakld.brainwave.domain.ThoughtStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals

/** A 1.0 database (schema 1, as exported by Room) opens in the current version with every thought intact and open. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val schemas = File("schemas/com.jakld.brainwave.data.db.BrainwaveDatabase")

    private fun createV1(path: File) {
        val db = Json.parseToJsonElement(File(schemas, "1.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(path, null).use { sql ->
            for (e in db["entities"]!!.jsonArray) {
                val entity = e.jsonObject
                val table = entity["tableName"]!!.jsonPrimitive.content
                sql.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { sql.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            db["setupQueries"]!!.jsonArray.forEach { sql.execSQL(it.jsonPrimitive.content) }
            sql.version = 1
            sql.execSQL("INSERT INTO ideas (id, title, description, pinned, createdAt, updatedAt) VALUES ('i', 'App', '', 0, 1, 1)")
            sql.execSQL("INSERT INTO thoughts (id, ideaId, text, createdAt, updatedAt) VALUES ('t1', 'i', 'one', 1, 1), ('t2', 'i', 'two', 2, 2)")
        }
    }

    @Test
    fun migratesOneToTwo() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration-test.db").apply { parentFile?.mkdirs(); delete() }
        createV1(file)

        val db = androidx.room.Room.databaseBuilder(context, BrainwaveDatabase::class.java, file.absolutePath).allowMainThreadQueries().build()
        try {
            val thoughts = db.ideas().thoughts("i")
            assertEquals(listOf("one", "two"), thoughts.map { it.text })
            assertEquals(listOf(ThoughtStatus.OPEN, ThoughtStatus.OPEN), thoughts.map { it.status })
            assertEquals(2, db.ideas().observeActive().first().single().openThoughtCount)
        } finally {
            db.close()
        }
    }
}
