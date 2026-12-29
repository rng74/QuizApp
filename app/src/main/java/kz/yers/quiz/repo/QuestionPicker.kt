package kz.yers.quiz.repo

import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.AnimeInfo
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.QuizQuestion
import kz.yers.quiz.model.Rarity
import kotlin.random.Random

/**
 * Picks tracks and wrong options by how well known an anime is. Pure (no I/O), so the difficulty
 * of every mode is unit-testable against the real catalog.
 *
 * Difficulty is the rank among all titles sorted by [AnimeInfo.popularity]. The score of an anime
 * says how much its fans like it, not how many people would recognise it.
 */
internal class QuestionPicker(
    tracks: List<AnimeInfo>,
) {
    /** Tracks of every title, the best known title first. The order never depends on the device. */
    private val byTitle: List<List<AnimeInfo>> =
        tracks
            .filter { it.titleRu.isNotBlank() }
            .groupBy { it.titleRu }
            .values
            .sortedWith(compareByDescending<List<AnimeInfo>> { it.known() }.thenBy { it.first().titleRu })
    private val rankOf: Map<String, Int> =
        byTitle.withIndex().associate { (rank, title) -> title.first().titleRu to rank }

    /** Openings only: people recognise them far more often than endings and background music. */
    private val openings: List<List<AnimeInfo>> =
        byTitle.map { title -> title.filter { it.albumName.endsWith("OP") } }.filter { it.isNotEmpty() }

    /**
     * [count] questions for a solo [mode], no title twice. In the two easier modes the pool widens
     * with every question, so a run opens with hits and gets harder. Titles in [recent] come up
     * only when nothing else is left.
     *
     * Every third question goes to the next title of [wanted], the cards the player is close to
     * opening. Left to chance, the same anime comes back about once in ten games.
     */
    fun solo(
        mode: GameMode,
        count: Int,
        recent: Set<String> = emptySet(),
        random: Random = Random.Default,
        wanted: List<String> = emptyList(),
    ): List<QuizQuestion> {
        val pool =
            when (mode) {
                GameMode.EASY -> openings.take(EASY_TITLES)
                GameMode.NORMAL -> openings.take(NORMAL_TITLES)
                GameMode.RANDOM -> byTitle
                GameMode.SHIT -> byTitle.drop(RARE_FROM_RANK)
            }
        val ramps = mode == GameMode.EASY || mode == GameMode.NORMAL
        val used = HashSet<String>()
        // An easy run may bring back a title from the daily; a hard one must not get easier.
        val wantedFrom = (if (ramps) openings.take(NORMAL_TITLES) else pool).associateBy { it.first().titleRu }
        val queue = ArrayDeque(wanted.mapNotNull { wantedFrom[it] })
        return (0 until minOf(count, pool.size)).map { i ->
            val progress = if (ramps) (i.toFloat() / RAMP_QUESTIONS).coerceAtMost(1f) else 1f
            val share = RAMP_START + (1f - RAMP_START) * progress
            val open = pool.take((pool.size * share).toInt().coerceAtLeast(i + 1))
            val unused = open.filter { it.first().titleRu !in used }
            while (queue.isNotEmpty() && queue.first().first().titleRu in used) queue.removeFirst()
            val title =
                queue.takeIf { i % WANTED_EVERY == 1 }?.removeFirstOrNull()
                    ?: unused.filter { it.first().titleRu !in recent }.ifEmpty { unused }.random(random)
            used += title.first().titleRu
            question(title.random(random), random)
        }
    }

    /** The same questions and options for the same [seed] on every device with this catalog. */
    fun duel(
        seed: Long,
        count: Int,
    ): List<QuizQuestion> {
        val random = Random(seed)
        return openings
            .take(DUEL_TITLES)
            .shuffled(random)
            .take(count)
            .map { question(it.first(), random) }
    }

    /**
     * The daily set of [epochDay], identical on every device. The pool goes through a fixed-seed
     * permutation and each day takes the next [count] titles of it, so a pool of at least
     * 90 × [count] titles never repeats an anime within 90 days.
     */
    fun daily(
        epochDay: Long,
        count: Int = DAILY_TRACKS,
    ): List<AnimeInfo> {
        val pool = openings.ifEmpty { byTitle }.take(DAILY_TITLES).shuffled(Random(DAILY_SHUFFLE_SEED))
        return (0 until minOf(count, pool.size)).map { k ->
            pool[(epochDay * count + k).mod(pool.size)].first()
        }
    }

    /**
     * Wrong options are about as well known as the right one. Picked from the whole catalog, they
     * were mostly obscure, and the only familiar title gave the answer away without listening.
     */
    fun question(
        correct: AnimeInfo,
        random: Random = Random.Default,
    ): QuizQuestion {
        val rank = rankOf.getValue(correct.titleRu)
        val from = (rank - NEIGHBOURS).coerceAtMost(byTitle.size - 2 * NEIGHBOURS).coerceAtLeast(0)
        val near = byTitle.subList(from, minOf(byTitle.size, from + 2 * NEIGHBOURS)).map { it.first() }
        val wrong =
            near
                .filter { it.titleRu != correct.titleRu && !sameSeries(it, correct) }
                .shuffled(random)
                .take(WRONG_OPTIONS)
                .map { it.titleRu }
        return QuizQuestion(correctAnswer = correct, options = (wrong + correct.titleRu).shuffled(random))
    }

    /** The card of [title], or null if the catalog no longer has it. */
    fun card(
        title: String,
        correctCount: Int,
        updatedAt: Long,
    ): AnimeCard? {
        val rank = rankOf[title] ?: return null
        val anime = byTitle[rank].first()
        return AnimeCard(
            title = title,
            titleOrig = anime.titleOrig,
            posterLink = anime.posterLink,
            rarity = Rarity.ofRank(rank),
            correctCount = correctCount,
            updatedAt = updatedAt,
        )
    }

    fun titlesByRarity(): Map<Rarity, Int> = byTitle.indices.groupingBy { Rarity.ofRank(it) }.eachCount()

    private fun List<AnimeInfo>.known(): Int = maxOf { it.popularity }

    /** "Naruto" and "Naruto Shippuuden": nobody should have to tell those apart by ear. */
    private fun sameSeries(
        a: AnimeInfo,
        b: AnimeInfo,
    ): Boolean =
        a.titleOrig.startsWith(b.titleOrig, ignoreCase = true) || b.titleOrig.startsWith(a.titleOrig, ignoreCase = true)

    companion object {
        const val EASY_TITLES = 150
        const val NORMAL_TITLES = 500
        const val DUEL_TITLES = 300
        const val DAILY_TITLES = 500
        const val RARE_FROM_RANK = 1200

        private const val WANTED_EVERY = 3
        private const val WRONG_OPTIONS = 3
        private const val NEIGHBOURS = 75

        /** A run starts in the best known third of its pool and reaches all of it by question 15. */
        private const val RAMP_START = 1f / 3
        private const val RAMP_QUESTIONS = 15
        private const val DAILY_SHUFFLE_SEED = 0x5DA17_4D41L
    }
}

const val DAILY_TRACKS = 5
