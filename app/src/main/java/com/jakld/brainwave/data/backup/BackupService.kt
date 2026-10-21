package com.jakld.brainwave.data.backup

import androidx.room.withTransaction
import com.jakld.brainwave.data.db.BrainwaveDatabase
import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.NoteEntity
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.data.db.ThoughtEntity
import com.jakld.brainwave.data.settings.SettingsRepository
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.ThoughtStatus
import com.jakld.brainwave.domain.newId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// Brainwave's own backup format. Every field has a default, so older or hand-edited files still load.

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: String = "",
    val notes: List<NoteDto> = emptyList(),
    val ideas: List<IdeaDto> = emptyList(),
    val thoughts: List<ThoughtDto> = emptyList(),
    val tasks: List<TaskDto> = emptyList(),
    val settings: SettingsDto? = null,
) {
    companion object {
        const val FORMAT = "brainwave"
    }
}

@Serializable
data class NoteDto(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val pinned: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val deletedAt: String? = null,
)

@Serializable
data class IdeaDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val pinned: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val deletedAt: String? = null,
    /** Only in JustNotes files, where thoughts are nested in their idea. */
    val thoughts: List<ThoughtDto> = emptyList(),
)

@Serializable
data class ThoughtDto(
    val id: String = "",
    val ideaId: String = "",
    val text: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    /** "open" | "done" | "discarded"; missing in JustNotes and Brainwave 1.0 backups. */
    val status: String = "open",
    val statusChangedAt: String? = null,
)

@Serializable
data class TaskDto(
    val id: String = "",
    val title: String = "",
    val details: String = "",
    val dueDate: String? = null,
    val dueTime: String? = null,
    val recurrence: String = "none",
    val anchorDay: Int? = null,
    val reminderEnabled: Boolean = true,
    val reminderTime: String? = null,
    val remindDayBefore: Boolean = false,
    val resolved: Boolean = false,
    val completedAt: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val deletedAt: String? = null,
)

@Serializable
data class SettingsDto(
    /** "system" | "light" | "dark" — the same values in JustNotes. */
    val themeMode: String? = null,
    val reminderTime: String? = null,
    val remindByDefault: Boolean? = null,
    val remindDayBeforeByDefault: Boolean? = null,
    val followUpHours: Int? = null,
)

/** What a file contains, ready to be applied. */
data class ImportData(
    val source: Source,
    val notes: List<NoteEntity>,
    val ideas: List<IdeaEntity>,
    val thoughts: List<ThoughtEntity>,
    val tasks: List<TaskEntity>,
    val settings: SettingsDto?,
) {
    enum class Source { BRAINWAVE, JUSTNOTES }

    val isEmpty get() = notes.isEmpty() && ideas.isEmpty() && tasks.isEmpty()
}

enum class ImportMode {
    /** Keep existing data; for the same id the newer `updatedAt` wins. */
    MERGE,

    /** Delete everything first. */
    REPLACE,
}

class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

