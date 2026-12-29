package kz.yers.quiz.ui.composable.scaffold

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.yers.quiz.model.LocalA11y
import kz.yers.quiz.navigation.Routes
import kz.yers.quiz.ui.composable.manga.MangaIcons
import kz.yers.quiz.ui.composable.manga.mangaClickable
import kz.yers.quiz.ui.composable.manga.mangaPressNudge
import kz.yers.quiz.ui.composable.manga.mangaPressShadow
import kz.yers.quiz.ui.composable.manga.rememberMangaPressState
import kz.yers.quiz.ui.theme.QuizColors
import kz.yers.quiz.ui.theme.QuizRadii
import kz.yers.quiz.ui.theme.QuizStrokes
import kz.yers.quiz.ui.theme.RussoOneFamily
import kz.yers.quiz.utils.formatCoins

private enum class Tab { HOME, DAILY, DUEL, TOP, PROFILE }

private val ROOT_ROUTES =
    setOf(Routes.MENU, Routes.DAILY, Routes.DUEL_SETUP, Routes.LEADERBOARD, Routes.PROFILE)

/** Screens that get the pinned bottom navigation (root-level destinations). */
private fun String?.isRootTab(): Boolean = this in ROOT_ROUTES

/** Pushed screens get the scaffold's back+title bar (no bottom nav). */
private fun String?.isPushed(): Boolean =
    this == Routes.SETTINGS || this == Routes.SHOP ||
        this == Routes.NOTIFICATIONS || this == Routes.FRIENDS || this == Routes.COLLECTION

private fun String?.pushedTitle(): String =
    when (this) {
        Routes.SETTINGS -> "НАСТРОЙКИ"
        Routes.SHOP -> "МАГАЗИН ПОДСКАЗОК"
        Routes.NOTIFICATIONS -> "УВЕДОМЛЕНИЯ"
        Routes.FRIENDS -> "ДРУЗЬЯ"
        Routes.COLLECTION -> "КАРТОЧКИ"
        else -> ""
    }

private fun String?.rootTitle(): String =
    when (this) {
        Routes.DAILY -> "ДНЕВНОЙ"
        Routes.DUEL_SETUP -> "ДУЭЛЬ"
        Routes.LEADERBOARD -> "ТОП"
        Routes.PROFILE -> "ПРОФИЛЬ"
        else -> "АНИМЕ КВИЗ!"
    }

private fun String?.activeTab(): Tab? =
    when (this) {
        Routes.MENU -> Tab.HOME
        Routes.DAILY -> Tab.DAILY
        Routes.DUEL_SETUP -> Tab.DUEL
        Routes.LEADERBOARD -> Tab.TOP
        Routes.PROFILE -> Tab.PROFILE
        else -> null
    }

/**
 * Navigation-contract shell. Three archetypes drive the chrome:
 *  - Root tab → one shared top bar (coins, title, inbox, settings) + pinned bottom nav.
 *  - Pushed → back + title bar, no bottom nav (Settings, Shop, Friends, inbox).
 *  - Immersive → no scaffold chrome; the screen owns its own header (Quiz).
 */
