# Google Play Store Listing — kz.yers.quiz v6.1

For **versionCode 7 / versionName "6.1"**. App is Russian-only by design,
so default locale = `ru-RU`. Optional English fallback included below for users
whose device locale doesn't match `ru` (US users see this on the web Play Store).

Map this document 1-to-1 to:
**Play Console → kz.yers.quiz → Grow → Store presence → Main store listing**.

---

## 1 · App name  (Play Console: "App name", max 30 chars)

```
Угадай аниме по саундтреку
```

26 chars. It is the live name: keep it, the app is first or second for "угадай аниме" and
"угадай аниме по музыке" with it. The brand «Аниме Квиз» goes into the short description.

---

## 2 · Short description  (Play Console: "Short description", max 80 chars)

```
Аниме квиз по музыке: слушай опенинг и угадывай. Дуэли и 5 треков каждый день.
```

---

## 3 · Full description  (Play Console: "Full description", max 4000 chars)

Plain text, copy as is. Every claim below was checked against the 6.1 code and
`info.json` (15 426 tracks, 2 550 titles).

```
Включается трек из аниме. У тебя 10 секунд и 4 варианта ответа. Узнаешь, откуда он?

«Угадай аниме по саундтреку» — это музыкальный квиз по опенингам, эндингам и другим трекам из аниме. В базе больше 15 000 треков из 2500 аниме: от хитов до того, что помнят единицы.

КАК ИГРАТЬ
Слушай трек и выбирай аниме. Чем быстрее ответишь, тем больше очков. После ответа игра покажет, из какого аниме был трек и как он называется.

ЧЕТЫРЕ РЕЖИМА
• Изи: опенинги самых популярных аниме
• Норм: опенинги известных аниме
• Рандом: любой трек из базы
• Шарю: редкие аниме для знатоков
В «Изи» и «Норм» игра начинается с хитов и постепенно становится сложнее. В каждом режиме свой рекорд и три жизни на игру.

ДНЕВНОЙ ВЫЗОВ
Каждый день 5 новых треков, одинаковых для всех игроков. Очки двойные, попытка одна. Играй каждый день: за каждые 7 дней подряд получишь 50 монет.

ДУЭЛЬ С ДРУГОМ
Создай игру и отправь другу код. Вы угадываете одни и те же 10 треков. У кого больше очков, тот победил.

ТОП И ДРУЗЬЯ
Выбери имя и попади в топ-30. Добавь друзей по коду и сравнивай рекорды.

ПОДСКАЗКИ
• 50/50 убирает два неверных варианта
• «Буква» открывает первую букву названия
• «Пропуск» переходит к следующему треку без потери жизни
Подсказки можно купить за монеты, которые ты получаешь в игре, или получить за просмотр рекламы.

УДОБНО ИГРАТЬ
• Можно отключить постеры и угадывать только по звуку
• Крупный шрифт и шрифт для людей с дислексией
• Цвета для дальтоников
• Режим без лишних анимаций

Регистрация не нужна. Для игры нужен интернет. В приложении есть реклама.
```

---

## 4 · Release notes / "What's new" for v6.1  (max 500 chars)

Play Console: **Releases → Production → Edit release → "Release notes"** (per
locale). Russian:

```
• Новый подбор: в «Изи» и «Норм» теперь самые известные аниме, а игра начинается с хитов
• Новый дизайн: крупные ответы и понятная главная
• Если трек не загрузился, жизнь больше не отнимается
• Таймер останавливается, когда приложение свёрнуто
• Выбери имя для топа и дуэлей
• В приглашениях для друзей теперь есть ссылка на игру
• Дневной вызов: исправлены серия и подсчёт попыток
• Игра удобнее на маленьких экранах и с крупным шрифтом
```

---

## 5 · Optional English fallback  (Play Console: "Add language → en-US")

The app UI is Russian-only, but adding an English-locale listing means
non-Russian-locale Android users see meaningful text on the web Play Store
instead of falling back to your developer-account default. The app launches
in Russian regardless.

### Short description (en-US, 80 chars)
```
Guess the anime by its OST. Daily challenge, code-based duels, leaderboard.
```

