package kz.yers.quiz

import android.os.SystemClock
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kz.yers.quiz.data.ads.AdsManager
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params
import kz.yers.quiz.data.local.dao.DailyAttemptDao
import kz.yers.quiz.data.local.dao.FriendDao
import kz.yers.quiz.data.local.dao.RunHistoryDao
import kz.yers.quiz.data.local.entity.DailyAttemptEntity
import kz.yers.quiz.data.local.entity.FriendEntity
import kz.yers.quiz.data.local.entity.NotificationEntity
import kz.yers.quiz.data.local.entity.RunHistoryEntity
import kz.yers.quiz.data.notifications.NotificationRepository
import kz.yers.quiz.data.notifications.NotificationType
import kz.yers.quiz.data.prefs.UserPrefs
import kz.yers.quiz.data.remote.DailyStatsRepository
import kz.yers.quiz.data.remote.DuelCreateResult
import kz.yers.quiz.data.remote.DuelJoinResult
import kz.yers.quiz.data.remote.DuelRepository
import kz.yers.quiz.data.remote.FriendLookup
import kz.yers.quiz.data.remote.FriendsRepository
import kz.yers.quiz.data.remote.LeaderboardRepository
import kz.yers.quiz.model.A11yState
import kz.yers.quiz.model.Achievements
import kz.yers.quiz.model.AddFriendResult
import kz.yers.quiz.model.AnimeCard
import kz.yers.quiz.model.AnswerMark
import kz.yers.quiz.model.AppState
import kz.yers.quiz.model.DEFAULT_PLAYER_NAME
import kz.yers.quiz.model.DailyAttemptSummary
import kz.yers.quiz.model.DailyState
import kz.yers.quiz.model.DuelPhase
import kz.yers.quiz.model.DuelRole
import kz.yers.quiz.model.DuelState
import kz.yers.quiz.model.FriendCard
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.model.HintInventory
import kz.yers.quiz.model.HintType
import kz.yers.quiz.model.LeaderboardUiState
import kz.yers.quiz.model.ProfileState
import kz.yers.quiz.model.QuestionHintState
import kz.yers.quiz.model.QuizQuestion
import kz.yers.quiz.model.Rarity
import kz.yers.quiz.model.RecentGame
import kz.yers.quiz.model.UserStats
import kz.yers.quiz.model.cleanPlayerName
import kz.yers.quiz.model.liveStreak
import kz.yers.quiz.model.nextStreak
import kz.yers.quiz.repo.AnimeRepository
import kz.yers.quiz.utils.plural
import java.time.LocalDate
import java.time.ZoneId

