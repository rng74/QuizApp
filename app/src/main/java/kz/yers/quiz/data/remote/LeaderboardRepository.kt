package kz.yers.quiz.data.remote

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.LeaderboardEntry
import kz.yers.quiz.model.LeaderboardUiState

/**
 * Firebase-backed leaderboards, one per [GameMode]: `leaderboards/{MODE}/scores/{uid}` holds the
 * player's best score in that mode. The legacy `leaderboard/{uid}` doc (best score across all
 * modes) is still written because friend profiles read it. No Cloud Functions: reads/writes go straight from the
 * client and are constrained by Firestore Security Rules (see firestore.rules).
 *
 * Requires (one-time, Firebase console): Anonymous auth enabled + Firestore database created
 * with firestore.rules deployed. Until then every call degrades to [LeaderboardUiState.Offline].
 */
class LeaderboardRepository(
    private val analytics: Analytics,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val legacyCol get() = db.collection(LEGACY_COLLECTION)

    private fun modeCol(mode: GameMode) = db.collection(MODES_COLLECTION).document(mode.name).collection(SCORES)

    private suspend fun <T> await(task: com.google.android.gms.tasks.Task<T>): T =
        withContext(Dispatchers.IO) { Tasks.await(task) }

    private suspend fun ensureUid(): String {
        auth.currentUser?.let { return it.uid }
        val result = await(auth.signInAnonymously())
        return result.user?.uid ?: error("anonymous sign-in returned no user")
    }

    suspend fun load(mode: GameMode): LeaderboardUiState =
        runCatching {
            val uid = ensureUid()
            val col = modeCol(mode)
            val topSnap =
                await(
                    col.orderBy("score", Query.Direction.DESCENDING).limit(TOP_LIMIT).get(),
                )
            val rows =
                topSnap.documents.mapIndexed { index, doc ->
                    LeaderboardEntry(
                        rank = index + 1,
                        name = doc.getString("name").orEmpty().ifBlank { "Игрок" },
                        mode = mode.shortLabel,
                        score = (doc.getLong("score") ?: 0L).toInt(),
                        isYou = doc.id == uid,
                    )
                }
            val mySnap = await(col.document(uid).get())
            val myScore = (mySnap.getLong("score") ?: 0L).toInt()
            val total = await(col.count().get(AggregateSource.SERVER)).count.toInt()
            val myRank =
                if (myScore > 0) {
                    await(
                        col.whereGreaterThan("score", myScore)
                            .count()
                            .get(AggregateSource.SERVER),
                    ).count.toInt() + 1
                } else {
                    null
                }
            val loaded =
                LeaderboardUiState.Loaded(
                    rows = rows,
                    myRank = myRank,
                    myScore = myScore,
                    totalPlayers = total,
                )
            analytics.log(
                Events.LEADERBOARD_LOAD,
                Params.RESULT to "ok",
                Params.MODE to mode.name,
                Params.LEADERBOARD_TOTAL to total,
                Params.LEADERBOARD_MY_RANK to (myRank ?: -1),
            )
            loaded
        }.getOrElse {
            // Switching boards cancels the previous load; that must not show up as "offline".
            if (it is CancellationException) throw it
            analytics.log(
                Events.LEADERBOARD_LOAD,
                Params.RESULT to "offline",
                Params.ERROR_MESSAGE to (it.message ?: "unknown"),
            )
            LeaderboardUiState.Offline
        }

    /** Upsert the player's best score for [mode] (and the legacy all-modes doc). Monotonic: each
     *  doc is only written when [score] beats what it stores.
     *
     *  Scores ≤ 0 never write — a brand-new player whose first run timed out at 0
     *  should not appear on the global board with 0 points (the original `?: -1L`
     *  default for a missing doc would let `0 > -1` pass through). The caller in
     *  QuizAppViewModel.finishRun() also gates on `finalScore > 0`; this is the
     *  belt-and-suspenders inside the repo.
     */
    suspend fun submitScore(
        name: String,
        score: Int,
        mode: GameMode,
    ) {
        if (score <= 0) return
        runCatching {
            val uid = ensureUid()
            val modeRef = modeCol(mode).document(uid)
            val legacyRef = legacyCol.document(uid)
            await(
                db.runTransaction { txn ->
                    // Firestore transactions require all reads before any write.
                    val modeBest = txn.get(modeRef).getLong("score") ?: 0L
                    val overallBest = txn.get(legacyRef).getLong("score") ?: 0L
                    val entry =
                        mapOf(
                            "name" to name.take(24),
                            "score" to score.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    if (score.toLong() > modeBest) txn.set(modeRef, entry)
                    if (score.toLong() > overallBest) txn.set(legacyRef, entry + ("mode" to mode.shortLabel))
                    null
                },
            )
        }
        // Best-effort: a failed submit (offline / rules not deployed) must not break the run flow.
    }

    /** Rewrites the player's name on every board they are on, keeping the scores. */
    suspend fun updateName(name: String) {
        runCatching {
            val uid = ensureUid()
            val refs = GameMode.entries.map { modeCol(it).document(uid) } + legacyCol.document(uid)
            // Not awaited: Firestore queues the writes and sends them once it's online. update()
            // fails on a missing doc, so this never creates an entry.
            refs.forEach { ref ->
                ref.update(
                    mapOf(
                        "name" to name.take(24),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
        }
    }

    private companion object {
        const val LEGACY_COLLECTION = "leaderboard"
        const val MODES_COLLECTION = "leaderboards"
        const val SCORES = "scores"
        const val TOP_LIMIT = 30L
    }
}
