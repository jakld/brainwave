package com.jakld.brainwave.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jakld.brainwave.data.backup.BackupException
import com.jakld.brainwave.data.backup.BackupService
import com.jakld.brainwave.data.backup.ImportData
import com.jakld.brainwave.data.backup.ImportMode
import com.jakld.brainwave.data.db.BrainwaveDatabase
import com.jakld.brainwave.data.repo.IdeasRepository
import com.jakld.brainwave.data.repo.NotesRepository
import com.jakld.brainwave.data.repo.TaskDraft
import com.jakld.brainwave.data.repo.TaskObserver
import com.jakld.brainwave.data.repo.TasksRepository
import com.jakld.brainwave.data.repo.TrashRepository
import com.jakld.brainwave.data.settings.SettingsRepository
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.ThoughtStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private class TestClock(var instant: Instant) : Clock {
        override fun now() = instant
        override fun zone(): ZoneId = ZoneId.of("Europe/Berlin")
    }

    private val clock = TestClock(Instant.parse("2026-03-10T08:00:00Z"))
    private lateinit var db: BrainwaveDatabase
    private lateinit var settings: SettingsRepository
    private val changed = mutableListOf<String>()

    private val notes get() = NotesRepository(db, clock)
    private val ideas get() = IdeasRepository(db, clock)
    private val tasks get() = TasksRepository(db, clock) { observer }
    private val backup get() = BackupService(db, settings, clock)
    private val observer = object : TaskObserver {
        override suspend fun onTasksChanged(ids: Collection<String>) {
            changed += ids
        }
    }

    @Before
    fun setUp() {
        db = BrainwaveDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
        settings = SettingsRepository(PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") })
    }

    @After
    fun tearDown() = db.close()

    private fun draft(title: String, due: LocalDate? = clock.today(), rec: Recurrence = Recurrence.NONE) =
        TaskDraft(title, "", due, null, rec, reminderEnabled = true, reminderTime = null, remindDayBefore = false)

    @Test
    fun noteTrashRestoreAndPurge() = runTest {
        val n = notes.create("A", "body")
        notes.trash(n.id)
        assertTrue(notes.active.first().isEmpty())
        assertEquals(listOf(n.id), notes.trash.first().map { it.id })
        notes.restore(n.id)
        assertEquals(listOf(n.id), notes.active.first().map { it.id })

        notes.trash(n.id)
        clock.instant = clock.instant.plus(Duration.ofDays(31))
        TrashRepository(db, clock).purgeExpired()
        assertNull(notes.get(n.id))
    }

    @Test
    fun searchMatchesInsideWordsAndEscapes() = runTest {
        notes.create("Einkaufsliste", "Milch")
        notes.create("100% sicher", "")
        assertEquals(1, notes.search("kaufs").first().size)
        assertEquals(1, notes.search("100%").first().size)
        assertEquals(0, notes.search("_").first().size)
    }

    @Test
    fun ideaSearchFindsThoughtsAndDeleteCascades() = runTest {
        val i = ideas.save(null, "App", "")
        ideas.addThought(i.id, "use Compose")
        assertEquals(listOf(i.id), ideas.search("compose").first().map { it.id })
        assertEquals(1, ideas.active.first().single().thoughtCount)
        ideas.deleteForever(i.id)
        assertTrue(db.ideas().allThoughts().isEmpty())
    }

    @Test
    fun convertIdeaToNote() = runTest {
        val i = ideas.save(null, "App", "desc")
        ideas.addThought(i.id, "one")
        ideas.addThought(i.id, "two")
        val three = ideas.addThought(i.id, "three")!!
        ideas.setThoughtStatus(three.id, ThoughtStatus.DISCARDED)
        val two = db.ideas().thoughts(i.id).first { it.text == "two" }
        ideas.setThoughtStatus(two.id, ThoughtStatus.DONE)
        val noteId = ideas.convertToNote(i.id, notes, "Verworfen")!!
        assertEquals("desc\n\n- [ ] one\n- [x] two\n\n## Verworfen\n- three", notes.get(noteId)!!.content)
        assertNotNull(ideas.get(i.id)!!.deletedAt)
    }

    @Test
    fun thoughtStatusWithUndoAndCopy() = runTest {
        val i = ideas.save(null, "App", "")
        val t = ideas.addThought(i.id, "one")!!
        ideas.addThought(i.id, "two")
        assertEquals(ThoughtStatus.OPEN, ideas.setThoughtStatus(t.id, ThoughtStatus.DONE))
        assertEquals(1, ideas.active.first().single().openThoughtCount)
        // Undo puts the previous status back.
        ideas.setThoughtStatus(t.id, ThoughtStatus.OPEN)
        assertEquals(2, ideas.active.first().single().openThoughtCount)

        assertEquals("# App\n\n- [ ] one\n- [ ] two", ideas.exportText(i.id, "Discarded"))
        // Copying leaves the idea where it is.
        assertNull(ideas.get(i.id)!!.deletedAt)
    }

    @Test
    fun resolveRecurringCreatesNextAndUndoRemovesIt() = runTest {
        val t = tasks.save(null, draft("Gym", rec = Recurrence.WEEKLY))
        val r = tasks.resolve(t.id)!!
        assertTrue(tasks.get(t.id)!!.resolved)
        assertEquals(LocalDate.parse("2026-03-17"), r.next!!.dueDate)
        assertTrue(changed.containsAll(listOf(t.id, r.next!!.id)))

        tasks.undoResolve(r)
        assertFalse(tasks.get(t.id)!!.resolved)
        assertNull(tasks.get(r.next!!.id))
    }

    @Test
    fun monthlyAnchorSurvivesShortMonths() = runTest {
        clock.instant = Instant.parse("2026-01-31T08:00:00Z")
        val t = tasks.save(null, draft("Rent", due = LocalDate.parse("2026-01-31"), rec = Recurrence.MONTHLY))
        val feb = tasks.resolve(t.id)!!.next!!
        assertEquals(LocalDate.parse("2026-02-28"), feb.dueDate)
        clock.instant = Instant.parse("2026-02-28T08:00:00Z")
        assertEquals(LocalDate.parse("2026-03-31"), tasks.resolve(feb.id)!!.next!!.dueDate)
    }

    @Test
    fun trashResolvedAndRestore() = runTest {
        val a = tasks.save(null, draft("a"))
        tasks.save(null, draft("b"))
        tasks.resolve(a.id)
        val ids = tasks.trashResolved()
        assertEquals(listOf(a.id), ids)
        assertEquals(1, tasks.active.first().size)
        tasks.restoreAll(ids)
        assertEquals(2, tasks.active.first().size)
    }

    @Test
    fun importsJustNotesExport() = runTest {
        val json = javaClass.classLoader!!.getResource("justnotes-export.json")!!.readText()
        val data = backup.parse(json)
        assertEquals(ImportData.Source.JUSTNOTES, data.source)
        backup.apply(data, ImportMode.MERGE)

        assertEquals(setOf("Groceries", ""), notes.active.first().map { it.title }.toSet())
        assertEquals(listOf("Kotlin", "Compose"), ideas.thoughts("i1").first().map { it.text })
        val rent = tasks.get("t1")!!
        assertEquals(Recurrence.MONTHLY, rent.recurrence)
        assertEquals(1, rent.anchorDay)
        assertTrue(rent.remindDayBefore)
        val old = tasks.get("t2")!!
        assertTrue(old.resolved)
        assertEquals(Instant.parse("2026-01-02T10:00:00Z"), old.completedAt)
        // An invalid date imports as "no date" rather than failing the whole file.
        assertNull(tasks.get("t3")!!.dueDate)
        assertEquals(Recurrence.NONE, tasks.get("t3")!!.recurrence)
        assertEquals(ThemeMode.DARK, settings.current().themeMode)
    }

    @Test
    fun backupRoundTripAndMergeKeepsNewer() = runTest {
        val n = notes.create("A", "old")
        val kept = ideas.addThought(ideas.save(null, "I", "").id, "t")!!
        ideas.setThoughtStatus(kept.id, ThoughtStatus.DISCARDED)
        tasks.save(null, draft("T"))
        val json = backup.export()

        clock.instant = clock.instant.plusSeconds(60)
        notes.save(n.id, "A", "newer")
        backup.apply(backup.parse(json), ImportMode.MERGE)
        assertEquals("newer", notes.get(n.id)!!.content)

        backup.apply(backup.parse(json), ImportMode.REPLACE)
        assertEquals("old", notes.get(n.id)!!.content)
        assertEquals(listOf(ThoughtStatus.DISCARDED), db.ideas().allThoughts().map { it.status })
        assertEquals(1, tasks.active.first().size)
    }

    @Test
    fun rejectsGarbage() {
        assertFailsWith<BackupException> { backup.parse("not json") }
        assertFailsWith<BackupException> { backup.parse("{\"foo\": 1}") }
    }
}
