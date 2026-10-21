package com.jakld.brainwave.data.repo

import androidx.room.withTransaction
import com.jakld.brainwave.data.db.BrainwaveDatabase
import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.NoteEntity
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.data.db.ThoughtEntity
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.domain.IdeaExport
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.Recurrences
import com.jakld.brainwave.domain.ThoughtStatus
import com.jakld.brainwave.domain.likePattern
import com.jakld.brainwave.domain.newId
import java.time.Duration

/** Called after task changes, so reminders and the widget follow. */
interface TaskObserver {
    suspend fun onTasksChanged(ids: Collection<String>)
}

class NotesRepository(private val db: BrainwaveDatabase, private val clock: Clock) {
    private val dao = db.notes()

    val active = dao.observeActive()
    val trash = dao.observeTrash()

    fun observe(id: String) = dao.observe(id)
    fun search(query: String) = dao.search(likePattern(query))
    suspend fun get(id: String) = dao.get(id)

    /** Creates or updates; returns the saved note. Text is kept as typed (trailing whitespace trimmed). */
    suspend fun save(id: String?, title: String, content: String): NoteEntity {
        val now = clock.now()
        val existing = id?.let { dao.get(it) }
        val note = existing?.copy(title = title.trim(), content = content.trimEnd(), updatedAt = now)
            ?: NoteEntity(id = id ?: newId(), title = title.trim(), content = content.trimEnd(), createdAt = now, updatedAt = now)
        dao.upsert(note)
        return note
    }

    suspend fun create(title: String, content: String) = save(null, title, content)

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)
    suspend fun trash(id: String) = dao.setDeleted(id, clock.now())
    suspend fun restore(id: String) = dao.setDeleted(id, null)
    suspend fun deleteForever(id: String) = dao.delete(id)

    suspend fun duplicate(id: String): NoteEntity? {
        val n = dao.get(id) ?: return null
        val now = clock.now()
        return n.copy(id = newId(), pinned = false, createdAt = now, updatedAt = now).also { dao.upsert(it) }
    }

    suspend fun toggleCheck(id: String, line: Int) {
        val n = dao.get(id) ?: return
        dao.upsert(n.copy(content = Markdown.toggleCheck(n.content, line), updatedAt = clock.now()))
    }
}

class IdeasRepository(private val db: BrainwaveDatabase, private val clock: Clock) {
    private val dao = db.ideas()

    val active = dao.observeActive()
    val trash = dao.observeTrash()

    fun observe(id: String) = dao.observe(id)
    fun thoughts(ideaId: String) = dao.observeThoughts(ideaId)
    fun search(query: String) = dao.search(likePattern(query))
    suspend fun get(id: String) = dao.get(id)

