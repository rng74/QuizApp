package kz.yers.quiz.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kz.yers.quiz.data.local.entity.AnimeCardEntity

@Dao
interface AnimeCardDao {
    @Query("SELECT * FROM anime_card")
    fun observeAll(): Flow<List<AnimeCardEntity>>

    @Query("SELECT * FROM anime_card")
    suspend fun all(): List<AnimeCardEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(entity: AnimeCardEntity)

    @Query("UPDATE anime_card SET correctCount = correctCount + 1, updatedAt = :now WHERE title = :title")
    suspend fun increment(
        title: String,
        now: Long,
    )

    /** One more right answer on [title]; the first one creates its card. */
    @Transaction
    suspend fun addGuess(
        title: String,
        now: Long = System.currentTimeMillis(),
    ) {
        insertIfNew(AnimeCardEntity(title, 0, now))
        increment(title, now)
    }
}