@Composable
fun MainScaffold(
    currentRoute: String?,
    coins: Int,
    notifCount: Int,
    onTab: (tabIndex: Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenNotifications: () -> Unit,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Reduce-motion: collapse the chrome show/hide tweens to instant so navigation
    // doesn't slide the bars in/out on every screen change.
    val reduceMotion = LocalA11y.current.reduceMotion
    val enterDur = if (reduceMotion) 0 else 220
    val exitDur = if (reduceMotion) 0 else 200
    val fadeOutDur = if (reduceMotion) 0 else 160
    // The bar slides out with the title it had, not with the next screen's.
    var shownTitle by remember { mutableStateOf(currentRoute.rootTitle()) }
    if (currentRoute.isRootTab()) shownTitle = currentRoute.rootTitle()
    Column(modifier = Modifier.fillMaxSize().background(QuizColors.paper)) {
        AnimatedVisibility(
            visible = currentRoute.isRootTab(),
            enter = expandVertically(animationSpec = tween(enterDur)) + fadeIn(tween(enterDur)),
            exit = shrinkVertically(animationSpec = tween(exitDur)) + fadeOut(tween(fadeOutDur)),
        ) {
            RootTopBar(
                title = shownTitle,
                coins = coins,
                notifCount = notifCount,
                onOpenSettings = onOpenSettings,
                onOpenShop = onOpenShop,
                onOpenNotifications = onOpenNotifications,
            )
        }
        AnimatedVisibility(
            visible = currentRoute.isPushed(),
            enter = expandVertically(animationSpec = tween(enterDur)) + fadeIn(tween(enterDur)),
            exit = shrinkVertically(animationSpec = tween(exitDur)) + fadeOut(tween(fadeOutDur)),
        ) {
            PushedTopBar(title = currentRoute.pushedTitle(), onBack = onBack)
        }
        // On root tabs the bottom bar already clears the system navigation bar.
        val bottomInset = if (currentRoute.isRootTab()) Modifier else Modifier.navigationBarsPadding()
        Box(modifier = Modifier.fillMaxWidth().weight(1f).then(bottomInset)) {
            content()
        }
        AnimatedVisibility(
            visible = currentRoute.isRootTab(),
            enter = expandVertically(animationSpec = tween(enterDur)) + fadeIn(tween(enterDur)),
            exit = shrinkVertically(animationSpec = tween(exitDur)) + fadeOut(tween(fadeOutDur)),
        ) {
            BottomNav(active = currentRoute.activeTab(), onTab = onTab)
        }
    }
}

@Composable
private fun RootTopBar(
    title: String,
    coins: Int,
    notifCount: Int,
    onOpenSettings: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(QuizColors.paper)
                .statusBarsPadding()
                .drawBehind {
                    // Faint diagonal hatching so the manga texture starts at the very top.
                    val step = 30.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            color = QuizColors.ink.copy(alpha = 0.05f),
                            start = Offset(x, size.height),
                            end = Offset(x + size.height, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                        x += step
                    }
                    drawLine(
                        color = QuizColors.ink,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = QuizStrokes.panel.toPx(),
                    )
                }
                .heightIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CoinsPill(coins = coins, onClick = onOpenShop)
        Text(
            text = title,
            modifier = Modifier.weight(1f).rotate(-1f),
            fontFamily = RussoOneFamily,
            fontSize = 19.sp,
            maxLines = 1,
            color = QuizColors.ink,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style =
                TextStyle(
                    shadow =
                        Shadow(
                            color = QuizColors.tint,
                            offset = Offset(3f, 3f),
                            blurRadius = 0f,
                        ),
                ),
        )
        IconBtn(
            icon = MangaIcons.Bell,
            badge = notifCount,
            contentDescription =
                if (notifCount > 0) "Уведомления: $notifCount непрочитанных" else "Уведомления",
            onClick = onOpenNotifications,
        )
        IconBtn(
            icon = MangaIcons.Settings,
            badge = 0,
            contentDescription = "Настройки",
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun PushedTopBar(
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(QuizColors.paper)
                .statusBarsPadding()
                .drawBehind {
                    val step = 30.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            color = QuizColors.ink.copy(alpha = 0.05f),
                            start = Offset(x, size.height),
                            end = Offset(x + size.height, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                        x += step
                    }
                    drawLine(
                        color = QuizColors.ink,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = QuizStrokes.panel.toPx(),
                    )
                }
                .heightIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconBtn(
            icon = MangaIcons.Back,
            badge = 0,
            contentDescription = "Назад",
            onClick = onBack,
        )
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontFamily = RussoOneFamily,
            fontSize = 18.sp,
            letterSpacing = 1.sp,
            color = QuizColors.ink,
        )
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
private fun CoinsPill(
    coins: Int,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(QuizRadii.pill)
    val press = rememberMangaPressState()
    // Outer 48dp container ensures the hit target meets WCAG 2.5.5 even though
    // the visible pill stays at 36dp tall for the chrome density we want.
    Box(modifier = Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier
                    .padding(end = QuizStrokes.regular, bottom = QuizStrokes.regular)
                    .mangaPressShadow(
                        state = press,
                        restingShadow = QuizStrokes.regular,
                        cornerRadius = QuizRadii.pill,
                        pressedShadow = 0.dp,
                    )
                    .height(36.dp)
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(QuizColors.coinLight, QuizColors.coinDeep)))
                    .border(QuizStrokes.regular, QuizColors.ink, shape)
                    .mangaClickable(press, onClick = onClick)
                    .semantics(mergeDescendants = true) { contentDescription = "Монеты: $coins, открыть магазин" }
                    .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = MangaIcons.Coin,
                    // Whole pill is the affordance — the icon is decorative; the Text
                    // below carries the readable label for screen readers.
                    contentDescription = null,
                    tint = QuizColors.ink,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = formatCoins(coins),
                    fontFamily = RussoOneFamily,
                    fontSize = 13.sp,
                    color = QuizColors.ink,
                )
            }
        }
    }
}