    suspend fun save(id: String?, title: String, description: String): IdeaEntity {
        val now = clock.now()
        val idea = id?.let { dao.get(it) }?.copy(title = title.trim(), description = description.trim(), updatedAt = now)
            ?: IdeaEntity(id = id ?: newId(), title = title.trim(), description = description.trim(), createdAt = now, updatedAt = now)
        dao.upsert(idea)
        return idea
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setPinned(id, pinned)
    suspend fun trash(id: String) = dao.setDeleted(id, clock.now())
    suspend fun restore(id: String) = dao.setDeleted(id, null)
    suspend fun deleteForever(id: String) = dao.delete(id)

    suspend fun addThought(ideaId: String, text: String): ThoughtEntity? {
        val t = text.trim().takeIf { it.isNotEmpty() } ?: return null
        val now = clock.now()
        val thought = ThoughtEntity(id = newId(), ideaId = ideaId, text = t, createdAt = now, updatedAt = now)
        db.withTransaction {
            dao.upsertThought(thought)
            dao.touch(ideaId, now)
        }
        return thought
    }

    suspend fun editThought(id: String, text: String) {
        val t = dao.getThought(id) ?: return
        val now = clock.now()
        db.withTransaction {
            dao.upsertThought(t.copy(text = text.trim(), updatedAt = now))
            dao.touch(t.ideaId, now)
        }
    }

    /** Deletes a thought and returns it, for undo via [restoreThought]. */
    suspend fun deleteThought(id: String): ThoughtEntity? = dao.getThought(id)?.also { dao.deleteThought(id) }

    suspend fun restoreThought(t: ThoughtEntity) = dao.upsertThought(t)

    /** Sets a thought's status; returns the previous one for undo. */
    suspend fun setThoughtStatus(id: String, status: ThoughtStatus): ThoughtStatus? {
        val t = dao.getThought(id) ?: return null
        val now = clock.now()
        db.withTransaction {
            dao.setThoughtStatus(id, status, now)
            dao.touch(t.ideaId, now)
        }
        return t.status
    }

    /** The idea with its thoughts as Markdown, headed by its title (for copying, e.g. into an AI chat). */
    suspend fun exportText(ideaId: String, discardedHeading: String): String? {
        val idea = dao.get(ideaId) ?: return null
        return IdeaExport.markdown(idea, dao.thoughts(ideaId), discardedHeading, withTitle = true)
    }

    /** Idea and thoughts as one Markdown note; the idea goes to the trash. Returns the note id. */
    suspend fun convertToNote(ideaId: String, notes: NotesRepository, discardedHeading: String): String? {
        val idea = dao.get(ideaId) ?: return null
        val body = IdeaExport.markdown(idea, dao.thoughts(ideaId), discardedHeading, withTitle = false)
        val note = db.withTransaction {
            val n = notes.create(idea.title, body)
            dao.setDeleted(ideaId, clock.now())
            n
        }
        return note.id
    }
}

data class TaskDraft(
    val title: String,
    val details: String,
    val dueDate: java.time.LocalDate?,
    val dueTime: java.time.LocalTime?,
    val recurrence: Recurrence,
    val reminderEnabled: Boolean,
    val reminderTime: java.time.LocalTime?,
    val remindDayBefore: Boolean,
)

class TasksRepository(
    private val db: BrainwaveDatabase,
    private val clock: Clock,
    private val observer: () -> TaskObserver?,
) {
    private val dao = db.tasks()

    val active = dao.observeActive()
    val trash = dao.observeTrash()

    fun observe(id: String) = dao.observe(id)
    fun search(query: String) = dao.search(likePattern(query))
    suspend fun get(id: String) = dao.get(id)
    suspend fun open() = dao.open()

    private suspend fun changed(vararg ids: String) {
        observer()?.onTasksChanged(ids.toList())
    }

    suspend fun save(id: String?, d: TaskDraft): TaskEntity {
        val now = clock.now()
        val existing = id?.let { dao.get(it) }
        val anchor = if (d.recurrence == Recurrence.MONTHLY) d.dueDate?.dayOfMonth else null
        val task = (existing ?: TaskEntity(id = id ?: newId(), title = "", details = "", createdAt = now, updatedAt = now)).copy(
            title = d.title.trim(),
            details = d.details.trim(),
            dueDate = d.dueDate,
            dueTime = d.dueTime,
            recurrence = if (d.dueDate == null) Recurrence.NONE else d.recurrence,
            // A changed due date re-anchors a monthly task.
            anchorDay = existing?.takeIf { it.dueDate == d.dueDate && d.recurrence == Recurrence.MONTHLY }?.anchorDay ?: anchor,
            reminderEnabled = d.reminderEnabled,
            reminderTime = d.reminderTime,
            remindDayBefore = d.remindDayBefore,
            snoozedUntil = existing?.snoozedUntil?.takeIf { existing.dueDate == d.dueDate },
            updatedAt = now,
        )
        dao.upsert(task)
        changed(task.id)
        return task
    }

    /** Result of resolving: the follow-up occurrence of a recurring task, if one was created. */
    data class Resolved(val task: TaskEntity, val next: TaskEntity?)

    suspend fun resolve(id: String): Resolved? {
        val t = dao.get(id) ?: return null
        if (t.resolved) return Resolved(t, null)
        val now = clock.now()
        val done = t.copy(resolved = true, completedAt = now, snoozedUntil = null, updatedAt = now)
        val nextDue = t.dueDate?.let { Recurrences.next(it, t.recurrence, clock.today(), t.anchorDay) }
        val next = nextDue?.let {
            t.copy(id = newId(), dueDate = it, resolved = false, completedAt = null, snoozedUntil = null, createdAt = now, updatedAt = now)
        }
        db.withTransaction {
            dao.upsert(done)
            next?.let { dao.upsert(it) }
        }
        changed(*listOfNotNull(done.id, next?.id).toTypedArray())
        return Resolved(done, next)
    }

    /** Undo for [resolve]: reopens the task and removes the occurrence it created. */
    suspend fun undoResolve(r: Resolved) {
        db.withTransaction {
            r.next?.let { dao.delete(it.id) }
            dao.get(r.task.id)?.let { dao.upsert(it.copy(resolved = false, completedAt = null, updatedAt = clock.now())) }
        }
        changed(*listOfNotNull(r.task.id, r.next?.id).toTypedArray())
    }

    suspend fun reopen(id: String) {
        val t = dao.get(id) ?: return
        dao.upsert(t.copy(resolved = false, completedAt = null, updatedAt = clock.now()))
        changed(id)
    }

    suspend fun snooze(id: String, duration: Duration) {
        val t = dao.get(id) ?: return
        dao.upsert(t.copy(snoozedUntil = clock.now().plus(duration)))
        changed(id)
    }

    suspend fun trash(id: String) {
        dao.setDeleted(id, clock.now())
        changed(id)
    }

    suspend fun restore(id: String) {
        dao.setDeleted(id, null)
        changed(id)
    }

    suspend fun deleteForever(id: String) {
        dao.delete(id)
        changed(id)
    }

    /** Moves every resolved task to the trash; returns their ids for undo. */
    suspend fun trashResolved(): List<String> {
        val ids = db.withTransaction {
            dao.resolvedIds().also { dao.deleteResolved(clock.now()) }
        }
        changed(*ids.toTypedArray())
        return ids
    }

    suspend fun restoreAll(ids: List<String>) {
        dao.restore(ids)
        changed(*ids.toTypedArray())
    }
}

class TrashRepository(private val db: BrainwaveDatabase, private val clock: Clock) {
    /** Items stay in the trash this long. */
    val retention: Duration = Duration.ofDays(30)

    suspend fun purgeExpired() {
        val before = clock.now().minus(retention)
        db.withTransaction {
            db.notes().purgeDeletedBefore(before)
            db.ideas().purgeDeletedBefore(before)
            db.tasks().purgeDeletedBefore(before)
        }
    }

    suspend fun empty() {
        db.withTransaction {
            db.notes().emptyTrash()
            db.ideas().emptyTrash()
            db.tasks().emptyTrash()
        }
    }
}
