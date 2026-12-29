package kz.yers.quiz

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kz.yers.quiz.data.ads.AdsConsent
import kz.yers.quiz.data.ads.AdsManager
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params
import kz.yers.quiz.data.diagnostics.ExitReasonReporter
import kz.yers.quiz.model.AppState
import kz.yers.quiz.model.NotificationDestination
import kz.yers.quiz.navigation.AppNavHost
import kz.yers.quiz.ui.theme.QuizAppTheme
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.utils.SoundManager
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    // `internal` so the androidTest source set (StoreScreenshotTest) can drive
    // navigation from outside. Same Gradle module = internal members are visible.
    internal val viewModel: QuizAppViewModel by viewModel()
    private val analytics: Analytics by inject()
    private val ads: AdsManager by inject()

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            analytics.log(Events.NOTIF_PERMISSION_RESULT, Params.GRANTED to granted)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Report any prior process exit (LMK, ANR, crash, etc.) before doing
        // anything else — if we ourselves crash later in onCreate, we still want
        // the previous exit's reason to be in Crashlytics.
        ExitReasonReporter.report(this, analytics)
        SoundManager.init(this)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (savedInstanceState == null) ads.onAppLaunch()
        AdsConsent.gather(this, startAds = ads::initialize)
        // A recreated Activity (rotation, process death) still holds the tapped notification's
        // intent; following it again would throw the player out of their run.
        if (savedInstanceState == null) routeFromIntent(intent)
        setContent {
            QuizApp(viewModel, onFirstGameOver = ::maybeRequestNotificationPermission)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFromIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForeground()
    }

    override fun onResume() {
        super.onResume()
        ads.onHostResumed()
    }

    override fun onPause() {
        super.onPause()
        ads.onHostPaused()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackground()
    }

    override fun onDestroy() {
        super.onDestroy()
        SoundManager.release()
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Honors a notification tap: jump to the inbox, the daily challenge or the cards.
     *  Unknown / missing values are silently ignored — see [NotificationDestination.parse]. */
    private fun routeFromIntent(intent: Intent?) {
        // Reopened from Recents: the system replays the original intent, but nobody tapped anything.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val raw = intent.getStringExtra(NotificationDestination.EXTRA_KEY)
        intent.removeExtra(NotificationDestination.EXTRA_KEY)
        val parsed = NotificationDestination.parse(raw) ?: return
        analytics.log(Events.NOTIF_TRAY_TAPPED, Params.DESTINATION to parsed.name)
        when (parsed) {
            NotificationDestination.INBOX -> viewModel.openNotifications()
            NotificationDestination.DAILY -> viewModel.openDaily()
            NotificationDestination.COLLECTION -> viewModel.openCollectionFromNotification()
        }
    }
}

@Composable
fun QuizApp(
    viewModel: QuizAppViewModel,
    onFirstGameOver: () -> Unit = {},
) {
    val mode by viewModel.activeMode
    val a11y by viewModel.a11y
    val soundEnabled by viewModel.soundEnabled
    // The mode's colour belongs to its run; the rest of the app keeps the brand orange.
    val inRun = viewModel.appState.value.let { it is AppState.Quiz || it == AppState.Loading || it == AppState.Result }
    val tint = mode?.tint?.takeIf { inRun } ?: QuizColors.tint
    LaunchedEffect(soundEnabled) {
        SoundManager.enabled = soundEnabled
    }
    // Reminders make sense only to someone who has played, so the permission is asked on the way
    // from the first result to the menu, not over the very first screen.
    val appState by viewModel.appState
    var sawResult by rememberSaveable { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(appState) {
        if (appState == AppState.Result) sawResult = true
        if (appState == AppState.Menu && sawResult && !asked) {
            asked = true
            onFirstGameOver()
        }
    }
    QuizAppTheme(modeTint = tint, a11y = a11y) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(QuizColors.paper)
                    .windowInsetsPadding(WindowInsets.displayCutout),
        ) {
            AppNavHost(viewModel = viewModel)
        }
    }
}