class BackupService(
    private val db: BrainwaveDatabase,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun export(): String {
        val s = settings.current()
        val file = BackupFile(
            exportedAt = clock.now().toString(),
            notes = db.notes().all().map { NoteDto(it.id, it.title, it.content, it.pinned, it.createdAt.str, it.updatedAt.str, it.deletedAt?.str) },
            ideas = db.ideas().all().map { IdeaDto(it.id, it.title, it.description, it.pinned, it.createdAt.str, it.updatedAt.str, it.deletedAt?.str) },
            thoughts = db.ideas().allThoughts().map {
                ThoughtDto(it.id, it.ideaId, it.text, it.createdAt.str, it.updatedAt.str, it.status.name.lowercase(), it.statusChangedAt?.str)
            },
            tasks = db.tasks().all().map {
                TaskDto(
                    id = it.id, title = it.title, details = it.details,
                    dueDate = it.dueDate?.toString(), dueTime = it.dueTime?.toString(),
                    recurrence = it.recurrence.name.lowercase(), anchorDay = it.anchorDay,
                    reminderEnabled = it.reminderEnabled, reminderTime = it.reminderTime?.toString(), remindDayBefore = it.remindDayBefore,
                    resolved = it.resolved, completedAt = it.completedAt?.str,
                    createdAt = it.createdAt.str, updatedAt = it.updatedAt.str, deletedAt = it.deletedAt?.str,
                )
            },
            settings = SettingsDto(
                themeMode = s.themeMode.name.lowercase(),
                reminderTime = s.reminderTime.toString(),
                remindByDefault = s.remindByDefault,
                remindDayBeforeByDefault = s.remindDayBeforeByDefault,
                followUpHours = s.followUpHours,
            ),
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    /** Reads a Brainwave backup or a JustNotes export. Never touches the database. */
    fun parse(text: String): ImportData {
        val root = try {
            json.parseToJsonElement(text.trim()).jsonObject
        } catch (e: Exception) {
            throw BackupException("Not a JSON object", e)
        }
        val isBrainwave = root["format"]?.jsonPrimitive?.contentOrNull == BackupFile.FORMAT
        if (!isBrainwave && listOf("notes", "ideas", "tasks").none { it in root }) throw BackupException("No notes, ideas or tasks found")
        val file = try {
            json.decodeFromJsonElement(BackupFile.serializer(), JsonObject(root))
        } catch (e: Exception) {
            throw BackupException("Unreadable backup", e)
        }
        return if (isBrainwave) fromBrainwave(file) else fromJustNotes(file)
    }

    private fun fromBrainwave(f: BackupFile): ImportData {
        val now = clock.now()
        val ideas = f.ideas.filter { it.id.isNotBlank() }.map {
            IdeaEntity(it.id, it.title, it.description, it.pinned, instant(it.createdAt, now), instant(it.updatedAt, now), it.deletedAt?.let { d -> instant(d, now) })
        }
        val ideaIds = ideas.map { it.id }.toSet()
        return ImportData(
            source = ImportData.Source.BRAINWAVE,
            notes = f.notes.filter { it.id.isNotBlank() }.map {
                NoteEntity(it.id, it.title, it.content, it.pinned, instant(it.createdAt, now), instant(it.updatedAt, now), it.deletedAt?.let { d -> instant(d, now) })
            },
            ideas = ideas,
            thoughts = f.thoughts.filter { it.id.isNotBlank() && it.ideaId in ideaIds }.map { thought(it, it.ideaId, now, withStatus = true) },
            tasks = f.tasks.filter { it.id.isNotBlank() }.map { task(it, now, legacy = false) },
            settings = f.settings,
        )
    }

    /**
     * JustNotes (the Expo app) stored `{ notes, ideas: [{…, thoughts: […]}], tasks, settings }`.
     * Its reminders started the day before the due date, so imported open tasks keep a day-before reminder.
     */
    private fun fromJustNotes(f: BackupFile): ImportData {
        val now = clock.now()
        val ideas = f.ideas.map { it.copy(id = it.id.ifBlank { newId() }) }
        return ImportData(
            source = ImportData.Source.JUSTNOTES,
            notes = f.notes.map { NoteEntity(it.id.ifBlank { newId() }, it.title, it.content, false, instant(it.createdAt, now), instant(it.updatedAt, now)) },
            ideas = ideas.map { IdeaEntity(it.id, it.title, it.description, false, instant(it.createdAt, now), instant(it.updatedAt, now)) },
            thoughts = ideas.flatMap { idea -> idea.thoughts.map { thought(it.copy(id = it.id.ifBlank { newId() }), idea.id, now) } },
            tasks = f.tasks.map { task(it.copy(id = it.id.ifBlank { newId() }), now, legacy = true) },
            settings = f.settings?.let { SettingsDto(themeMode = it.themeMode) },
        )
    }

    private fun thought(t: ThoughtDto, ideaId: String, now: Instant, withStatus: Boolean = false) = ThoughtEntity(
        id = t.id,
        ideaId = ideaId,
        text = t.text,
        createdAt = instant(t.createdAt, now),
        updatedAt = instant(t.updatedAt, now),
        status = if (withStatus) ThoughtStatus.entries.firstOrNull { it.name.equals(t.status, ignoreCase = true) } ?: ThoughtStatus.OPEN else ThoughtStatus.OPEN,
        statusChangedAt = if (withStatus) t.statusChangedAt?.let { instant(it, now) } else null,
    )

    private fun task(t: TaskDto, now: Instant, legacy: Boolean): TaskEntity {
        val due = t.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val rec = Recurrence.entries.firstOrNull { it.name.equals(t.recurrence, ignoreCase = true) } ?: Recurrence.NONE
        return TaskEntity(
            id = t.id,
            title = t.title,
            details = t.details,
            dueDate = due,
            dueTime = t.dueTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
            recurrence = if (due == null) Recurrence.NONE else rec,
            anchorDay = t.anchorDay ?: if (rec == Recurrence.MONTHLY) due?.dayOfMonth else null,
            reminderEnabled = t.reminderEnabled,
            reminderTime = t.reminderTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() },
            remindDayBefore = if (legacy) true else t.remindDayBefore,
            resolved = t.resolved,
            completedAt = t.completedAt?.let { instant(it, now) } ?: if (t.resolved) instant(t.updatedAt, now) else null,
            createdAt = instant(t.createdAt, now),
            updatedAt = instant(t.updatedAt, now),
            deletedAt = t.deletedAt?.let { instant(it, now) },
        )
    }

    suspend fun apply(data: ImportData, mode: ImportMode) {
        db.withTransaction {
            val notes = db.notes()
            val ideas = db.ideas()
            val tasks = db.tasks()
            if (mode == ImportMode.REPLACE) {
                notes.clear()
                ideas.clear() // cascades to thoughts
                tasks.clear()
                notes.upsertAll(data.notes)
                ideas.upsertAll(data.ideas)
                ideas.upsertThoughts(data.thoughts)
                tasks.upsertAll(data.tasks)
            } else {
                notes.upsertAll(data.notes.filter { n -> notes.get(n.id)?.let { !it.updatedAt.isAfter(n.updatedAt) } ?: true })
                val newerIdeas = data.ideas.filter { i -> ideas.get(i.id)?.let { !it.updatedAt.isAfter(i.updatedAt) } ?: true }
                ideas.upsertAll(newerIdeas)
                val existingIdeaIds = data.ideas.map { it.id }.toSet()
                ideas.upsertThoughts(
                    data.thoughts.filter { t -> t.ideaId in existingIdeaIds && (ideas.getThought(t.id)?.let { !it.updatedAt.isAfter(t.updatedAt) } ?: true) },
                )
                tasks.upsertAll(data.tasks.filter { t -> tasks.get(t.id)?.let { !it.updatedAt.isAfter(t.updatedAt) } ?: true })
            }
        }
        data.settings?.let { s ->
            val cur = settings.current()
            settings.replace(
                cur.copy(
                    themeMode = s.themeMode?.let { v -> ThemeMode.entries.firstOrNull { it.name.equals(v, ignoreCase = true) } } ?: cur.themeMode,
                    reminderTime = s.reminderTime?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: cur.reminderTime,
                    remindByDefault = s.remindByDefault ?: cur.remindByDefault,
                    remindDayBeforeByDefault = s.remindDayBeforeByDefault ?: cur.remindDayBeforeByDefault,
                    followUpHours = s.followUpHours ?: cur.followUpHours,
                ),
            )
        }
    }

    private val Instant.str get() = toString()

    private fun instant(s: String, fallback: Instant): Instant = runCatching { Instant.parse(s) }.getOrDefault(fallback)
}
