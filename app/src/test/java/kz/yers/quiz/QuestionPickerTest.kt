package kz.yers.quiz

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kz.yers.quiz.model.AnimeInfo
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.Rarity
import kz.yers.quiz.repo.DAILY_TRACKS
import kz.yers.quiz.repo.QuestionPicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** Runs against the real catalog: the difficulty of a mode depends on the data as much as on the code. */
class QuestionPickerTest {
    private companion object {
        val catalog: List<AnimeInfo> by lazy {
            val type = object : TypeToken<List<AnimeInfo>>() {}.type
            File("src/main/assets/info.json").bufferedReader().use { Gson().fromJson(it, type) }
        }
        val picker by lazy { QuestionPicker(catalog) }
        val rank: Map<String, Int> by lazy {
            catalog
                .groupBy { it.titleRu }
                .entries
                .sortedByDescending { title -> title.value.maxOf { it.popularity } }
                .withIndex()
                .associate { (i, title) -> title.key to i }
        }
    }

    private fun solo(
        mode: GameMode,
        seed: Int = 1,
        recent: Set<String> = emptySet(),
    ) = picker.solo(mode, 35, recent, Random(seed))

    private fun rankOf(title: String) = rank.getValue(title)

    @Test
    fun famousTitlesAreInTheEasyMode() {
        val seen = (0 until 60).flatMap { seed -> solo(GameMode.EASY, seed).map { it.correctAnswer.titleRu } }.toSet()
        // All of these were left out while the modes went by score.
        listOf("Тетрадь Смерти", "Наруто", "Мастера меча онлайн", "Токийский гуль", "Блич").forEach {
            assertTrue("$it never comes up", it in seen)
        }
        assertTrue("Сёва-Гэнроку: Двойное самоубийство по ракуго" !in seen)
    }

    @Test
    fun noTitleLostItsLeadingNumber() {
        // "91 день" was once stored as "день".
        assertEquals(emptyList<String>(), catalog.map { it.titleRu }.filter { it.first().isLowerCase() }.distinct())
    }

    @Test
    fun modesGetHarderInOrder() {
        fun averageRank(mode: GameMode) =
            (0 until 20).flatMap { seed -> solo(mode, seed).map { rankOf(it.correctAnswer.titleRu) } }.average()
        val easy = averageRank(GameMode.EASY)
        val normal = averageRank(GameMode.NORMAL)
        val rare = averageRank(GameMode.SHIT)
        assertTrue("$easy $normal $rare", easy * 2 < normal && normal * 2 < rare)
    }

    @Test
    fun aRunStartsWithHitsAndGetsHarder() {
        for (mode in listOf(GameMode.EASY, GameMode.NORMAL)) {
            val runs = (0 until 40).map { seed -> solo(mode, seed).map { rankOf(it.correctAnswer.titleRu) } }
            val start = runs.flatMap { it.take(5) }.average()
            val end = runs.flatMap { it.takeLast(10) }.average()
            assertTrue("$mode: $start then $end", start * 1.5 < end)
        }
    }

    @Test
    fun everyQuestionIsWellFormed() {
        for (mode in GameMode.entries) {
            for (seed in 0 until 20) {
                val run = solo(mode, seed)
                assertEquals(35, run.size)
                assertEquals("$mode repeats a title", 35, run.map { it.correctAnswer.titleRu }.toSet().size)
                run.forEach {
                    assertEquals(4, it.options.toSet().size)
                    assertTrue(it.correctAnswer.titleRu in it.options)
                }
            }
        }
    }

    @Test
    fun wrongOptionsAreAsWellKnownAsTheRightOne() {
        for (mode in GameMode.entries) {
            solo(mode).forEach { question ->
                val right = rankOf(question.correctAnswer.titleRu)
                question.options.forEach {
                    assertTrue("$right against ${rankOf(it)}: $it", kotlin.math.abs(rankOf(it) - right) <= 200)
                }
            }
        }
    }

    @Test
    fun seasonsOfOneSeriesAreNeverRivals() {
        val naruto = catalog.first { it.titleOrig == "Naruto" }
        repeat(300) {
            assertTrue("Наруто: Ураганные Хроники" !in picker.question(naruto, Random(it)).options)
        }
    }

    @Test
    fun recentTitlesAreLeftOut() {
        val first = solo(GameMode.EASY, 1).take(10).map { it.correctAnswer.titleRu }.toSet()
        val second = solo(GameMode.EASY, 1, recent = first).map { it.correctAnswer.titleRu }
        assertTrue(second.none { it in first })
        // A pool that is all recent still gives a full run.
        assertEquals(35, solo(GameMode.EASY, 1, recent = rank.keys).size)
    }

    @Test
    fun everyThirdQuestionBringsBackAWantedTitle() {
        val normal = rank.keys.toList().subList(200, 300).filter { title -> catalog.any { it.titleRu == title && it.albumName.endsWith("OP") } }
        val wanted = listOf("Наруто", "Блич") + normal.take(2) + "нет в каталоге"
        for (seed in 0 until 20) {
            val run = picker.solo(GameMode.EASY, 35, recent = wanted.toSet(), Random(seed), wanted).map { it.correctAnswer.titleRu }
            assertEquals(35, run.toSet().size)
            assertEquals(wanted.take(4), listOf(run[1], run[4], run[7], run[10]))
        }
        // The hard mode takes only what belongs to it.
        val hard = picker.solo(GameMode.SHIT, 35, wanted = wanted, random = Random(1)).map { it.correctAnswer.titleRu }
        assertTrue(hard.none { it in wanted })
    }

    @Test
    fun cardsKnowTheirRarity() {
        assertEquals(Rarity.COMMON, picker.card("Наруто", 1, 0L)?.rarity)
        assertEquals(null, picker.card("нет в каталоге", 1, 0L))
        assertEquals(rank.size, picker.titlesByRarity().values.sum())
    }

    @Test
    fun aDuelIsTheSameOnBothPhones() {
        val other = QuestionPicker(catalog)
        for (seed in listOf(0L, 7L, -5L, Long.MAX_VALUE)) {
            val mine = picker.duel(seed, 10)
            assertEquals(10, mine.size)
            assertEquals(mine, other.duel(seed, 10))
        }
    }

    @Test
    fun dailyIsTheSameEverywhereAndNeverRepeatsWithin90Days() {
        val other = QuestionPicker(catalog)
        val days = (20_400L until 20_400L + 90 + 120).associateWith { picker.daily(it).map(AnimeInfo::titleRu) }
        days.forEach { (day, titles) ->
            assertEquals(DAILY_TRACKS, titles.size)
            if (day % 10 == 0L) assertEquals(titles, other.daily(day).map { it.titleRu })
        }
        for (start in 20_400L until 20_400L + 120) {
            val window = (start until start + 90).flatMap { days.getValue(it) }
            assertEquals("window from day $start", 90 * DAILY_TRACKS, window.toSet().size)
        }
    }

    @Test
    fun anEmptyCatalogGivesNoQuestions() {
        val empty = QuestionPicker(emptyList())
        assertTrue(empty.daily(0L).isEmpty())
        assertTrue(empty.duel(1L, 10).isEmpty())
        GameMode.entries.forEach { assertTrue(empty.solo(it, 35).isEmpty()) }
    }
}
