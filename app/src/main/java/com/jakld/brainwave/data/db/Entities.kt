package com.jakld.brainwave.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.ThoughtStatus
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@Entity(tableName = "notes", indices = [Index("deletedAt")])
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    /** Light Markdown: headings, lists, `- [ ]` checklists, **bold**, _italic_. */
    val content: String,
    val pinned: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Set while the note is in the trash. */
    val deletedAt: Instant? = null,
)

@Entity(tableName = "ideas", indices = [Index("deletedAt")])
data class IdeaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val pinned: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

@Entity(
    tableName = "thoughts",
    foreignKeys = [ForeignKey(entity = IdeaEntity::class, parentColumns = ["id"], childColumns = ["ideaId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("ideaId")],
)
data class ThoughtEntity(
    @PrimaryKey val id: String,
    val ideaId: String,
    val text: String,
    val createdAt: Instant,
    val updatedAt: Instant,
    @ColumnInfo(defaultValue = "OPEN") val status: ThoughtStatus = ThoughtStatus.OPEN,
    val statusChangedAt: Instant? = null,
)

@Entity(tableName = "tasks", indices = [Index("deletedAt"), Index("resolved")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val details: String,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val recurrence: Recurrence = Recurrence.NONE,
    /** Day of month a monthly task was first due on, so the 31st survives shorter months. */
    val anchorDay: Int? = null,
    val reminderEnabled: Boolean = true,
    /** Null: the due time, or else the default reminder time from the settings. */
    val reminderTime: LocalTime? = null,
    val remindDayBefore: Boolean = false,
    /** A one-off extra reminder set from the notification's "Later" action. */
    val snoozedUntil: Instant? = null,
    val resolved: Boolean = false,
    val completedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val deletedAt: Instant? = null,
)

/** An idea with its thought count, for the list. */
data class IdeaWithCount(
    val id: String,
    val title: String,
    val description: String,
    val pinned: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val thoughtCount: Int,
    val openThoughtCount: Int,
)
