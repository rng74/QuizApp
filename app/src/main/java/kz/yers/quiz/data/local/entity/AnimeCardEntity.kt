package kz.yers.quiz.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The key is `title_ru` of the catalog: renaming a title there loses the player's card. */
@Entity(tableName = "anime_card")
data class AnimeCardEntity(
    @PrimaryKey
    val title: String,
    val correctCount: Int,
    val updatedAt: Long,
)