class QuizAppViewModel(
    private val repository: AnimeRepository,
    private val runHistoryDao: RunHistoryDao,
    private val dailyAttemptDao: DailyAttemptDao,
    private val userPrefs: UserPrefs,
    private val leaderboard: LeaderboardRepository,
    private val dailyStats: DailyStatsRepository,
    private val duel: DuelRepository,
    private val notifications: NotificationRepository,
    private val friendDao: FriendDao,
    private val friends: FriendsRepository,
    private val analytics: Analytics,
    private val ads: AdsManager,
) : ViewModel() {
    var appState = mutableStateOf<AppState>(AppState.Menu)

    private var quizQuestions: List<QuizQuestion> = emptyList()
    private var runStartElapsedMs: Long = 0L

    /** The day the run started on: a run that crosses midnight still belongs to it. */
    private var runEpochDay: Long = 0L

    /** Loads the questions of a starting run; cancelled when the player backs out of "Загрузка…". */
    private var runJob: Job? = null

    /** Extra solo questions that replace the ones whose track won't load. */
    private val spareQuestions = ArrayDeque<QuizQuestion>()
    private val runMarks = mutableListOf<AnswerMark>()

    private val _highScore = mutableIntStateOf(0)
    val highScore: State<Int> = _highScore

    val score = mutableIntStateOf(0)

    var tries = 0

    val userAnswer = mutableStateOf<String?>(null)

    val timeRemaining = mutableLongStateOf(10_000L)

    val maxTimePerQuestion = 10_000L

    private var timerJob: Job? = null

    // Identity of the question whose countdown has already been started (see onPlaybackReady).
    private var timerArmedFor: QuizQuestion? = null

    private var newDayJob: Job? = null
    private var appInBackground = false

    /** The current track has started (or the player chose to go on without it). */
    val trackReady = mutableStateOf(false)

    /** The current track won't load and can't be replaced: the player has to decide. */
    val trackProblem = mutableStateOf(false)

    /** Bumped to make the player reload the current track. */
    val trackAttempt = mutableIntStateOf(0)
    private var trackFailuresInRow = 0

    /** Daily and duel tracks are the same for everyone, so they are never swapped for others. */
    val trackSetFixed: Boolean get() = isDailyRun || isDuelRun

    private val _isPosterEnabled = mutableStateOf(true)
    val isPosterEnabled: State<Boolean> = _isPosterEnabled

    val activeMode = mutableStateOf<GameMode?>(null)

    val isNewRecord = mutableStateOf(false)

    val needsOnboarding = mutableStateOf(false)
    val onboardingResolved = mutableStateOf(false)

    val dailyState = mutableStateOf(DailyState())
    val profileState = mutableStateOf(ProfileState())

    // Live stats hit Firestore with no timeout, so at most one fetch is in flight; the day it
    // belongs to lets a local refresh keep today's stats without resurrecting yesterday's.
    private var dailyStatsJob: Job? = null
    private var liveStatsDay: Long? = null

    // Today's daily questions, built ahead of time so "Играть" skips the loading screen.
    private var dailyQuestions: Pair<Long, Deferred<List<QuizQuestion>>>? = null

    val a11y = mutableStateOf(A11yState())
    val soundEnabled = mutableStateOf(true)

    private var isDailyRun = false
    private var isDuelRun = false

    val duelState = mutableStateOf(DuelState())
    private var duelListenerJob: Job? = null
    private var duelConnectJob: Job? = null
    val totalQuestionsInRun = mutableIntStateOf(30)

    val coins = mutableIntStateOf(240)

    // Serializes every read-modify-write on the coin balance. Without this, a hint
    // purchase (buyHintWithCoins) can interleave with the run-end coin award in
    // finishRun() — both read the same `current`, both write back, and one update
    // gets dropped. All coin mutations MUST go through mutateCoins().
    private val coinsMutex = Mutex()
    val streakDays = mutableIntStateOf(0)
    val bestScoreByMode = mutableStateOf<Map<GameMode, Int>>(emptyMap())
    val recordModeJustSet = mutableStateOf<GameMode?>(null)

    val hintInventory = mutableStateOf(HintInventory())
    val questionHintState = mutableStateOf(QuestionHintState())
    val pendingRewardedAd = mutableStateOf<HintType?>(null)
    val resultWasDaily = mutableStateOf(false)
    val lastRunCoins = mutableIntStateOf(0)

    /** Points the last answer brought, and how many right answers in a row the run is on. */
    val lastPoints = mutableIntStateOf(0)
    val correctInRow = mutableIntStateOf(0)

    /** Every anime recognised so far, and how many titles of each rarity there are to find. */
    val cards = mutableStateOf<List<AnimeCard>>(emptyList())
    val titlesByRarity = mutableStateOf<Map<Rarity, Int>>(emptyMap())

    /** The card the last right answer moved forward, and all of them for the result screen. */
    val answeredCard = mutableStateOf<AnimeCard?>(null)
    val runCards = mutableStateOf<List<AnimeCard>>(emptyList())

    /** The last solo mode played: what "Играть" on the home screen starts. */
    val lastMode = mutableStateOf<GameMode?>(null)

    /** The "leave the quiz?" dialog is open; it holds the clock of a solo run. */
    val exitAsked = mutableStateOf(false)

    /** Root tab that Settings or the Shop was opened from: "back" returns there. */
    private var openedFrom: AppState = AppState.Menu
    val lastRunMarks = mutableStateOf<List<AnswerMark>>(emptyList())

    val userName = mutableStateOf(DEFAULT_PLAYER_NAME)

    /** Ask for a leaderboard name on the result screen (once, after the first scoring run). */
    val askName = mutableStateOf(false)

    // Lives: a miss (wrong or timeout) costs one; the run ends at zero. The daily plays all of
    // its tracks regardless, so it has no lives.
    val lives = mutableIntStateOf(MAX_LIVES)
    val livesEnabled: Boolean get() = !isDailyRun

    /** "Out of lives — watch an ad for one more?" is on screen (once per solo run). */
    val reviveOffered = mutableStateOf(false)
    val reviveAdPending = mutableStateOf(false)
    private var revivedThisRun = false

    val notificationsList = mutableStateOf<List<NotificationEntity>>(emptyList())
    val unreadCount = mutableIntStateOf(0)
    private var duelResultNotified = false

    val friendsList = mutableStateOf<List<FriendCard>>(emptyList())
    val myFriendCode = mutableStateOf<String?>(null)
    val friendsLoading = mutableStateOf(false)
    val addFriendStatus = mutableStateOf<AddFriendResult?>(null)
    private val friendScores = mutableMapOf<String, Int>()

    init {
        _highScore.intValue = repository.getHighScore()
        // Parse the track catalog while the player is on the home screen, so the first
        // "Играть" doesn't sit on "Загрузка…" for the whole 4.7 MB parse.
        // A failure here is retried by the quiz start's own load.
        viewModelScope.launch { runCatching { repository.preload() } }
        viewModelScope.launch {
            repository.observeCards().catch { analytics.log(Events.ERROR, Params.ERROR_KIND to "cards") }.collect { cards.value = it }
        }
        viewModelScope.launch { runCatching { titlesByRarity.value = repository.titlesByRarity() } }
        // Warm the Daily/Profile tabs so their first open already shows real data.
        prefetchDailyQuestions(LocalDate.now(ZoneId.systemDefault()).toEpochDay())
        viewModelScope.launch { refreshProfileState() }
        viewModelScope.launch {
            notifications.observe().collect { notificationsList.value = it }
        }
        viewModelScope.launch {
            notifications.unreadCount().collect { unreadCount.intValue = it }
        }
        viewModelScope.launch {
            friendDao.observeAll().collect { list ->
                friendsList.value = list.map { FriendCard(it.uid, it.name, friendScores[it.uid]) }
            }
        }
        viewModelScope.launch {
            // Off the main thread: it is busy drawing the first frames, and Home waits for this.
            withContext(Dispatchers.IO) {
                _isPosterEnabled.value = userPrefs.posterEnabled.first()
                soundEnabled.value = userPrefs.soundEnabled.first()
                a11y.value =
                    A11yState(
                        reduceMotion = userPrefs.reduceMotion.first(),
                        colorBlindSafe = userPrefs.colorBlindSafe.first(),
                        largerText = userPrefs.largerText.first(),
                        dyslexiaFont = userPrefs.dyslexiaFont.first(),
                    )
                val tutorialDone = userPrefs.tutorialCompleted.first()
                needsOnboarding.value = !tutorialDone
                // Home is first drawn once this is loaded: the last mode and the daily decide its order.
                loadMenuStats()
                onboardingResolved.value = true
            }
            hintInventory.value =
                HintInventory(
                    fiftyFifty = userPrefs.hintsFiftyFifty.first(),
                    revealLetter = userPrefs.hintsReveal.first(),
                    skip = userPrefs.hintsSkip.first(),
                )
            userName.value = userPrefs.userName.first()
            refreshDailyLiveStats()
        }
    }

    private suspend fun refreshMenuStats() {
        loadMenuStats()
        refreshDailyLiveStats()
    }

    private suspend fun loadMenuStats() {
        bestScoreByMode.value =
            GameMode.entries.associateWith { mode ->
                withContext(Dispatchers.IO) { runHistoryDao.bestScoreForMode(mode.name) } ?: 0
            }
        lastMode.value =
            withContext(Dispatchers.IO) { runHistoryDao.lastSoloMode() }
                ?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
        streakDays.intValue = currentStreak()
        coins.intValue = userPrefs.coins.first()
        refreshDailyLocalState()
    }

    private fun today(): Long = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

    private suspend fun currentStreak(): Int =
        liveStreak(
            stored = userPrefs.currentStreakDays.first(),
            lastPlayedDay = userPrefs.lastPlayedEpochDay.first(),
            today = today(),
        )

    /** Saves the name shown on the boards, in duels and to friends. Ignores unusable input. */
    fun saveUserName(raw: String) {
        val name = cleanPlayerName(raw) ?: return
        askName.value = false
        userName.value = name
        profileState.value = profileState.value.copy(userName = name)
        analytics.log(Events.PLAYER_NAME_SET)
        viewModelScope.launch {
            userPrefs.setUserName(name)
            userPrefs.setNameAsked(true)
            leaderboard.updateName(name)
        }
    }

    fun dismissNamePrompt() {
        askName.value = false
        viewModelScope.launch { userPrefs.setNameAsked(true) }
    }

    val leaderboardState = mutableStateOf<LeaderboardUiState>(LeaderboardUiState.Loading)

    /** Each mode has its own board, so an Easy run never outranks a Hardcore one. */
    val leaderboardMode = mutableStateOf(GameMode.NORMAL)

    fun openLeaderboard() {
        // "Играть" was tapped a moment ago and the tabs are still sliding away.
        if (isRunActive) return
        appState.value = AppState.Leaderboard
        activeMode.value?.let { leaderboardMode.value = it }
        loadLeaderboard()
    }

    fun selectLeaderboardMode(mode: GameMode) {
        if (mode == leaderboardMode.value && leaderboardState.value !is LeaderboardUiState.Offline) return
        leaderboardMode.value = mode
        loadLeaderboard()
    }

    private var leaderboardJob: Job? = null

    fun loadLeaderboard() {
        leaderboardState.value = LeaderboardUiState.Loading
        val mode = leaderboardMode.value
        leaderboardJob?.cancel()
        leaderboardJob =
            viewModelScope.launch {
                leaderboardState.value = leaderboard.load(mode)
            }
    }

    val hintsAvailableForCurrentRun: Boolean
        get() = !isDailyRun && !isDuelRun

    fun useHint(type: HintType) {
        if (!hintsAvailableForCurrentRun) return
        if (userAnswer.value != null) return
        val state = appState.value as? AppState.Quiz ?: return
        val inv = hintInventory.value
        if (inv.countFor(type) <= 0) return
        // Until the track starts the question may still be swapped, which would waste the hint.
        if (type != HintType.SKIP && !trackReady.value) return
        val alreadyUsed =
            when (type) {
                HintType.FIFTY_FIFTY -> questionHintState.value.fiftyFiftyUsed
                HintType.REVEAL_LETTER -> questionHintState.value.revealUsed
                HintType.SKIP -> false
            }
        if (alreadyUsed) return
        when (type) {
            HintType.FIFTY_FIFTY -> applyFiftyFifty(state.currentQuestion)
            HintType.REVEAL_LETTER -> applyRevealLetter(state.currentQuestion)
            HintType.SKIP -> applySkip(state)
        }
        persistHintInventory(inv.withDecrement(type))
        analytics.log(
            Events.HINT_USED,
            Params.HINT_TYPE to type.name,
            Params.QUESTION_INDEX to state.currentQuestionIndex,
            Params.MODE to (activeMode.value?.name ?: "UNKNOWN"),
        )
    }

    private fun applyFiftyFifty(question: QuizQuestion) {
        val correct = question.correctAnswer.titleRu
        val wrong = question.options.filter { it != correct }.shuffled().take(2).toSet()
        questionHintState.value =
            questionHintState.value.copy(
                eliminatedOptions = questionHintState.value.eliminatedOptions + wrong,
                fiftyFiftyUsed = true,
            )
    }

    private fun applyRevealLetter(question: QuizQuestion) {
        val first = question.correctAnswer.titleRu.firstOrNull { !it.isWhitespace() }?.uppercase() ?: return
        questionHintState.value =
            questionHintState.value.copy(
                revealedFirstLetter = first,
                revealUsed = true,
            )
    }

    private fun applySkip(state: AppState.Quiz) {
        stopTimer()
        runMarks += AnswerMark.SKIPPED
        advanceOrFinish(state)
    }

    fun requestRewardedAd(type: HintType) {
        if (pendingRewardedAd.value != null) return
        if (!hintsAvailableForCurrentRun) return
        pendingRewardedAd.value = type
        stopTimer()
        analytics.log(Events.HINT_AD_REQUESTED, Params.HINT_TYPE to type.name)
    }

    fun completeRewardedAd() {
        val type = pendingRewardedAd.value ?: return
        pendingRewardedAd.value = null
        persistHintInventory(hintInventory.value.withIncrement(type))
        analytics.log(Events.HINT_AD_REWARDED, Params.HINT_TYPE to type.name)
        useHint(type)
        // SKIP moved on to a question whose timer isn't armed yet, so this is a no-op for it.
        resumeTimer()
    }

    fun cancelRewardedAd(unavailable: Boolean) {
        val type = pendingRewardedAd.value ?: return
        pendingRewardedAd.value = null
        analytics.log(
            Events.HINT_AD_CANCELED,
            Params.HINT_TYPE to type.name,
            Params.RESULT to if (unavailable) "unavailable" else "closed_early",
        )
        resumeTimer()
    }

    private fun persistHintInventory(next: HintInventory) {
        hintInventory.value = next
        viewModelScope.launch {
            userPrefs.setHintsFiftyFifty(next.fiftyFifty)
            userPrefs.setHintsReveal(next.revealLetter)
            userPrefs.setHintsSkip(next.skip)
        }
    }

    /** The rules are over: straight into a game with [play], or to the home screen. */
    fun completeOnboarding(play: Boolean) {
        needsOnboarding.value = false
        viewModelScope.launch { userPrefs.setTutorialCompleted(true) }
        analytics.log(Events.ONBOARDING_COMPLETED)
        if (play) startQuiz(lastMode.value ?: GameMode.EASY)
    }

    fun openSettings() = openPushed(AppState.Settings)

    fun openShop() = openPushed(AppState.Shop)

    fun openCollection() {
        logCollectionOpened(if (appState.value == AppState.Profile) "profile" else "menu")
        openPushed(AppState.Collection)
    }

    fun openCollectionFromNotification() {
        leaveRun()
        openedFrom = AppState.Menu
        appState.value = AppState.Collection
        logCollectionOpened("notification")
    }

    private fun logCollectionOpened(source: String) {
        viewModelScope.launch {
            // Not [cards]: it is still empty when a notification starts the app.
            val found = runCatching { repository.cards() }.getOrDefault(emptyList())
            analytics.log(
                Events.COLLECTION_OPENED,
                Params.SOURCE to source,
                Params.CARDS_FOUND to found.size,
                Params.CARDS_OPEN to found.count { it.isOpen },
            )
        }
    }

    private fun openPushed(screen: AppState) {
        // The bar is still tappable while it slides away: the second tap of a double tap.
        if (isRunActive || appState.value in PUSHED) return
        if (duelState.value.phase == DuelPhase.Connecting) {
            duelConnectJob?.cancel()
            duelState.value = duelState.value.copy(phase = DuelPhase.Idle)
        }
        openedFrom = appState.value
        appState.value = screen
    }

    /** The arrow in the top bar. Like above, a second tap lands when the screen is already gone. */
    fun onBarBack() {
        when (appState.value) {
            AppState.Settings, AppState.Shop, AppState.Friends, AppState.Notifications, AppState.Collection -> closePushed()
            else -> Unit
        }
    }

    /** Back from a screen that isn't a root tab: to the tab it was opened from. */
    fun closePushed() {
        // The ad is opening over the shop: leaving now would lose the reward.
        if (ads.rewardedShowing) return
        // An ad still loading must not start by itself on the next visit.
        cancelRewardedAd(unavailable = false)
        when {
            appState.value == AppState.Friends -> openProfile()
            appState.value !in PUSHED -> backToMenu()
            openedFrom == AppState.Daily -> openDaily()
            openedFrom == AppState.Profile -> openProfile()
            openedFrom == AppState.Leaderboard || openedFrom == AppState.DuelSetup -> appState.value = openedFrom
            else -> backToMenu()
        }
    }

    fun openNotifications() {
        leaveRun()
        appState.value = AppState.Notifications
        analytics.log(
            Events.NOTIF_INBOX_OPENED,
            Params.UNREAD_COUNT to unreadCount.intValue,
        )
        viewModelScope.launch { notifications.markAllRead() }
    }

    fun openFriends() {
        appState.value = AppState.Friends
        addFriendStatus.value = null
        analytics.log(Events.FRIENDS_OPENED, Params.UNREAD_COUNT to friendsList.value.size)
        refreshFriends()
    }

    /** Pull this device's friend code + each friend's current best score (best-effort). */
    fun refreshFriends() {
        if (friendsLoading.value) return
        friendsLoading.value = true
        viewModelScope.launch {
            myFriendCode.value = friends.myUid()
            val entities = withContext(Dispatchers.IO) { friendDao.all() }
            entities.forEach { e ->
                friends.fetch(e.uid)?.let {
                    friendScores[e.uid] = it.bestScore
                    // Friends can rename themselves after they were added.
                    if (it.name != e.name) withContext(Dispatchers.IO) { friendDao.rename(e.uid, it.name) }
                }
            }
            friendsList.value =
                withContext(Dispatchers.IO) { friendDao.all() }
                    .map { FriendCard(it.uid, it.name, friendScores[it.uid]) }
            friendsLoading.value = false
        }
    }

    /** Add a friend by their code (= their anon uid). Surfaces the outcome in [addFriendStatus]. */
    fun addFriend(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        viewModelScope.launch {
            val mine = friends.myUid()
            if (code == mine) {
                addFriendStatus.value = AddFriendResult.Self
                analytics.log(Events.FRIEND_ADD_RESULT, Params.RESULT to "self")
                return@launch
            }
            when (val res = friends.lookup(code)) {
                is FriendLookup.Found -> {
                    friendScores[res.profile.uid] = res.profile.bestScore
                    withContext(Dispatchers.IO) {
                        friendDao.upsert(
                            FriendEntity(uid = res.profile.uid, name = res.profile.name),
                        )
                    }
                    addFriendStatus.value = AddFriendResult.Ok
                    analytics.log(Events.FRIEND_ADD_RESULT, Params.RESULT to "ok")
                }

                FriendLookup.NotFound -> {
                    addFriendStatus.value = AddFriendResult.NotFound
                    analytics.log(Events.FRIEND_ADD_RESULT, Params.RESULT to "not_found")
                }
                FriendLookup.Offline -> {
                    addFriendStatus.value = AddFriendResult.Offline
                    analytics.log(Events.FRIEND_ADD_RESULT, Params.RESULT to "offline")
                }
            }
        }
    }

    fun removeFriend(uid: String) {
        friendScores.remove(uid)
        viewModelScope.launch { withContext(Dispatchers.IO) { friendDao.delete(uid) } }
        analytics.log(Events.FRIEND_REMOVED)
    }

    fun clearAddFriendStatus() {
        addFriendStatus.value = null
    }

    /** Spend coins on a hint. No-op if the player can't afford it. */
    fun buyHintWithCoins(type: HintType) {
        val price = type.coinPrice
        viewModelScope.launch {
            val ok = mutateCoins { it - price }
            if (ok) {
                persistHintInventory(hintInventory.value.withIncrement(type))
                analytics.log(
                    Events.HINT_BOUGHT_COINS,
                    Params.HINT_TYPE to type.name,
                    Params.PRICE to price,
                )
                analytics.log(
                    Events.COINS_SPENT,
                    Params.COINS_DELTA to price,
                    Params.COINS_SINK to "hint",
                )
            }
        }
    }

    /**
     * Single atomic point of mutation for the coin balance. Reads the canonical
     * value from [UserPrefs] (not the in-memory mirror — that can lag a write),
     * applies [delta], persists it, and refreshes the mirror — all under
     * [coinsMutex] so concurrent callers serialize.
     *
     * Returns false (and writes nothing) when [delta] would push the balance
     * below zero — callers can use this to surface "insufficient funds".
     */
    private suspend fun mutateCoins(delta: (Int) -> Int): Boolean =
        coinsMutex.withLock {
            val current = userPrefs.coins.first()
            val next = delta(current)
            if (next < 0) return@withLock false
            userPrefs.setCoins(next)
            coins.intValue = next
            true
        }

    fun setSoundEnabled(value: Boolean) {
        soundEnabled.value = value
        viewModelScope.launch { userPrefs.setSoundEnabled(value) }
        logSettingToggle("sound", value)
    }

    fun setReduceMotion(value: Boolean) {
        a11y.value = a11y.value.copy(reduceMotion = value)
        viewModelScope.launch { userPrefs.setReduceMotion(value) }
        logSettingToggle("reduce_motion", value)
    }

    fun setColorBlindSafe(value: Boolean) {
        a11y.value = a11y.value.copy(colorBlindSafe = value)
        viewModelScope.launch { userPrefs.setColorBlindSafe(value) }
        logSettingToggle("color_blind_safe", value)
    }

    fun setLargerText(value: Boolean) {
        a11y.value = a11y.value.copy(largerText = value)
        viewModelScope.launch { userPrefs.setLargerText(value) }
        logSettingToggle("larger_text", value)
    }

    fun setDyslexiaFont(value: Boolean) {
        a11y.value = a11y.value.copy(dyslexiaFont = value)
        viewModelScope.launch { userPrefs.setDyslexiaFont(value) }
        logSettingToggle("dyslexia_font", value)
    }

    private fun logSettingToggle(
        key: String,
        value: Boolean,
    ) {
        analytics.log(Events.SETTING_TOGGLED, Params.KEY to key, Params.VALUE to value)
    }

    fun resetHighScore() {
        repository.clearHighScore()
        _highScore.intValue = 0
        analytics.log(Events.HIGH_SCORE_RESET)
    }

    fun replayTutorial() {
        viewModelScope.launch { userPrefs.setTutorialCompleted(false) }
        needsOnboarding.value = true
        appState.value = AppState.Menu
        analytics.log(Events.TUTORIAL_REPLAYED)
    }

    fun openDaily() {
        // The reminder was tapped in the middle of the daily itself: just stay in it.
        if (isDailyRun && isRunActive) return
        leaveRun()
        // Navigate first: the local state is refreshed right after (milliseconds), and the
        // Firestore stats land whenever the network answers ("—" until then).
        val today = LocalDate.now(ZoneId.systemDefault())
        val current = dailyState.value
        if (current.epochDay != today.toEpochDay()) {
            dailyState.value =
                DailyState(
                    epochDay = today.toEpochDay(),
                    today = dailyDateLabel(today),
                    streakDays = streakDays.intValue,
                    lastPlayedDay = current.lastPlayedDay,
                    liveStats = current.liveStats.takeIf { liveStatsDay == today.toEpochDay() },
                )
        }
        appState.value = AppState.Daily
        prefetchDailyQuestions(today.toEpochDay())
        viewModelScope.launch {
            refreshDailyLocalState()
            analytics.log(
                Events.DAILY_OPENED,
                Params.STREAK_DAYS to streakDays.intValue,
                "already_played" to (dailyState.value.attempt != null),
            )
        }
        refreshDailyLiveStats()
    }

    fun openProfile() {
        if (isRunActive) return
        appState.value = AppState.Profile
        viewModelScope.launch { refreshProfileState() }
    }

    fun backToMenu() {
        leaveRun()
        appState.value = AppState.Menu
        viewModelScope.launch { refreshMenuStats() }
    }

    fun openDuelSetup() {
        leaveRun()
        duelResultNotified = false
        duelState.value = DuelState()
        appState.value = AppState.DuelSetup
        analytics.log(Events.DUEL_SETUP_OPENED)
    }

    /** Single point for tearing down the Firestore duel snapshot listener. */
    private fun stopDuelObserver() {
        duelListenerJob?.cancel()
        duelListenerJob = null
    }

    /** Host: allocate a unique code and open the lobby. Stays on setup with an error if offline. */
    fun createDuel() {
        duelState.value = duelState.value.copy(phase = DuelPhase.Connecting, errorMessage = null)
        duelConnectJob?.cancel()
        duelConnectJob =
            viewModelScope.launch {
                val name = userPrefs.userName.first().ifBlank { "Игрок" }
                val res = duel.create(name)
                // The player went elsewhere while this was connecting: don't pull them back.
                if (appState.value != AppState.DuelSetup) return@launch
                when (res) {
                    is DuelCreateResult.Ok -> {
                        duelState.value =
                            DuelState(
                                phase = DuelPhase.Lobby,
                                code = res.code,
                                role = DuelRole.HOST,
                                seed = res.seed,
                                myName = name,
                            )
                        observeDuel(res.code)
                        appState.value = AppState.DuelHandoff
                    }

                    DuelCreateResult.Offline ->
                        duelState.value =
                            duelState.value.copy(
                                phase = DuelPhase.Error,
                                errorMessage = "Нет соединения. Попробуй позже.",
                            )
                }
            }
    }

    /** Guest: claim the code's open slot and open the lobby. */
    fun joinDuel(rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.length != 6) {
            duelState.value =
                duelState.value.copy(phase = DuelPhase.Error, errorMessage = "Код из 6 символов.")
            return
        }
        duelState.value = duelState.value.copy(phase = DuelPhase.Connecting, errorMessage = null)
        duelConnectJob?.cancel()
        duelConnectJob =
            viewModelScope.launch {
                val name = userPrefs.userName.first().ifBlank { "Игрок" }
                val res = duel.join(code, name)
                if (appState.value != AppState.DuelSetup) return@launch
                when (res) {
                    is DuelJoinResult.Ok -> {
                        duelState.value =
                            DuelState(
                                phase = DuelPhase.Lobby,
                                code = code,
                                role = DuelRole.GUEST,
                                seed = res.seed,
                                myName = name,
                                opponentName = res.hostName,
                            )
                        observeDuel(code)
                        appState.value = AppState.DuelHandoff
                    }

                    DuelJoinResult.NotFound ->
                        duelState.value =
                            duelState.value.copy(
                                phase = DuelPhase.Error,
                                errorMessage = "Игра с таким кодом не найдена.",
                            )

                    DuelJoinResult.Full ->
                        duelState.value =
                            duelState.value.copy(
                                phase = DuelPhase.Error,
                                errorMessage = "В этой игре уже два игрока.",
                            )

                    DuelJoinResult.Offline ->
                        duelState.value =
                            duelState.value.copy(
                                phase = DuelPhase.Error,
                                errorMessage = "Нет соединения. Попробуй позже.",
                            )
                }
            }
    }

    private fun observeDuel(code: String) {
        duelListenerJob?.cancel()
        duelListenerJob =
            viewModelScope.launch {
                duel.listen(code).collect { snap ->
                    if (snap == null) return@collect
                    val s = duelState.value
                    val isHost = s.role == DuelRole.HOST
                    duelState.value =
                        s.copy(
                            opponentName =
                                (if (isHost) snap.guestName else snap.hostName) ?: s.opponentName,
                            opponentScore = if (isHost) snap.guestScore else snap.hostScore,
                            myScore = (if (isHost) snap.hostScore else snap.guestScore) ?: s.myScore,
                        )
                    maybeNotifyDuelResult()
                }
            }
    }

    /** Once both duel scores are in, drop a single inbox + tray row with the outcome. */
    private fun maybeNotifyDuelResult() {
        val s = duelState.value
        if (duelResultNotified || !s.bothFinished) return
        duelResultNotified = true
        val title =
            when (s.winnerIndex) {
                0 -> "Победа в дуэли! 🥇"
                1 -> "Поражение в дуэли"
                else -> "Ничья в дуэли"
            }
        viewModelScope.launch {
            notifications.notify(
                type = NotificationType.DUEL_RESULT,
                title = title,
                body = "Ты: ${s.myScore} · ${s.opponentName ?: "Соперник"}: ${s.opponentScore}",
            )
        }
    }

    /** From the lobby: load the shared seed-deterministic track and start this device's round. */
    fun startDuelRound() {
        if (isRunActive || runJob?.isActive == true) return // double tap
        val s = duelState.value
        if (s.code.isBlank()) {
            appState.value = AppState.Menu
            return
        }
        isDuelRun = true
        isDailyRun = false
        activeMode.value = GameMode.NORMAL
        resetRunState()
        runEpochDay = today()
        appState.value = AppState.Loading
        analytics.log(
            Events.DUEL_ROUND_STARTED,
            Params.DUEL_ROLE to (s.role?.name ?: "UNKNOWN"),
        )
        runJob =
            viewModelScope.launch {
                val questions =
                    loadOrEmpty {
                        repository.getDuelQuestions(s.seed, DuelState.DUEL_QUESTIONS)
                    }
                if (questions.isEmpty()) {
                    isDuelRun = false
                    appState.value = AppState.DuelHandoff
                    return@launch
                }
                beginRun(questions)
            }
    }

    /** Failure (e.g. an unreadable catalog) means "no questions"; cancellation still propagates. */
    private suspend fun loadOrEmpty(load: suspend () -> List<QuizQuestion>): List<QuizQuestion> =
        try {
            withContext(Dispatchers.IO) { load() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    private fun beginRun(questions: List<QuizQuestion>) {
        quizQuestions = questions
        totalQuestionsInRun.intValue = questions.size
        runStartElapsedMs = SystemClock.elapsedRealtime()
        showQuestion(0)
    }

    private fun showQuestion(index: Int) {
        userAnswer.value = null
        answeredCard.value = null
        questionHintState.value = QuestionHintState()
        timeRemaining.longValue = maxTimePerQuestion
        trackReady.value = false
        trackProblem.value = false
        repository.markAsked(quizQuestions[index].correctAnswer.titleRu)
        appState.value =
            AppState.Quiz(currentQuestion = quizQuestions[index], currentQuestionIndex = index)
    }

    fun exitDuel() {
        analytics.log(
            Events.DUEL_EXITED,
            Params.DUEL_PHASE to duelState.value.phase.name,
            Params.DUEL_ROLE to (duelState.value.role?.name ?: "UNKNOWN"),
        )
        clearRun()
        duelState.value = DuelState()
        appState.value = AppState.Menu
    }

    /** Local (Room + DataStore) part of [dailyState]; never waits on the network. */
    private suspend fun refreshDailyLocalState() {
        val today = LocalDate.now(ZoneId.systemDefault())
        val epochDay = today.toEpochDay()
        val attempt =
            withContext(Dispatchers.IO) { dailyAttemptDao.forDay(epochDay) }
        val yesterday =
            withContext(Dispatchers.IO) { dailyAttemptDao.forDay(epochDay - 1) }
        val streak = currentStreak()
        val lastPlayedDay = userPrefs.lastPlayedEpochDay.first()
        dailyState.value =
            DailyState(
                epochDay = epochDay,
                today = dailyDateLabel(today),
                streakDays = streak,
                lastPlayedDay = lastPlayedDay,
                attempt =
                    attempt?.let {
                        DailyAttemptSummary(
                            score = it.score,
                            correctCount = it.correctCount,
                            totalTracks = it.totalTracks,
                            durationMs = it.durationMs,
                        )
                    },
                previousTrackTitle = yesterday?.trackTitle,
                // Written concurrently by refreshDailyLiveStats — don't drop today's stats.
                liveStats = dailyState.value.liveStats.takeIf { liveStatsDay == epochDay },
            )
    }

    // Spelled out: the locale data on some devices gives "2 октябрь" instead of "2 октября".
    private fun dailyDateLabel(day: LocalDate): String =
        "${day.dayOfMonth} ${MONTHS[day.monthValue - 1]} ${day.year} · ${WEEKDAYS[day.dayOfWeek.value - 1]}"

    /**
     * Pull today's cross-player stats (best-effort) into [dailyState]. Safe offline. Fire-and-forget:
     * a fetch already in flight is reused rather than stacking another one on each tab tap.
     */
    private fun refreshDailyLiveStats() {
        if (dailyStatsJob?.isActive == true) return
        dailyStatsJob =
            viewModelScope.launch {
                val epochDay = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
                val myScore = withContext(Dispatchers.IO) { dailyAttemptDao.forDay(epochDay) }?.score
                val stats = dailyStats.loadStats(epochDay, myScore)
                if (stats != null && epochDay == today()) {
                    liveStatsDay = epochDay
                    dailyState.value = dailyState.value.copy(liveStats = stats)
                }
            }
    }

    /** Start (or reuse) building [epochDay]'s daily questions in the background. */
    private fun prefetchDailyQuestions(epochDay: Long): Deferred<List<QuizQuestion>> {
        dailyQuestions?.let { (day, job) ->
            if (day == epochDay && !job.isCancelled) return job
        }
        return viewModelScope
            .async(Dispatchers.Default) { repository.getDailyQuestions(epochDay) }
            .also { dailyQuestions = epochDay to it }
    }

    private suspend fun refreshProfileState() {
        val totalRuns = withContext(Dispatchers.IO) { runHistoryDao.totalRuns() }
        val recent = withContext(Dispatchers.IO) { runHistoryDao.recent(10) }
        val streak = userPrefs.currentStreakDays.first()
        val name = userPrefs.userName.first()
        val high = repository.getHighScore()
        val totalScore = withContext(Dispatchers.IO) { runHistoryDao.totalScore() ?: 0 }
        val finishedShit = withContext(Dispatchers.IO) { runHistoryDao.runsForMode(GameMode.SHIT.name) > 0 }
        val anyLightning = (withContext(Dispatchers.IO) { runHistoryDao.overallBestScore() } ?: 0) >= 200
        val totalCorrect = withContext(Dispatchers.IO) { runHistoryDao.totalCorrect() ?: 0 }
        val totalAnswered = withContext(Dispatchers.IO) { runHistoryDao.totalAnswered() ?: 0 }
        val accuracy =
            if (totalAnswered == 0) 0 else (totalCorrect * 100 / totalAnswered).coerceIn(0, 100)

        val found = runCatching { repository.cards() }.getOrDefault(emptyList())

        val xp = totalScore
        val level = (xp / XP_PER_LEVEL).coerceAtLeast(0) + 1
        val xpForNext = XP_PER_LEVEL
        val xpInLevel = xp % XP_PER_LEVEL

        val unlocked =
            Achievements.evaluate(
                UserStats(
                    totalGames = totalRuns,
                    highScore = high,
                    currentStreakDays = streak,
                    finishedConnoisseur = finishedShit,
                    anyLightningRun = anyLightning,
                    cardsOpen = found.count { it.isOpen },
                    cardsFound = found.size,
                ),
            )

        profileState.value =
            ProfileState(
                userName = name,
                totalGames = totalRuns,
                currentStreakDays = currentStreak(),
                accuracyPct = accuracy,
                highScore = high,
                xp = xpInLevel,
                level = level,
                xpForNextLevel = xpForNext,
                recentGames =
                    recent.map { row ->
                        RecentGame(
                            mode = runCatching { GameMode.valueOf(row.mode) }.getOrNull(),
                            score = row.score,
                            createdAt = row.createdAt,
                            correct = row.correct,
                            answered = row.answered,
                        )
                    },
                unlockedBadges = unlocked,
            )
    }

    fun startQuiz(gameMode: GameMode) {
        if (isRunActive || runJob?.isActive == true) return // double tap
        clearRun()
        tries += 1
        activeMode.value = gameMode
        lastMode.value = gameMode
        recordModeJustSet.value = null
        runEpochDay = today()
        analytics.log(Events.QUIZ_STARTED, Params.MODE to gameMode.name)
        appState.value = AppState.Loading
        runJob =
            viewModelScope.launch {
                val wanted = SOLO_QUESTIONS + SPARE_QUESTIONS
                val questions =
                    loadOrEmpty {
                        repository.getSoloQuestions(gameMode, wanted)
                    }
                if (questions.isEmpty()) {
                    appState.value = AppState.Menu
                    return@launch
                }
                spareQuestions.addAll(questions.drop(SOLO_QUESTIONS))
                beginRun(questions.take(SOLO_QUESTIONS))
            }
    }

    fun startDailyRun() {
        if (isRunActive || runJob?.isActive == true) return // double tap
        runJob =
            viewModelScope.launch {
                val epochDay = today()
                val attempt = withContext(Dispatchers.IO) { dailyAttemptDao.forDay(epochDay) }
                if (attempt != null) {
                    refreshDailyLocalState()
                    return@launch
                }
                tries += 1
                resetRunState()
                isNewRecord.value = false
                isDailyRun = true
                isDuelRun = false
                runEpochDay = epochDay
                activeMode.value = GameMode.NORMAL
                val prefetched = prefetchDailyQuestions(epochDay)
                // Usually built while the player was on the Daily screen; only show "Загрузка…"
                // if it's genuinely still running.
                if (!prefetched.isCompleted) appState.value = AppState.Loading
                val questions = loadOrEmpty { prefetched.await() }
                if (questions.isEmpty()) {
                    dailyQuestions = null // failed or empty — rebuild on the next tap
                    isDailyRun = false
                    appState.value = AppState.Daily
                    return@launch
                }
                analytics.log(
                    Events.DAILY_STARTED,
                    Params.STREAK_DAYS to streakDays.intValue,
                )
                beginRun(questions)
            }
    }

    /**
     * Arms the countdown for the current question — at most once per question: ExoPlayer reports
     * STATE_READY again after every rebuffer, and that must not hand the player a fresh 10 s.
     * [question] is the one the reporting player was created for; late callbacks are ignored.
     */
    fun onPlaybackReady(question: QuizQuestion) {
        if ((appState.value as? AppState.Quiz)?.currentQuestion !== question) return
        trackReady.value = true
        trackProblem.value = false
        trackFailuresInRow = 0
        armTimer(question)
    }

    private fun armTimer(question: QuizQuestion) {
        if (timerArmedFor === question || userAnswer.value != null) return
        timerArmedFor = question
        timeRemaining.longValue = maxTimePerQuestion
        resumeTimer()
    }

    /**
     * The track never started. That is not the player's miss: a solo run swaps in another
     * question; if that fails too (so it's the connection), or in a daily/duel, where everyone
     * must get the same tracks, the player is asked what to do.
     */
    fun onPlaybackFailed(
        question: QuizQuestion,
        reason: String,
    ) {
        val state = appState.value as? AppState.Quiz ?: return
        if (state.currentQuestion !== question || trackReady.value || trackProblem.value) return
        trackFailuresInRow += 1
        val spare = if (trackSetFixed || trackFailuresInRow > 1) null else spareQuestions.removeFirstOrNull()
        analytics.log(
            Events.QUIZ_PLAYBACK_ERROR,
            Params.MODE to mode(),
            Params.ERROR_KIND to reason,
            Params.RESULT to if (spare != null) "swapped" else "asked",
        )
        if (spare == null) {
            trackProblem.value = true
            return
        }
        quizQuestions = quizQuestions.toMutableList().also { it[state.currentQuestionIndex] = spare }
        showQuestion(state.currentQuestionIndex)
    }

    fun retryTrack() {
        if (!trackProblem.value) return
        trackProblem.value = false
        trackAttempt.intValue += 1
    }

    /** Daily/duel only: go on with just the poster, on the normal clock. */
    fun playWithoutTrack() {
        if (!trackProblem.value) return
        val question = (appState.value as? AppState.Quiz)?.currentQuestion ?: return
        trackProblem.value = false
        trackReady.value = true
        armTimer(question)
    }

    /** Solo only: end the run here but keep what was earned so far. */
    fun finishWithoutTrack() {
        if (!trackProblem.value) return
        trackProblem.value = false
        if (runMarks.isEmpty()) abortQuiz() else finishRun(endedEarlyVia = "no_track")
    }

    fun onAppBackground() {
        appInBackground = true
        stopTimer()
        newDayJob?.cancel()
    }

    fun onAppForeground() {
        appInBackground = false
        resumeTimer()
        watchForNewDay()
    }

    /** Yesterday's "already played" and streak must not greet the player on a new day. */
    private fun watchForNewDay() {
        newDayJob?.cancel()
        newDayJob =
            viewModelScope.launch {
                while (true) {
                    val shownDay = dailyState.value.epochDay
                    if (shownDay != 0L && shownDay != today()) {
                        refreshMenuStats()
                        prefetchDailyQuestions(today())
                    }
                    val zone = ZoneId.systemDefault()
                    val midnight = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant()
                    delay((midnight.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(0) + 1_000)
                }
            }
    }

    fun askToExit() {
        exitAsked.value = true
        // The daily and the duel are a race on the same tracks, so their clock never stops.
        if (!trackSetFixed) stopTimer()
    }

    fun dismissExit() {
        if (!exitAsked.value) return
        exitAsked.value = false
        if (timerJob?.isActive != true) resumeTimer()
    }

    /** Runs the armed countdown from where it stopped, unless something still holds it. */
    private fun resumeTimer() {
        val question = (appState.value as? AppState.Quiz)?.currentQuestion ?: return
        if (timerArmedFor !== question || userAnswer.value != null) return
        if (appInBackground || pendingRewardedAd.value != null) return
        if (exitAsked.value && !trackSetFixed) return
        runTimer(timeRemaining.longValue)
    }

    private fun runTimer(fromMs: Long) {
        timerJob?.cancel()

        timeRemaining.longValue = fromMs

        val startTime = SystemClock.elapsedRealtime()

        timerJob =
            viewModelScope.launch {
                while (timeRemaining.longValue > 0L) {
                    val elapsed = SystemClock.elapsedRealtime() - startTime
                    timeRemaining.longValue = (fromMs - elapsed).coerceAtLeast(0L)
                    delay(16L)
                }
                onTimeUp()
            }
    }

    private fun stopTimer() {
        timerJob?.cancel()
    }

    private fun onTimeUp() {
        // Don't end the run instantly: park on the question so the correct answer is revealed,
        // and let the "results" button (moveToNextQuestion) finish the run as a miss.
        val state = appState.value as? AppState.Quiz ?: return
        if (userAnswer.value != null) return
        userAnswer.value = TIMED_OUT
        correctInRow.intValue = 0
        runMarks += AnswerMark.WRONG
        if (livesEnabled) lives.intValue = (lives.intValue - 1).coerceAtLeast(0)
        analytics.log(
            Events.QUIZ_ANSWERED,
            Params.MODE to mode(),
            Params.QUESTION_INDEX to state.currentQuestionIndex,
            Params.ANIME to state.currentQuestion.correctAnswer.titleRu,
            Params.CORRECT to false,
            Params.TIME_REMAINING_MS to 0L,
        )
    }

    fun setPosterEnabled(enabled: Boolean) {
        _isPosterEnabled.value = enabled
        viewModelScope.launch { userPrefs.setPosterEnabled(enabled) }
    }

    fun submitAnswer(selectedAnswer: String) {
        val state = appState.value as? AppState.Quiz ?: return
        // Two tiles tapped at once, or a tap racing the timeout: the first outcome stands.
        if (userAnswer.value != null || !trackReady.value) return
        stopTimer()
        userAnswer.value = selectedAnswer
        val isCorrect = selectedAnswer == state.currentQuestion.correctAnswer.titleRu
        val timeRemainingMs = timeRemaining.longValue
        if (isCorrect) {
            // A right answer in the very last second still has to be worth something.
            val basePoints = (timeRemainingMs / 1000L).toInt().coerceAtLeast(1)
            val multiplier = if (isDailyRun) 2 else 1
            lastPoints.intValue = basePoints * multiplier
            score.intValue += lastPoints.intValue
            addCardProgress(state.currentQuestion.correctAnswer.titleRu)
        } else if (livesEnabled) {
            lives.intValue = (lives.intValue - 1).coerceAtLeast(0)
        }
        correctInRow.intValue = if (isCorrect) correctInRow.intValue + 1 else 0
        runMarks += if (isCorrect) AnswerMark.CORRECT else AnswerMark.WRONG
        analytics.log(
            Events.QUIZ_ANSWERED,
            Params.MODE to mode(),
            Params.QUESTION_INDEX to state.currentQuestionIndex,
            Params.ANIME to state.currentQuestion.correctAnswer.titleRu,
            Params.CORRECT to isCorrect,
            Params.TIME_REMAINING_MS to timeRemainingMs,
        )
    }

    /** Kept right away, not at the end of the run: a card is never lost with a game. */
    private fun addCardProgress(title: String) {
        val known = cards.value.firstOrNull { it.title == title }?.correctCount ?: 0
        val card = repository.cardOf(title, known + 1) ?: return
        answeredCard.value = card
        runCards.value = runCards.value.filter { it.title != title } + card
        viewModelScope.launch {
            // A full disk must cost a card's progress, not the game.
            runCatching { withContext(Dispatchers.IO) { repository.addGuess(title) } }
                .onFailure { analytics.log(Events.ERROR, Params.ERROR_KIND to "card_save") }
        }
        if (card.correctCount == AnimeCard.GOAL) {
            analytics.log(
                Events.CARD_OPENED,
                Params.ANIME to title,
                Params.MODE to mode(),
                Params.CARDS_OPEN to cards.value.count { it.isOpen } + 1,
            )
        }
    }

    private fun mode(): String =
        when {
            isDailyRun -> "DAILY"
            isDuelRun -> "DUEL"
            else -> activeMode.value?.name ?: "UNKNOWN"
        }

    fun moveToNextQuestion() {
        val state = appState.value as? AppState.Quiz ?: return
        // A second tap on the button lands on the next, still unanswered question.
        val answer = userAnswer.value ?: return
        if (reviveOffered.value || reviveAdPending.value) return
        val missed = answer != state.currentQuestion.correctAnswer.titleRu
        if (missed && livesEnabled && lives.intValue <= 0) {
            val hasNextQuestion = state.currentQuestionIndex < quizQuestions.size - 1
            // Only offer what can be delivered: without a loaded ad "+1 life" would end the run.
            if (!isDuelRun && !revivedThisRun && hasNextQuestion && ads.isRewardedReady) {
                reviveOffered.value = true
                analytics.log(Events.REVIVE_OFFERED, Params.MODE to mode())
            } else {
                finishRun()
            }
            return
        }
        advanceOrFinish(state)
    }

    /** Out of lives: the player chose to watch a rewarded ad for one more life. */
    fun acceptRevive() {
        if (!reviveOffered.value) return
        reviveOffered.value = false
        reviveAdPending.value = true
    }

    fun declineRevive() {
        if (!reviveOffered.value) return
        reviveOffered.value = false
        finishRun()
    }

    /** Result of the revive rewarded ad: +1 life and continue, or end the run. */
    fun onReviveAdResult(earned: Boolean) {
        if (!reviveAdPending.value) return
        reviveAdPending.value = false
        val state = appState.value as? AppState.Quiz
        if (!earned || state == null) {
            finishRun()
            return
        }
        revivedThisRun = true
        lives.intValue = 1
        analytics.log(Events.REVIVE_USED, Params.MODE to mode())
        advanceOrFinish(state)
    }

    private fun advanceOrFinish(state: AppState.Quiz) {
        if (state.currentQuestionIndex < quizQuestions.size - 1) {
            showQuestion(state.currentQuestionIndex + 1)
        } else {
            finishRun()
        }
    }

    /** [endedEarlyVia] is set when the run stops before its last question by the player's choice. */
    private fun finishRun(endedEarlyVia: String? = null) {
        stopTimer()
        val runDay = runEpochDay
        val finalScore = score.intValue
        val mode = activeMode.value
        val durationMs = SystemClock.elapsedRealtime() - runStartElapsedMs
        if (isDuelRun) {
            finishDuelTurn(finalScore)
            return
        }
        val previousBest = repository.getHighScore()
        // The high score is a solo-mode record; daily runs (2× points) don't count toward it.
        val newRecord = !isDailyRun && finalScore > previousBest
        isNewRecord.value = newRecord
        // Persist here, not on the way back to the menu: "Play again" goes straight to
        // startQuiz() and would otherwise drop the record.
        if (newRecord) {
            repository.setHighScore(finalScore)
            _highScore.intValue = finalScore
        }
        val answeredIndex = (appState.value as? AppState.Quiz)?.currentQuestionIndex ?: 0
        val total = totalQuestionsInRun.intValue
        val outOfLives = livesEnabled && lives.intValue <= 0
        val completed = endedEarlyVia == null && !outOfLives && answeredIndex >= total - 1
        val endedVia = endedEarlyVia ?: if (outOfLives) "out_of_lives" else "complete"
        val correctCount = runMarks.count { it == AnswerMark.CORRECT }
        analytics.log(
            Events.QUIZ_FINISHED,
            Params.MODE to mode(),
            Params.SCORE to finalScore,
            Params.QUESTION_INDEX to answeredIndex,
            Params.CORRECT_COUNT to correctCount,
            Params.TOTAL_QUESTIONS to totalQuestionsInRun.intValue,
            Params.DURATION_MS to durationMs,
            Params.ENDED_VIA to endedVia,
        )
        if (newRecord && finalScore > 0) {
            analytics.log(
                Events.NEW_HIGH_SCORE,
                Params.SCORE to finalScore,
                Params.MODE to (mode?.name ?: "UNKNOWN"),
            )
        }
        recordModeJustSet.value =
            if (!isDailyRun && !isDuelRun && mode != null && finalScore > (bestScoreByMode.value[mode] ?: 0)) {
                mode
            } else {
                recordModeJustSet.value
            }
        if (!isDailyRun && mode != null) {
            bestScoreByMode.value += mode to maxOf(finalScore, bestScoreByMode.value[mode] ?: 0)
        }
        val isDaily = isDailyRun
        resultWasDaily.value = isDaily
        if (!isDaily) ads.onRunFinished()
        // Questions the player actually faced (skips count as faced, not as correct).
        val answeredCount = runMarks.size
        lastRunMarks.value =
            if (isDaily) runMarks + List(total - answeredCount) { AnswerMark.SKIPPED } else runMarks.toList()
        val dailyTitles = if (isDaily) quizQuestions.joinToString(" · ") { it.correctAnswer.titleRu } else ""
        val dailySolved = correctCount >= DAILY_SOLVED_MIN
        // Set before navigating so the result screen's first frame already shows the run's coins;
        // the streak bonus (known only after the async streak update) is added below.
        val perCorrect = if (isDaily) DAILY_COINS_PER_CORRECT else COINS_PER_CORRECT
        val completionBonus = if (!isDaily && completed) RUN_COMPLETE_BONUS else 0
        val baseCoins = correctCount * perCorrect + completionBonus
        lastRunCoins.intValue = baseCoins
        // Home and the Daily tab show the attempt right away, without waiting for the database.
        if (isDaily && dailyState.value.epochDay == runDay) {
            dailyState.value =
                dailyState.value.copy(attempt = DailyAttemptSummary(finalScore, correctCount, total, durationMs))
        }

        if (mode != null) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    runHistoryDao.insert(
                        RunHistoryEntity(
                            mode = if (isDaily) "DAILY" else mode.name,
                            score = finalScore,
                            durationMs = durationMs,
                            dateEpochDay = runDay,
                            correct = correctCount,
                            answered = answeredCount,
                        ),
                    )
                    if (isDaily) {
                        dailyAttemptDao.insert(
                            DailyAttemptEntity(
                                epochDay = runDay,
                                score = finalScore,
                                durationMs = durationMs,
                                correct = dailySolved,
                                trackTitle = dailyTitles,
                                correctCount = correctCount,
                                totalTracks = total,
                            ),
                        )
                    }
                }
                val streakBonus = updateStreak(runDay)
                streakDays.intValue = currentStreak()
                refreshDailyLocalState()
                val earned = baseCoins + streakBonus
                if (earned > 0) {
                    mutateCoins { it + earned }
                    analytics.log(
                        Events.COINS_EARNED,
                        Params.COINS_DELTA to earned,
                        Params.COINS_SOURCE to if (streakBonus > 0) "streak_bonus" else "run",
                    )
                }
                if (streakBonus > 0) {
                    analytics.log(
                        Events.STREAK_MILESTONE,
                        Params.STREAK_DAYS to userPrefs.currentStreakDays.first(),
                    )
                }
                lastRunCoins.intValue = earned
                if (finalScore > 0 && !userPrefs.nameAsked.first()) askName.value = true
                emitRunNotifications(
                    isNewRecord = newRecord,
                    finalScore = finalScore,
                    isDaily = isDaily,
                    streakBonusEarned = streakBonus > 0,
                )
                if (!isDaily && finalScore > 0) {
                    // Don't poison the global leaderboard with brand-new-player 0-scores —
                    // a player who never answered correctly should not appear at all.
                    val name = userPrefs.userName.first()
                    leaderboard.submitScore(name = name, score = finalScore, mode = mode)
                    // The name prompt is open meanwhile: a rename finds no entry to update until
                    // this very submission has created it.
                    val renamed = userPrefs.userName.first()
                    if (renamed != name) leaderboard.updateName(renamed)
                } else if (isDaily) {
                    dailyStats.submitAttempt(
                        epochDay = runDay,
                        score = finalScore,
                        correct = dailySolved,
                    )
                }
            }
        }

        appState.value = AppState.Result
    }

    /** Advances the daily streak; returns the streak-milestone coin bonus (0 unless a new
     *  7-day multiple was just reached today). */
    private suspend fun updateStreak(today: Long): Int {
        val lastPlayed = userPrefs.lastPlayedEpochDay.first()
        val current = userPrefs.currentStreakDays.first()
        val next = nextStreak(current, lastPlayed, today)
        val advanced = next != current
        // Never moves back: after flying west "today" can be a day the streak already counted.
        userPrefs.setStreak(next, if (lastPlayed == today + 1) lastPlayed else today)
        return if (advanced && next > 0 && next % STREAK_BONUS_EVERY == 0) STREAK_BONUS_COINS else 0
    }

    /** Inbox + tray rows for a finished solo/daily run (record, streak milestone, daily done). */
    private suspend fun emitRunNotifications(
        isNewRecord: Boolean,
        finalScore: Int,
        isDaily: Boolean,
        streakBonusEarned: Boolean,
    ) {
        if (isNewRecord) {
            notifications.notify(
                type = NotificationType.NEW_RECORD,
                title = "Новый рекорд! 🏆",
                body = "$finalScore ${plural(finalScore, "очко", "очка", "очков")}. Это твой лучший результат.",
            )
        }
        if (streakBonusEarned) {
            val streak = userPrefs.currentStreakDays.first()
            notifications.notify(
                type = NotificationType.STREAK_MILESTONE,
                title = "Серия $streak дней! 🔥",
                body = "Бонус +$STREAK_BONUS_COINS монет за серию. Так держать!",
            )
        }
        if (isDaily) {
            notifications.notify(
                type = NotificationType.DAILY_DONE,
                title = "Дневной вызов пройден ✅",
                body = "Ты заработал $finalScore очков сегодня. Возвращайся завтра!",
                systemTray = false,
            )
        }
    }

    /**
     * Quit mid-game from the immersive quiz: forfeit — no run recorded, no high score written.
     * The daily is different: its tracks are fixed for the day, so once an answer has been
     * revealed quitting ends the attempt with the current score instead of allowing a replay.
     * A duel round always counts: the opponent is waiting for this player's score.
     */
    fun abortQuiz() {
        if (quitCountsAsAttempt) {
            finishRun(endedEarlyVia = "quit")
            return
        }
        leaveRun()
        appState.value = AppState.Menu
        viewModelScope.launch { refreshMenuStats() }
    }

    val quitCountsAsAttempt: Boolean
        get() = appState.value is AppState.Quiz && (isDuelRun || (isDailyRun && runMarks.isNotEmpty()))

    /** What the "leave the quiz?" dialog says about the run being left. */
    val quitWarning: String
        get() =
            when {
                isDuelRun -> "Раунд закончится: сопернику уйдёт твой текущий счёт."
                quitCountsAsAttempt -> "Дневной вызов даётся один раз в день: засчитаем текущий счёт."
                else -> "Счёт не сохранится. Карточки останутся."
            }

    /** Nothing is lost by leaving now, so leaving a run that can't play needs no second question. */
    val quitIsFree: Boolean
        get() = !isDuelRun && !quitCountsAsAttempt

    private val isRunActive: Boolean
        get() = appState.value is AppState.Quiz || appState.value == AppState.Loading

    /** Ends whatever run is on before another screen opens; the caller sets [appState]. */
    private fun leaveRun() {
        if (quitCountsAsAttempt) {
            finishRun(endedEarlyVia = "quit")
        } else if (isRunActive) {
            analytics.log(
                Events.QUIZ_FORFEITED,
                Params.MODE to mode(),
                Params.QUESTION_INDEX to ((appState.value as? AppState.Quiz)?.currentQuestionIndex ?: 0),
                Params.SCORE to score.intValue,
            )
        }
        clearRun()
    }

    fun resetQuiz() {
        appState.value = AppState.Menu
        clearRun()
        viewModelScope.launch { refreshMenuStats() }
    }

    /** Forgets the run, finished or not. Every way out of a run goes through here. */
    private fun clearRun() {
        runJob?.cancel()
        runJob = null
        duelConnectJob?.cancel()
        duelConnectJob = null
        // Otherwise the Firestore listener keeps streaming after the duel screens are gone.
        stopDuelObserver()
        isDailyRun = false
        isDuelRun = false
        resetRunState()
        isNewRecord.value = false
        quizQuestions = emptyList()
    }

    /** Clears every per-run field. Called at each run start and on every way out of a run. */
    private fun resetRunState() {
        stopTimer()
        score.intValue = 0
        userAnswer.value = null
        questionHintState.value = QuestionHintState()
        timeRemaining.longValue = maxTimePerQuestion
        timerArmedFor = null
        trackReady.value = false
        trackProblem.value = false
        trackFailuresInRow = 0
        spareQuestions.clear()
        pendingRewardedAd.value = null
        lives.intValue = MAX_LIVES
        reviveOffered.value = false
        reviveAdPending.value = false
        revivedThisRun = false
        correctInRow.intValue = 0
        exitAsked.value = false
        runMarks.clear()
        answeredCard.value = null
        runCards.value = emptyList()
    }

    private fun finishDuelTurn(finalScore: Int) {
        val state = duelState.value
        duelState.value = state.copy(phase = DuelPhase.Finished, myScore = finalScore)
        isDuelRun = false
        appState.value = AppState.DuelResult
        analytics.log(
            Events.DUEL_FINISHED,
            Params.SCORE to finalScore,
            Params.DUEL_ROLE to (state.role?.name ?: "UNKNOWN"),
        )
        if (state.code.isNotBlank()) {
            viewModelScope.launch {
                duel.submitScore(
                    code = state.code,
                    isHost = state.role == DuelRole.HOST,
                    score = finalScore,
                )
            }
        }
    }

    companion object {
        /** Sentinel [userAnswer] for a question whose timer ran out. Matches no option. */
        const val TIMED_OUT = ""
        private const val XP_PER_LEVEL = 1000
        const val MAX_LIVES = 3

        /** Screens opened over a tab; "back" returns to the tab they were opened from. */
        private val PUSHED = setOf(AppState.Settings, AppState.Shop, AppState.Collection)
        private const val SOLO_QUESTIONS = 30
        private const val SPARE_QUESTIONS = 5

        // A daily counts as "solved" (shared stats) with at least this many of its tracks right.
        const val DAILY_SOLVED_MIN = 3
        private const val COINS_PER_CORRECT = 5
        private const val DAILY_COINS_PER_CORRECT = 10
        private const val RUN_COMPLETE_BONUS = 25
        private const val STREAK_BONUS_COINS = 50
        private const val STREAK_BONUS_EVERY = 7
        private val MONTHS =
            listOf(
                "января", "февраля", "марта", "апреля", "мая", "июня",
                "июля", "августа", "сентября", "октября", "ноября", "декабря",
            )
        private val WEEKDAYS =
            listOf("понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье")
    }
}
