package kz.yers.quiz.data.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.edit
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.common.YandexAds
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader
import com.yandex.mobile.ads.rewarded.Reward
import com.yandex.mobile.ads.rewarded.RewardedAd
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener
import com.yandex.mobile.ads.rewarded.RewardedAdLoader
import kz.yers.quiz.BuildConfig
import kz.yers.quiz.data.analytics.Analytics
import kz.yers.quiz.data.analytics.Events
import kz.yers.quiz.data.analytics.Params

/**
 * Single owner of the ad stack: Yandex Mobile Ads SDK with Yandex mediation (Google/AdMob demand
 * arrives through the mediation adapter — the app never calls Google's ads SDK directly).
 *
 * One rewarded and one interstitial ad are kept preloaded so a tap shows an ad immediately
 * instead of a spinner. All calls happen on the main thread (SDK callbacks are main-thread too).
 */
class AdsManager(
    context: Context,
    private val analytics: Analytics,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("ads_prefs", Context.MODE_PRIVATE)
    private val policy = InterstitialPolicy(runsSinceLast = prefs.getInt(KEY_RUNS_SINCE_AD, 0))
    private val handler = Handler(Looper.getMainLooper())

    private var initialized = false
    private var rewardedLoader: RewardedAdLoader? = null
    private var interstitialLoader: InterstitialAdLoader? = null
    private var rewarded: RewardedAd? = null
    private var interstitial: InterstitialAd? = null
    private var rewardedLoading = false
    private var interstitialLoading = false
    private var interstitialShowing = false

    /** A rewarded request that arrived before an ad was ready; told whether it is now. */
    private var pendingRewardedShow: ((loaded: RewardedAd?) -> Unit)? = null
    private val rewardedWaitTimeout = Runnable { resolvePendingRewarded(null) }

    /** Receives the outcome of the rewarded ad. Outlives a recreated Activity's first caller. */
    private var rewardedCallback: ((RewardedResult) -> Unit)? = null

    /** From the moment a rewarded ad is asked to open until it is over. */
    var rewardedShowing = false
        private set

    /** Closes out an ad that was shown but whose "dismissed" callback hasn't arrived. */
    private var finishShownAd: (() -> Unit)? = null

    private var hostResumed = false
    private val rewardedRetry = LoadRetry { loadRewarded() }
    private val interstitialRetry = LoadRetry { loadInterstitial() }

    /** Reloads after failures with a growing pause, and only while the app is on screen. */
    private inner class LoadRetry(private val load: () -> Unit) {
        private var failures = 0
        private var scheduled = false
        private val fire =
            Runnable {
                scheduled = false
                if (hostResumed) load()
            }

        fun onFailed(
            format: String,
            error: AdRequestError,
        ) {
            failures += 1
            // One event per streak of failures, or retries would drown everything else.
            if (failures == 1) logLoadFailure(format, error)
            handler.removeCallbacks(fire)
            handler.postDelayed(fire, adRetryDelayMs(failures))
            scheduled = true
        }

        fun onLoaded() {
            failures = 0
            scheduled = false
            handler.removeCallbacks(fire)
        }

        /** Loads now unless a retry is already waiting for its turn. */
        fun loadIfDue() {
            if (!scheduled) load()
        }
    }

    /** A rewarded ad is loaded, so a reward can be promised to the player. */
    val isRewardedReady: Boolean get() = rewarded != null

    fun onHostResumed() {
        hostResumed = true
        rewardedRetry.loadIfDue()
        interstitialRetry.loadIfDue()
        // The game is back on screen, so the ad is gone. Normally its callback has fired by now;
        // if the SDK lost it, don't leave the player stuck behind it.
        finishShownAd?.let { finish ->
            handler.postDelayed({ if (hostResumed && finishShownAd === finish) finish() }, LOST_CALLBACK_MS)
        }
    }

    fun onHostPaused() {
        hostResumed = false
    }

    private var launchCount: Int = prefs.getInt(KEY_LAUNCHES, 0)

    /** Call once per cold start (not on rotation). */
    fun onAppLaunch() {
        launchCount += 1
        prefs.edit { putInt(KEY_LAUNCHES, launchCount) }
    }

    /**
     * Initializes the SDK. Must only be called once consent allows ads ([AdsConsent]); the UMP
     * TCF strings it stores are read by the Yandex SDK and passed on to mediated networks.
     */
    fun initialize() {
        if (initialized) return
        initialized = true
        if (BuildConfig.DEBUG) YandexAds.enableLogging(true)
        YandexAds.initialize(appContext) {
            rewardedLoader = RewardedAdLoader(appContext)
            interstitialLoader = InterstitialAdLoader(appContext)
            loadRewarded()
            loadInterstitial()
        }
    }

    // region Rewarded

    private fun loadRewarded() {
        val loader = rewardedLoader ?: return
        if (rewarded != null || rewardedLoading) return
        rewardedLoading = true
        loader.loadAd(
            AdRequest.Builder(AdUnits.REWARDED).build(),
            object : RewardedAdLoadListener {
                override fun onAdLoaded(rewarded: RewardedAd) {
                    rewardedLoading = false
                    this@AdsManager.rewarded = rewarded
                    rewardedRetry.onLoaded()
                    resolvePendingRewarded(rewarded)
                }

                override fun onAdFailedToLoad(error: AdRequestError) {
                    rewardedLoading = false
                    rewardedRetry.onFailed("rewarded", error)
                    resolvePendingRewarded(null)
                }
            },
        )
    }

    enum class RewardedResult { EARNED, CLOSED_EARLY, UNAVAILABLE }

    /**
     * Shows a rewarded ad; [onResult] is invoked exactly once. If nothing is preloaded yet,
     * waits a few seconds for the load (the caller shows a spinner meanwhile). If an ad is already
     * on screen — the Activity was recreated under it — the new caller just takes over its result.
     */
    fun showRewarded(
        activity: Activity,
        placement: String,
        onResult: (RewardedResult) -> Unit,
    ) {
        rewardedCallback = onResult
        if (rewardedShowing) return
        val ad = rewarded
        if (ad == null) {
            if (!initialized || rewardedLoader == null) {
                deliverRewarded(RewardedResult.UNAVAILABLE)
                return
            }
            pendingRewardedShow = { loaded ->
                if (loaded == null) {
                    deliverRewarded(RewardedResult.UNAVAILABLE)
                } else {
                    present(activity, placement, loaded)
                }
            }
            handler.postDelayed(rewardedWaitTimeout, REWARDED_WAIT_MS)
            loadRewarded()
            return
        }
        present(activity, placement, ad)
    }

    private fun resolvePendingRewarded(loaded: RewardedAd?) {
        handler.removeCallbacks(rewardedWaitTimeout)
        val pending = pendingRewardedShow ?: return
        pendingRewardedShow = null
        pending(loaded)
    }

    private fun deliverRewarded(result: RewardedResult) {
        val callback = rewardedCallback
        rewardedCallback = null
        callback?.invoke(result)
    }

    /** Drops a waiting [showRewarded] request (e.g. the screen went away). */
    fun cancelPendingRewarded() {
        handler.removeCallbacks(rewardedWaitTimeout)
        pendingRewardedShow = null
        if (!rewardedShowing) rewardedCallback = null
    }

    private fun present(
        activity: Activity,
        placement: String,
        ad: RewardedAd,
    ) {
        rewarded = null
        rewardedShowing = true
        var earned = false
        var shown = false
        var finished = false
        val finish = { value: RewardedResult ->
            if (!finished) {
                finished = true
                rewardedShowing = false
                finishShownAd = null
                deliverRewarded(value)
                rewardedRetry.loadIfDue()
            }
        }
        val finishByReward = { finish(if (earned) RewardedResult.EARNED else RewardedResult.CLOSED_EARLY) }
        ad.setAdEventListener(
            object : RewardedAdEventListener {
                override fun onAdShown() {
                    shown = true
                    if (!finished) finishShownAd = finishByReward
                    policy.onRewardedShown(SystemClock.elapsedRealtime())
                }

                override fun onAdFailedToShow(adError: AdError) {
                    finish(RewardedResult.UNAVAILABLE)
                }

                override fun onAdDismissed() {
                    finishByReward()
                }

                override fun onAdClicked() = Unit

                override fun onAdImpression(impressionData: ImpressionData?) {
                    logImpression("rewarded", placement, impressionData)
                }

                override fun onRewarded(reward: Reward) {
                    earned = true
                }
            },
        )
        ad.show(activity)
        handler.postDelayed({
            // Not resumed: something did open over the game, so wait until the player is back.
            if (!shown && !finished) {
                if (hostResumed) finish(RewardedResult.UNAVAILABLE) else finishShownAd = finishByReward
            }
        }, SHOW_TIMEOUT_MS)
    }

    // endregion

    // region Interstitial

    private fun loadInterstitial() {
        val loader = interstitialLoader ?: return
        if (interstitial != null || interstitialLoading) return
        interstitialLoading = true
        loader.loadAd(
            AdRequest.Builder(AdUnits.INTERSTITIAL).build(),
            object : InterstitialAdLoadListener {
                override fun onAdLoaded(interstitialAd: InterstitialAd) {
                    interstitialLoading = false
                    interstitial = interstitialAd
                    interstitialRetry.onLoaded()
                }

                override fun onAdFailedToLoad(error: AdRequestError) {
                    interstitialLoading = false
                    interstitialRetry.onFailed("interstitial", error)
                }
            },
        )
    }

    /** Solo run finished — counts toward the interstitial cadence. */
    fun onRunFinished() {
        policy.onRunFinished()
        saveRunsSinceAd()
    }

    /**
     * Shows a between-runs interstitial if the frequency cap allows and one is loaded, then calls
     * [onDone] (always, exactly once — immediately when no ad is shown).
     */
    fun maybeShowInterstitial(
        activity: Activity,
        onDone: () -> Unit,
    ) {
        // A second tap while the ad is opening must not navigate underneath it (and then again
        // on dismiss) — drop it; the first call's onDone will fire.
        if (interstitialShowing) return
        val now = SystemClock.elapsedRealtime()
        val ad = interstitial
        if (ad == null || !policy.shouldShow(now, launchCount)) {
            interstitialRetry.loadIfDue()
            onDone()
            return
        }
        interstitial = null
        interstitialShowing = true
        var shown = false
        var finished = false
        val finish = {
            if (!finished) {
                finished = true
                interstitialShowing = false
                finishShownAd = null
                onDone()
                interstitialRetry.loadIfDue()
            }
        }
        ad.setAdEventListener(
            object : InterstitialAdEventListener {
                override fun onAdShown() {
                    shown = true
                    if (!finished) finishShownAd = finish
                    policy.onInterstitialShown(SystemClock.elapsedRealtime())
                    saveRunsSinceAd()
                }

                override fun onAdFailedToShow(adError: AdError) = finish()

                override fun onAdDismissed() = finish()

                override fun onAdClicked() = Unit

                override fun onAdImpression(impressionData: ImpressionData?) {
                    logImpression("interstitial", "after_run", impressionData)
                }
            },
        )
        ad.show(activity)
        handler.postDelayed({
            if (!shown && !finished) {
                if (hostResumed) finish() else finishShownAd = finish
            }
        }, SHOW_TIMEOUT_MS)
    }

    // endregion

    private fun saveRunsSinceAd() {
        prefs.edit { putInt(KEY_RUNS_SINCE_AD, policy.runsSinceLast) }
    }

    private fun logImpression(
        format: String,
        placement: String,
        data: ImpressionData?,
    ) {
        val revenue = parseAdRevenue(data?.rawData)
        analytics.log(
            Events.AD_IMPRESSION,
            Params.AD_FORMAT to format,
            Params.AD_PLACEMENT to placement,
            Params.AD_PLATFORM to "yandex",
            Params.AD_SOURCE to revenue.network,
            Params.AD_PRECISION to revenue.precision,
            Params.REVENUE to revenue.usd,
            Params.CURRENCY to revenue.usd?.let { "USD" },
        )
    }

    private fun logLoadFailure(
        format: String,
        error: AdRequestError,
    ) {
        analytics.log(
            Events.AD_LOAD_FAILED,
            Params.AD_FORMAT to format,
            Params.ERROR_KIND to error.code.toString(),
            Params.ERROR_MESSAGE to error.description,
        )
    }

    private companion object {
        const val KEY_LAUNCHES = "launchCount"
        const val KEY_RUNS_SINCE_AD = "runsSinceInterstitial"

        /** How long a player who asked for a reward waits for an ad to load. */
        const val REWARDED_WAIT_MS = 8_000L

        /** An ad that hasn't appeared by now is treated as failed. */
        const val SHOW_TIMEOUT_MS = 5_000L
        const val LOST_CALLBACK_MS = 1_500L
    }
}
