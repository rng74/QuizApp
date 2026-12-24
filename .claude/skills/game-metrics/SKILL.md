---
name: game-metrics
description: Read how the quiz app is doing in Firebase and Play Console and compare releases - retention, answers per game, lost games, ads, installs. Use it when the user asks whether a release helped, why players leave, or what to build next.
---

# Game metrics

Read only: change nothing in the consoles. The repository is public, so report numbers to the user in
chat and never write player counts, revenue or account ids into committed files.

## Where to look

In the user's browser, where they are signed in:

- **Firebase > Analytics > Events:** counts and users per event. The table has several pages, read them all.
- **Firebase > Analytics > Retention:** day 1, day 7 and weekly.
- **Play Console > Statistics and Grow:** installs, removals, store page conversion, countries.
- **Yandex and AdMob:** is the app active, requests against impressions.

Event names are in `data/analytics/Analytics.kt`. Set the same period length for both releases; the period
before 6.1 is 25 November to 22 December 2026. Firebase can show the wrong period after a reload: check the
dates before you copy anything.

`anime`, `correct` and `mode` show up in reports only if they are registered as event-scoped custom
dimensions (Analytics > Custom definitions), and only from the day they were registered.

## What to calculate

| Question | How |
|---|---|
| Is a game too hard? | `quiz_answered` / `quiz_started`, and `revive_offered` / `quiz_finished` (lives ran out) |
| Which anime are too hard? | `quiz_answered` by `anime`: share with `correct` = 1, at least 30 answers each, since 6.1 |
| Do they want another one? | `quiz_started` per user |
| Do they come back? | day 1 and day 7 retention |
| Does the daily work? | `daily_opened` > `daily_started`, by users |
| Do coins matter? | `coins_spent` against `coins_earned`, by users |
| Do ads work? | `ad_impression` against `ad_load_failed`; `hint_ad_requested` > `hint_ad_rewarded` |
| Does the system kill the app? | `app_error` by `error_kind`; it reports exits such as low memory, not only crashes |

## How to read it

- There are few players. Differences of a few points mean nothing; say how many users are behind a number.
- Compare by app version too: some players stay on the old one.
- Emulator runs with an open network and the user's own phone also count.
- End with a decision from `ROADMAP.md` (section 2 has the fork), not with a table, and update that file.