### Full description (en-US, abridged)
```
🎵 ANIME QUIZ — GUESS BY THE SOUNDTRACK

App is in Russian. UI, content and answer choices are Russian-language.

Listen to the first seconds of an OP, ED or insert and pick the anime. Score
beats the clock — answer faster, score higher.

GAME MODES
• Easy — openings of the best known anime
• Normal — openings of well known anime
• Random — anything from the catalog
• Hardcore — obscure tracks and niche seasons

DAILY CHALLENGE
Same 5 tracks for every player worldwide, every day. Double points. Streak
counter rewards consecutive days.

CODE-BASED DUEL
Generate a 6-character code, share it with a friend, both play the same set
of 10 tracks. Compare scores. No account, no signup.

FRIENDS + LEADERBOARD
Add friends by code, see their best scores next to yours. Global top-30.

HINTS, COINS, ADS
50/50, reveal letter, skip — buy with coins or watch a short rewarded ad.

ACCESSIBILITY
Reduce motion, color-blind safe palette, +20% text scale, Lexend dyslexia
font.

PRIVACY
Anonymous sign-in, no emails or passwords. Device identifiers are used for
gameplay, analytics and ads — see the Data safety section.
```

---

## 6 · Visual assets  ·  what's required, current status, dimensions

These are the Play Console fields under **Graphics**. `python tools/store_images.py` builds the
screenshots and the feature graphic from the raw captures in `store/source/`.

| Field | Required? | Spec | Current state |
|---|---|---|---|
| **App icon** | required | 512×512 PNG, 32-bit, no alpha (web Play Store icon — separate from launcher) | ✅ Live on the store page. |
| **Feature graphic** | required | 1024×500 PNG/JPG, no transparency | ✅ Ready for 6.1: `store/feature_graphic.png`. |
| **Phone screenshots** | required (≥ 2, max 8) | 9:16 or 16:9, each side 320-3840px | ✅ Ready for 6.1 in `store/screenshots/`, see section 7. |
| **7" tablet screenshots** | optional | 16:9 to 9:16, short edge 320-3840px | Skip unless you want broader Play Console favorability. |
| **10" tablet screenshots** | optional | same | Skip — app isn't tablet-adaptive yet. |
| **Promo video** | optional | YouTube URL | Skip. |

### Adaptive launcher icon (separate from the 512×512 Play icon)

Right now `AndroidManifest.xml` has:
```xml
android:icon="@drawable/launch"
android:roundIcon="@drawable/launch"
```
`mipmap-mdpi/`, `mipmap-xhdpi/`, `mipmap-xxhdpi/`, `mipmap-xxxhdpi/` are empty;
`mipmap-anydpi-v26/` is empty. To fix:

1. **Android Studio → File → New → Image Asset → Launcher Icons (Adaptive and
   Legacy)**.
2. Foreground: your icon glyph (transparent PNG/SVG, 108×108 dp content area).
3. Background: solid `QuizColors.tint` (orange) or a halftone-ink swatch.
4. Generate — it populates all five density folders + `mipmap-anydpi-v26/ic_launcher.xml`.
5. In `AndroidManifest.xml`, swap `@drawable/launch` → `@mipmap/ic_launcher` for
   both `android:icon` and `android:roundIcon`.
6. `git rm app/src/main/res/mipmap-hdpi/launch.jpeg` and
   `git rm app/src/main/res/drawable/launch.xml` (or whatever variant exists).
7. Export the SAME foreground+background flattened to 512×512 PNG (no alpha) for
   the Play Console "App icon" field.

---

## 7 · Phone screenshots  (`store/screenshots/`, 1080×1920 PNG)

Upload in this order. The first two do most of the work.

1. `1_quiz.png`: Угадай аниме по треку
2. `2_answer.png`: Узнай, что играло
3. `3_daily.png`: Каждый день 5 новых треков
4. `4_duel.png`: Дуэль с другом по коду
5. `5_modes.png`: 4 режима, от хитов до редких
6. `6_share.png`: Похвастайся результатом

Texts, screenshots and the feature graphic were saved as a draft in Play Console on 2026-12-23.
Send the draft for review together with the 6.1 bundle.

The quiz shots are taken with posters turned off in Settings, on purpose: anime artwork on the
store page is not ours to show.

---

## 8 · Content rating, target audience, data safety

