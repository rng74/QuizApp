package kz.yers.quiz.repo

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kz.yers.quiz.HIGH_SCORE
import kz.yers.quiz.data.local.dao.AnimeCardDao
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.AnimeInfo
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.QuizQuestion
import kz.yers.quiz.model.Rarity
import kz.yers.quiz.model.nearestFirst

class AnimeRepository(
    private val context: Context,
    private val gson: Gson,
    private val sharedPreferences: SharedPreferences,
    private val cardDao: AnimeCardDao,
) {
    @Volatile private var picker: QuestionPicker? = null
    private val loadMutex = Mutex()

    /** Titles asked lately, oldest first: short runs in a row must not repeat the same hits. */
    private val recentTitles = LinkedHashSet<String>()

    /**
     * Parses `info.json` (~4.7 MB, ~15k entries) ahead of the first quiz. Called at app start so
     * the parse overlaps the home screen instead of blocking "Загрузка…". Safe to race with a
     * quiz start: the second caller waits on the same load instead of parsing again.
     */
    suspend fun preload() {
        ensureLoaded()
    }

    /** Questions for a solo run; see [QuestionPicker.solo] for how [mode] sets the difficulty. */
    suspend fun getSoloQuestions(
        mode: GameMode,
        count: Int,
    ): List<QuizQuestion> =
        ensureLoaded().solo(
            mode = mode,
            count = count,
            recent = synchronized(recentTitles) { recentTitles.toSet() },
            // Without the cards the run is still playable.
            wanted = runCatching { cards() }.getOrDefault(emptyList()).nearestFirst().map { it.title },
        )

    fun observeCards(): Flow<List<AnimeCard>> =
        cardDao.observeAll().map { rows ->
            val picker = ensureLoaded()
            rows.mapNotNull { picker.card(it.title, it.correctCount, it.updatedAt) }
        }

    suspend fun cards(): List<AnimeCard> {
        val picker = ensureLoaded()
        return cardDao.all().mapNotNull { picker.card(it.title, it.correctCount, it.updatedAt) }
    }

    /** The card of a title just recognised for the [correctCount]-th time. */
    fun cardOf(
        title: String,
        correctCount: Int,
    ): AnimeCard? = picker?.card(title, correctCount, System.currentTimeMillis())

    suspend fun addGuess(title: String) = cardDao.addGuess(title)

    suspend fun titlesByRarity(): Map<Rarity, Int> = ensureLoaded().titlesByRarity()

    /** [title] was just asked: the next solo runs leave it out for a while. */
    fun markAsked(title: String) {
        synchronized(recentTitles) {
            recentTitles.remove(title)
            recentTitles.add(title)
            if (recentTitles.size > RECENT_TITLES) recentTitles.remove(recentTitles.first())
        }
    }

    /**
     * Deterministic [DAILY_TRACKS]-track set for the Daily Challenge, identical on every device
     * (no server needed); the Firestore daily-stats model assumes one shared set per day.
     *
     * Caveat: the epochDay→track map is stable only while `info.json` and the picker are
     * unchanged. Clients on different app versions can see different daily tracks for one day.
     */
    suspend fun getDailyQuestions(epochDay: Long): List<QuizQuestion> {
        val picker = ensureLoaded()
        return picker.daily(epochDay).map { picker.question(it) }
    }

    /**
     * Deterministic track set for an async duel: the same [seed] gives the same questions and the
     * same option order on every device, so two players answer the same quiz without uploading it.
     */
    suspend fun getDuelQuestions(
        seed: Long,
        count: Int,
    ): List<QuizQuestion> = ensureLoaded().duel(seed, count)

    private suspend fun ensureLoaded(): QuestionPicker =
        picker ?: loadMutex.withLock {
            picker ?: withContext(Dispatchers.IO) {
                // Stream straight from the asset: reading the whole file into a String first
                // doubled peak memory and added an extra full pass over the catalog.
                val listType = object : TypeToken<List<AnimeInfo>>() {}.type
                val list: List<AnimeInfo> =
                    context.assets.open("info.json").bufferedReader().use { reader ->
                        gson.fromJson(reader, listType)
                    }
                QuestionPicker(list)
            }.also { picker = it }
        }

    fun setHighScore(score: Int) {
        val highScore = getHighScore()
        if (score > highScore) {
            sharedPreferences.edit {
                putInt(HIGH_SCORE, score)
            }
        }
    }

    fun getHighScore(): Int {
        return sharedPreferences.getInt(HIGH_SCORE, 0)
    }

    fun clearHighScore() {
        sharedPreferences.edit { remove(HIGH_SCORE) }
    }

    private companion object {
        const val RECENT_TITLES = 40
    }
}
