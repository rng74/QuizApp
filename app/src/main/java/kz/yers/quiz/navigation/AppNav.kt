package kz.yers.quiz.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kz.yers.quiz.QuizAppViewModel
import kz.yers.quiz.data.ads.AdsConsent
import kz.yers.quiz.data.ads.AdsManager
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params
import kz.yers.quiz.model.AppState
import kz.yers.quiz.model.GameMode
import kz.yers.quiz.ui.composable.PlayerNameDialog
import kz.yers.quiz.ui.composable.hints.findActivity
import kz.yers.quiz.ui.composable.scaffold.MainScaffold
import kz.yers.quiz.ui.composable.screen.CollectionScreen
import kz.yers.quiz.ui.composable.screen.DailyChallengeScreen
import kz.yers.quiz.ui.composable.screen.DuelHandoffScreen
import kz.yers.quiz.ui.composable.screen.DuelResultScreen
import kz.yers.quiz.ui.composable.screen.DuelSetupScreen
import kz.yers.quiz.ui.composable.screen.FriendsScreen
import kz.yers.quiz.ui.composable.screen.GameModeMenuScreen
import kz.yers.quiz.ui.composable.screen.HintShopScreen
import kz.yers.quiz.ui.composable.screen.LeaderboardScreen
import kz.yers.quiz.ui.composable.screen.LoadingScreen
import kz.yers.quiz.ui.composable.screen.NotificationInboxScreen
import kz.yers.quiz.ui.composable.screen.OnboardingScreen
import kz.yers.quiz.ui.composable.screen.ProfileScreen
import kz.yers.quiz.ui.composable.screen.QuizScreen
import kz.yers.quiz.ui.composable.screen.ResultScreen
import kz.yers.quiz.ui.composable.screen.SettingsActions
import kz.yers.quiz.ui.composable.screen.SettingsScreen
import kz.yers.quiz.ui.theme.QuizColors
import org.koin.compose.koinInject

