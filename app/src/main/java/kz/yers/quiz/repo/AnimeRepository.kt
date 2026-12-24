package kz.yers.quiz.repo

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kz.yers.quiz.HIGH_SCORE
import kz.yers.quiz.model.AnimeInfo
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.QuizQuestion

class AnimeRepository(
    private val context: Context,
    private val gson: Gson,
    private val sharedPreferences: SharedPreferences,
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
    ): List<QuizQuestion> = ensureLoaded().solo(mode, count, recent = synchronized(recentTitles) { recentTitles.toSet() })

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