@Composable
private fun IconBtn(
    icon: ImageVector,
    badge: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(QuizRadii.button)
    val press = rememberMangaPressState()
    // 48dp hit-rect with a 40dp visual to satisfy WCAG 2.5.5 without redesigning chrome.
    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier
                    .padding(end = QuizStrokes.regular, bottom = QuizStrokes.regular)
                    .mangaPressShadow(
                        state = press,
                        restingShadow = QuizStrokes.regular,
                        cornerRadius = QuizRadii.button,
                        pressedShadow = 0.dp,
                    )
                    .size(40.dp)
                    .clip(shape)
                    .background(Color.White)
                    .border(QuizStrokes.regular, QuizColors.ink, shape)
                    .mangaClickable(press, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = QuizColors.ink,
                modifier = Modifier.size(22.dp),
            )
        }
        if (badge > 0) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(QuizColors.streakFire)
                        .border(1.5.dp, QuizColors.ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badge > 9) "9+" else badge.toString(),
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = QuizColors.ink,
                )
            }
        }
    }
}

private val SPLOTCH =
    listOf(
        0.08f to 0.28f, 0.18f to 0.12f, 0.32f to 0.24f, 0.46f to 0.08f,
        0.60f to 0.22f, 0.74f to 0.10f, 0.88f to 0.26f, 0.96f to 0.18f,
        0.98f to 0.76f, 0.88f to 0.92f, 0.74f to 0.80f, 0.60f to 0.94f,
        0.46f to 0.82f, 0.32f to 0.96f, 0.18f to 0.84f, 0.06f to 0.92f,
    )

@Composable
private fun BottomNav(
    active: Tab?,
    onTab: (tabIndex: Int) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = QuizColors.ink,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = QuizStrokes.panel.toPx(),
                    )
                }
                .background(Color.White)
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
    ) {
        NavItem("Главная", MangaIcons.Home, active == Tab.HOME, Modifier.weight(1f)) { onTab(0) }
        NavItem("Дневной", MangaIcons.Daily, active == Tab.DAILY, Modifier.weight(1f)) { onTab(1) }
        NavItem("Дуэль", MangaIcons.Swords, active == Tab.DUEL, Modifier.weight(1f)) { onTab(2) }
        NavItem("Топ", MangaIcons.Leaderboard, active == Tab.TOP, Modifier.weight(1f)) { onTab(3) }
        NavItem("Профиль", MangaIcons.Profile, active == Tab.PROFILE, Modifier.weight(1f)) { onTab(4) }
    }
}

@Composable
private fun NavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val press = rememberMangaPressState()
    Column(
        modifier =
            modifier
                .selectable(
                    selected = selected,
                    interactionSource = press.interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ).mangaPressNudge(press)
                .drawBehind {
                    if (!selected) return@drawBehind
                    val insetX = 1.dp.toPx()
                    val insetY = 2.dp.toPx()
                    val w = size.width - insetX * 2
                    val h = size.height + insetY * 2
                    val path =
                        Path().apply {
                            SPLOTCH.forEachIndexed { i, (fx, fy) ->
                                val px = insetX + fx * w
                                val py = -insetY + fy * h
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                    drawPath(path = path, color = QuizColors.ink)
                }
                .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else QuizColors.ink,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label.uppercase(),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            color = if (selected) Color.White else QuizColors.ink,
        )
    }
}