@Composable
fun AppNavHost(
    viewModel: QuizAppViewModel,
    navController: NavHostController = rememberNavController(),
) {
    val appState by viewModel.appState
    val needsOnboarding by viewModel.needsOnboarding
    val onboardingResolved by viewModel.onboardingResolved

    // System-back semantics per the navigation contract:
    //  - Home (Menu): not handled → default → exit app.
    //  - Other root tabs + Settings: → Home.
    //  - Quiz: handled inside QuizScreen (forfeit confirm).
    //  - Loading/Result/Duel transient: → sensible parent.
    // Between-run interstitial: shown (if the frequency cap allows) as the player leaves the
    // result screen, never on top of it — the score reveal stays uninterrupted.
    val ads: AdsManager = koinInject()
    val hostActivity = LocalContext.current.findActivity()
    val leaveResult: (() -> Unit) -> Unit = { next ->
        // A notification tapped over the ad may already have opened another screen.
        val leave = { if (viewModel.appState.value == AppState.Result) next() }
        if (hostActivity == null) leave() else ads.maybeShowInterstitial(hostActivity, leave)
    }

    // The duel lobby and result, like the quiz, ask before leaving.
    val asksItself = appState is AppState.Quiz || appState == AppState.DuelHandoff || appState == AppState.DuelResult
    BackHandler(enabled = appState != AppState.Menu && !asksItself) {
        when (appState) {
            AppState.Loading -> viewModel.abortQuiz()
            AppState.Result -> leaveResult(viewModel::resetQuiz)
            else -> viewModel.closePushed()
        }
    }

    val currentRoute by navController.currentBackStackEntryAsState()
    val analytics: Analytics = koinInject()

    // Fire screen_view exactly once per route change. Firebase keys engagement
    // time + bounce off this; not deduping would inflate counts on recomposition.
    LaunchedEffect(currentRoute?.destination?.route) {
        currentRoute?.destination?.route?.let { route ->
            analytics.screenView(route)
        }
    }

    // Otherwise Home flashes before the onboarding, and rearranges itself for a returning player.
    if (!onboardingResolved) {
        Box(Modifier.fillMaxSize().background(QuizColors.paper))
        return
    }
    val startRoute = rememberSaveable { if (needsOnboarding) Routes.ONBOARDING else Routes.MENU }

    // Below the gate on purpose: it must never run before NavHost has set the graph.
    LaunchedEffect(needsOnboarding, appState) {
        val target =
            when {
                needsOnboarding -> Routes.ONBOARDING
                else ->
                    when (appState) {
                        AppState.Menu -> Routes.MENU
                        AppState.Loading -> Routes.LOADING
                        is AppState.Quiz -> Routes.QUIZ
                        AppState.Result -> Routes.RESULT
                        AppState.Daily -> Routes.DAILY
                        AppState.Profile -> Routes.PROFILE
                        AppState.Leaderboard -> Routes.LEADERBOARD
                        AppState.Settings -> Routes.SETTINGS
                        AppState.Notifications -> Routes.NOTIFICATIONS
                        AppState.Friends -> Routes.FRIENDS
                        AppState.Collection -> Routes.COLLECTION
                        AppState.Shop -> Routes.SHOP
                        AppState.DuelSetup -> Routes.DUEL_SETUP
                        AppState.DuelHandoff -> Routes.DUEL_HANDOFF
                        AppState.DuelResult -> Routes.DUEL_RESULT
                    }
            }
        if (navController.currentDestination?.route != target) {
            navController.navigate(target) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    MainScaffold(
        currentRoute = currentRoute?.destination?.route,
        coins = viewModel.coins.intValue,
        notifCount = viewModel.unreadCount.intValue,
        onTab = { index ->
            when (index) {
                0 -> viewModel.backToMenu()
                1 -> viewModel.openDaily()
                2 -> viewModel.openDuelSetup()
                3 -> viewModel.openLeaderboard()
                4 -> viewModel.openProfile()
            }
        },
        onOpenSettings = viewModel::openSettings,
        onOpenShop = viewModel::openShop,
        onOpenNotifications = viewModel::openNotifications,
        onBack = viewModel::onBarBack,
    ) {
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(160)) },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onPlay = { viewModel.completeOnboarding(play = true) },
                    onSkip = { viewModel.completeOnboarding(play = false) },
                )
            }
            composable(Routes.MENU) {
                GameModeMenuScreen(
                    streakDays = viewModel.streakDays.intValue,
                    bestScoreByMode = viewModel.bestScoreByMode.value,
                    recordModeJustSet = viewModel.recordModeJustSet.value,
                    dailyStats = viewModel.dailyState.value.liveStats,
                    dailyAttempt = viewModel.dailyState.value.attempt,
                    playedToday = viewModel.dailyState.value.let { it.epochDay != 0L && it.lastPlayedDay >= it.epochDay },
                    onGameModeSelected = viewModel::startQuiz,
                    lastMode = viewModel.lastMode.value,
                    onPlayDaily = viewModel::startDailyRun,
                    onOpenDaily = viewModel::openDaily,
                    onOpenDuel = viewModel::openDuelSetup,
                    cards = viewModel.cards.value,
                    onOpenCards = viewModel::openCollection,
                )
            }
            composable(Routes.LEADERBOARD) {
                LeaderboardScreen(
                    state = viewModel.leaderboardState.value,
                    selectedMode = viewModel.leaderboardMode.value,
                    onSelectMode = viewModel::selectLeaderboardMode,
                    onRetry = viewModel::loadLeaderboard,
                    onPlay = viewModel::startQuiz,
                )
            }
            composable(Routes.LOADING) {
                LoadingScreen(modeTint = viewModel.activeMode.value?.tint)
            }
            composable(Routes.QUIZ) {
                val state = appState as? AppState.Quiz ?: return@composable
                val userAnswer by viewModel.userAnswer
                val timeRemaining by viewModel.timeRemaining
                val score by viewModel.score
                val isPosterEnabled by viewModel.isPosterEnabled
                val totalQuestions by viewModel.totalQuestionsInRun
                val hintInventory by viewModel.hintInventory
                val questionHintState by viewModel.questionHintState
                val pendingAd by viewModel.pendingRewardedAd
                QuizScreen(
                    question = state.currentQuestion,
                    userAnswer = userAnswer,
                    timeRemaining = timeRemaining,
                    maxTime = viewModel.maxTimePerQuestion,
                    score = score,
                    questionNumber = state.currentQuestionIndex + 1,
                    correctInRow = viewModel.correctInRow.intValue,
                    lastPoints = viewModel.lastPoints.intValue,
                    answeredCard = viewModel.answeredCard.value,
                    totalQuestions = totalQuestions,
                    modeTint = viewModel.activeMode.value?.tint,
                    isPosterEnabled = isPosterEnabled,
                    hintsAvailable = viewModel.hintsAvailableForCurrentRun,
                    hintInventory = hintInventory,
                    questionHintState = questionHintState,
                    pendingAdType = pendingAd,
                    lives = if (viewModel.livesEnabled) viewModel.lives.intValue else null,
                    maxLives = QuizAppViewModel.MAX_LIVES,
                    reviveOffered = viewModel.reviveOffered.value,
                    reviveAdPending = viewModel.reviveAdPending.value,
                    onAcceptRevive = viewModel::acceptRevive,
                    onDeclineRevive = viewModel::declineRevive,
                    onReviveAdResult = viewModel::onReviveAdResult,
                    onAnswerSelected = viewModel::submitAnswer,
                    onNextQuestion = viewModel::moveToNextQuestion,
                    onPlaybackReady = viewModel::onPlaybackReady,
                    onPlaybackFailed = viewModel::onPlaybackFailed,
                    trackReady = viewModel.trackReady.value,
                    trackProblem = viewModel.trackProblem.value,
                    trackAttempt = viewModel.trackAttempt.intValue,
                    trackSetFixed = viewModel.trackSetFixed,
                    onRetryTrack = viewModel::retryTrack,
                    onPlayWithoutTrack = viewModel::playWithoutTrack,
                    onFinishWithoutTrack = viewModel::finishWithoutTrack,
                    quitWarning = viewModel.quitWarning,
                    quitIsFree = viewModel.quitIsFree,
                    exitAsked = viewModel.exitAsked.value,
                    onAskExit = viewModel::askToExit,
                    onDismissExit = viewModel::dismissExit,
                    onUseHint = viewModel::useHint,
                    onRequestAd = viewModel::requestRewardedAd,
                    onAdComplete = viewModel::completeRewardedAd,
                    onAdCancel = viewModel::cancelRewardedAd,
                    onClose = viewModel::abortQuiz,
                )
            }
            composable(Routes.RESULT) {
                ResultScreen(
                    score = viewModel.score.intValue,
                    modeTint = viewModel.activeMode.value?.tint,
                    modeDisplayName = viewModel.activeMode.value?.shortLabel,
                    modeBest = viewModel.activeMode.value?.let { viewModel.bestScoreByMode.value[it] } ?: 0,
                    isModeRecord = viewModel.recordModeJustSet.value != null,
                    streakDays = viewModel.streakDays.intValue,
                    isNewRecord = viewModel.isNewRecord.value,
                    isDaily = viewModel.resultWasDaily.value,
                    coinsEarned = viewModel.lastRunCoins.intValue,
                    marks = viewModel.lastRunMarks.value,
                    cards = viewModel.runCards.value,
                    onShared = { kind ->
                        analytics.log(
                            Events.SHARE_RESULT,
                            Params.SHARE_KIND to kind,
                            Params.SOURCE to if (viewModel.resultWasDaily.value) "daily" else "result",
                        )
                    },
                    // Ask at a good moment, and only someone who has played a few games.
                    needToAskReview = viewModel.tries >= 3 && viewModel.isNewRecord.value,
                    onReviewSuccess = {},
                    onRestart = { leaveResult(viewModel::resetQuiz) },
                    onPlayAgain = {
                        leaveResult {
                            val mode = viewModel.activeMode.value
                            if (mode != null) viewModel.startQuiz(mode) else viewModel.resetQuiz()
                        }
                    },
                )
                if (viewModel.askName.value) {
                    PlayerNameDialog(
                        currentName = viewModel.userName.value,
                        onSave = viewModel::saveUserName,
                        onDismiss = viewModel::dismissNamePrompt,
                    )
                }
            }
            composable(Routes.DAILY) {
                val state by viewModel.dailyState
                DailyChallengeScreen(
                    state = state,
                    onPlay = viewModel::startDailyRun,
                )
            }
            composable(Routes.PROFILE) {
                val state by viewModel.profileState
                var editName by rememberSaveable { mutableStateOf(false) }
                ProfileScreen(
                    state = state,
                    onPlay = viewModel::backToMenu,
                    onOpenFriends = viewModel::openFriends,
                    cards = viewModel.cards.value,
                    onOpenCards = viewModel::openCollection,
                    onEditName = { editName = true },
                )
                if (editName) {
                    PlayerNameDialog(
                        currentName = viewModel.userName.value,
                        onSave = {
                            viewModel.saveUserName(it)
                            editName = false
                        },
                        onDismiss = { editName = false },
                    )
                }
            }
            composable(Routes.COLLECTION) {
                CollectionScreen(
                    cards = viewModel.cards.value,
                    titlesByRarity = viewModel.titlesByRarity.value,
                    onPlay = { viewModel.startQuiz(viewModel.lastMode.value ?: GameMode.EASY) },
                )
            }
            composable(Routes.FRIENDS) {
                FriendsScreen(
                    myCode = viewModel.myFriendCode.value,
                    friends = viewModel.friendsList.value,
                    loading = viewModel.friendsLoading.value,
                    myBestScore = viewModel.highScore.value,
                    addStatus = viewModel.addFriendStatus.value,
                    onAddFriend = viewModel::addFriend,
                    onRemoveFriend = viewModel::removeFriend,
                    onClearStatus = viewModel::clearAddFriendStatus,
                    onCodeShared = { analytics.log(Events.FRIEND_CODE_SHARED) },
                )
            }
            composable(Routes.DUEL_SETUP) {
                val state by viewModel.duelState
                DuelSetupScreen(
                    state = state,
                    onCreate = viewModel::createDuel,
                    onJoin = viewModel::joinDuel,
                )
            }
            composable(Routes.DUEL_HANDOFF) {
                val state by viewModel.duelState
                DuelHandoffScreen(
                    state = state,
                    onStart = viewModel::startDuelRound,
                    onExit = viewModel::exitDuel,
                    onCodeShared = { analytics.log(Events.DUEL_CODE_SHARED) },
                )
            }
            composable(Routes.DUEL_RESULT) {
                val state by viewModel.duelState
                DuelResultScreen(
                    state = state,
                    onPlayAgain = viewModel::openDuelSetup,
                    onExit = viewModel::exitDuel,
                )
            }
            composable(Routes.SETTINGS) {
                val settingsCtx = androidx.compose.ui.platform.LocalContext.current
                val a11y by viewModel.a11y
                val isPosterEnabled by viewModel.isPosterEnabled
                val soundEnabled by viewModel.soundEnabled
                var editName by rememberSaveable { mutableStateOf(false) }
                SettingsScreen(
                    isPosterEnabled = isPosterEnabled,
                    soundEnabled = soundEnabled,
                    a11y = a11y,
                    actions =
                        SettingsActions(
                            onEditName = { editName = true },
                            onPosterToggle = viewModel::setPosterEnabled,
                            onSoundToggle = viewModel::setSoundEnabled,
                            onReduceMotionToggle = viewModel::setReduceMotion,
                            onColorBlindToggle = viewModel::setColorBlindSafe,
                            onLargerTextToggle = viewModel::setLargerText,
                            onDyslexiaToggle = viewModel::setDyslexiaFont,
                            onReplayTutorial = viewModel::replayTutorial,
                            onResetHighScore = viewModel::resetHighScore,
                            onPrivacyOptions = {
                                (settingsCtx as? android.app.Activity)?.let(AdsConsent::showPrivacyOptions)
                            },
                        ),
                    userName = viewModel.userName.value,
                    showPrivacyOptions = AdsConsent.privacyOptionsRequired(settingsCtx),
                )
                if (editName) {
                    PlayerNameDialog(
                        currentName = viewModel.userName.value,
                        onSave = {
                            viewModel.saveUserName(it)
                            editName = false
                        },
                        onDismiss = { editName = false },
                    )
                }
            }
            composable(Routes.NOTIFICATIONS) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                // Android 13+ runtime permission. We probe at every screen entry
                // (cheap) so toggling system settings outside the app reflects
                // back instantly on return.
                val denied =
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            ctx,
                            android.Manifest.permission.POST_NOTIFICATIONS,
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                NotificationInboxScreen(
                    notifications = viewModel.notificationsList.value,
                    showPermissionBanner = denied,
                    onOpenSystemSettings = {
                        analytics.log(Events.NOTIF_SETTINGS_OPENED)
                        val intent =
                            android.content.Intent(
                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                            ).apply {
                                putExtra(
                                    android.provider.Settings.EXTRA_APP_PACKAGE,
                                    ctx.packageName,
                                )
                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        runCatching { ctx.startActivity(intent) }
                    },
                )
            }
            composable(Routes.SHOP) {
                HintShopScreen(
                    coins = viewModel.coins.intValue,
                    inventory = viewModel.hintInventory.value,
                    pendingAdType = viewModel.pendingRewardedAd.value,
                    onBuyWithCoins = viewModel::buyHintWithCoins,
                    onWatchAd = viewModel::requestRewardedAd,
                    onAdReward = viewModel::completeRewardedAd,
                    onAdDismiss = viewModel::cancelRewardedAd,
                )
            }
        }
    }
}