Play Console will refuse a release until each of these is current.

### Content rating questionnaire  (Policy → App content → Content ratings)
- Violence: **No**
- Sexual content: **No**
- Profanity: **No** (Russian song titles only; verify your dataset doesn't
  include 18+ insert songs)
- Drugs/alcohol/tobacco: **No**
- Gambling: **No** (rewarded ads + virtual coins are NOT gambling per Google's
  definition because the coins are non-cashable)
- User-generated content: since 6.1 the app asks players for a name, and everyone sees it in
  the leaderboard and duels. Answer the questions about users seeing each other's content
  accordingly, not with a plain **No**.

Expected rating after submission: **PEGI 3 / ESRB Everyone / IARC 3+**.

### Target audience  (Policy → App content → Target audience)
- Target age: **13+** (because of ads — Google's "Designed for Families"
  program requires no rewarded ads for under-13).
- Children's API usage: **No**.

### Data safety  (Policy → App content → Data safety)

Google Play flags the app when these don't match the SDKs it detects
(Yandex Mobile Ads + bundled AppMetrica, Google Next-Gen ads SDK via Yandex
mediation, Firebase Analytics/Crashlytics/Auth/Firestore). "Ad networks" below
= Yandex and Google. Declare:

| Category | Collected | Shared | Optional? | Purposes |
|---|---|---|---|---|
| Personal info → Name (user-entered nickname, ≤ 24 chars) | Yes | No (shown publicly on leaderboard/duels — that's app functionality, not "sharing") | Yes | App functionality |
| Location → Approximate location (IP-derived, ad networks) | Yes | Yes | No | Advertising, Analytics, Fraud prevention |
| App activity → App interactions | Yes | Yes (ad networks) | No | Analytics, Advertising |
| App info & performance → Crash logs | Yes | No | No | Analytics |
| App info & performance → Diagnostics | Yes | Yes (ad networks) | No | Analytics, Advertising |
| Device or other IDs (Ad ID, App set ID, Firebase installation/app-instance IDs, anonymous Firebase UID, AppMetrica device ID) | Yes | Yes (ad networks) | No | App functionality, Analytics, Advertising, Fraud prevention |

- Data is encrypted in transit: **Yes**.
- Users can request deletion: answer truthfully — today there is no in-app
  deletion path (anonymous docs stay in Firestore).
- **App content → Advertising ID**: "Yes, uses Ad ID" → Advertising, Analytics.

Not collected: email, password, photos, precise location, contacts, calendar,
audio recordings, files.

### Ads declaration  (Policy → App content → Ads)
- **Contains ads: Yes** — rewarded ads (hints) and interstitials between runs,
  served by Yandex Mobile Ads with Google demand via Yandex mediation.
- Ad ID permission is merged into the manifest by the ads SDKs.

### Policy: ads + COPPA  (Policy → App content → Ads → "Are your ads compliant…")
- "Are users under 13 in your target audience": **No** (we target 13+).
- UMP consent is wired in code (`data/ads/AdsConsent.kt`). It only shows once a
  GDPR message is published in AdMob → Privacy & messaging → European regulations.

---

## 9 · After-submission checklist

1. **Promote a closed test track first.** Internal testing (up to 100 testers
   by email) → Closed testing → Production. Each track lets you catch a
   region-specific bug before the public rollout.
2. **Rollout.** 6.1 goes to 100 % at once: it changes the track selection, so 6.0 and 6.1 players get
   different daily and duel tracks. For releases that leave the selection alone, start at 20 %.
3. **Run pre-launch report.** Play Console auto-runs your APK on a fleet of
   real devices. It will catch the A03-class memory issues we've been chasing
   *before* real users see them — see the report after upload.
4. **Watch:**
   - Crashlytics for the new `Prior process exit: low_memory` non-fatals from
     `ExitReasonReporter`.
   - Firebase Analytics → DebugView for live event flow.
   - AdMob → Apps → kz.yers.quiz → eCPM / impressions over the first 48 h.
     New ad units serve test ads + no-fill for up to 48 h before real
     inventory ramps up — don't panic.
5. **Remove your dev device from AdMob test devices.** Play Console → AdMob
   account → Settings (gear) → Test devices — make sure no device IDs are
   pinned there for the production app.
