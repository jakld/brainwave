package com.jakld.brainwave.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Search uses LIKE with an escaped pattern rather than FTS: it matches inside words
// (German compounds), and a personal notes app stays far below the size where that matters.

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY pinned DESC, updatedAt DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observe(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<NoteEntity>>

    @Query(
        """SELECT * FROM notes WHERE deletedAt IS NULL
           AND (title LIKE :pattern ESCAPE '\' OR content LIKE :pattern ESCAPE '\')
           ORDER BY updatedAt DESC""",
    )
    fun search(pattern: String): Flow<List<NoteEntity>>

    @Upsert
    suspend fun upsert(note: NoteEntity)

    @Upsert
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("UPDATE notes SET deletedAt = :at WHERE id = :id")
    suspend fun setDeleted(id: String, at: java.time.Instant?)

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeDeletedBefore(before: java.time.Instant)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface IdeaDao {
    @Query(
        """SELECT i.id, i.title, i.description, i.pinned, i.createdAt, i.updatedAt,
           (SELECT COUNT(*) FROM thoughts t WHERE t.ideaId = i.id) AS thoughtCount,
           (SELECT COUNT(*) FROM thoughts t WHERE t.ideaId = i.id AND t.status = 'OPEN') AS openThoughtCount
           FROM ideas i WHERE i.deletedAt IS NULL ORDER BY i.pinned DESC, i.updatedAt DESC""",
    )
    fun observeActive(): Flow<List<IdeaWithCount>>

    @Query("SELECT * FROM ideas WHERE id = :id")
    fun observe(id: String): Flow<IdeaEntity?>

    @Query("SELECT * FROM ideas WHERE id = :id")
    suspend fun get(id: String): IdeaEntity?

    @Query("SELECT * FROM ideas")
    suspend fun all(): List<IdeaEntity>

    @Query("SELECT * FROM ideas WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<IdeaEntity>>

    @Query(
        """SELECT * FROM ideas WHERE deletedAt IS NULL AND (
             title LIKE :pattern ESCAPE '\' OR description LIKE :pattern ESCAPE '\'
             OR id IN (SELECT ideaId FROM thoughts WHERE text LIKE :pattern ESCAPE '\')
           ) ORDER BY updatedAt DESC""",
    )
    fun search(pattern: String): Flow<List<IdeaEntity>>

    @Upsert
    suspend fun upsert(idea: IdeaEntity)

    @Upsert
    suspend fun upsertAll(ideas: List<IdeaEntity>)

    @Query("UPDATE ideas SET deletedAt = :at WHERE id = :id")
    suspend fun setDeleted(id: String, at: java.time.Instant?)

    @Query("UPDATE ideas SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE ideas SET updatedAt = :at WHERE id = :id")
    suspend fun touch(id: String, at: java.time.Instant)

    @Query("DELETE FROM ideas WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeDeletedBefore(before: java.time.Instant)

    @Query("DELETE FROM ideas WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM ideas")
    suspend fun clear()

    // Thoughts

    @Query("SELECT * FROM thoughts WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    fun observeThoughts(ideaId: String): Flow<List<ThoughtEntity>>

    @Query("SELECT * FROM thoughts WHERE ideaId = :ideaId ORDER BY createdAt ASC")
    suspend fun thoughts(ideaId: String): List<ThoughtEntity>

    @Query("SELECT * FROM thoughts")
    suspend fun allThoughts(): List<ThoughtEntity>

    @Query("SELECT * FROM thoughts WHERE id = :id")
    suspend fun getThought(id: String): ThoughtEntity?

    @Upsert
    suspend fun upsertThought(thought: ThoughtEntity)

    @Upsert
    suspend fun upsertThoughts(thoughts: List<ThoughtEntity>)

    @Query("UPDATE thoughts SET status = :status, statusChangedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun setThoughtStatus(id: String, status: com.jakld.brainwave.domain.ThoughtStatus, at: java.time.Instant)

    @Query("DELETE FROM thoughts WHERE id = :id")
    suspend fun deleteThought(id: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND resolved = 0")
    suspend fun open(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observe(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: String): TaskEntity?

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrash(): Flow<List<TaskEntity>>

    @Query(
        """SELECT * FROM tasks WHERE deletedAt IS NULL
           AND (title LIKE :pattern ESCAPE '\' OR details LIKE :pattern ESCAPE '\')
           ORDER BY resolved ASC, dueDate IS NULL, dueDate ASC""",
    )
    fun search(pattern: String): Flow<List<TaskEntity>>

    @Upsert
    suspend fun upsert(task: TaskEntity)

    @Upsert
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("UPDATE tasks SET deletedAt = :at WHERE id = :id")
    suspend fun setDeleted(id: String, at: java.time.Instant?)

    @Query("SELECT id FROM tasks WHERE deletedAt IS NULL AND resolved = 1")
    suspend fun resolvedIds(): List<String>

    @Query("UPDATE tasks SET deletedAt = :at WHERE deletedAt IS NULL AND resolved = 1")
    suspend fun deleteResolved(at: java.time.Instant)

    @Query("UPDATE tasks SET deletedAt = NULL WHERE id IN (:ids)")
    suspend fun restore(ids: List<String>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeDeletedBefore(before: java.time.Instant)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM tasks")
    suspend fun clear()
}
