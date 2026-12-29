---
name: update-popularity
description: Add new anime and tracks to info.json, refresh their popularity from Shikimori, or tune how hard the game modes are. Use it when the catalog misses new anime, tracks were added to the catalog, titles were renamed, players find a mode too hard or too easy, or popularity is out of date.
---

# Popularity and difficulty

`popularity` in `app/src/main/assets/info.json` is how many Shikimori users watched the title, without
"planned". `repo/QuestionPicker.kt` ranks titles by it; the size of each mode's pool is in its constants.
Do not go back to `rating`: it says how much fans like a title, not how many people recognise it.

**Every change here changes the daily challenge and duels.** Players on different app versions get
different tracks, so ship it only with a release, to 100% at once, and tell the user.

**Do not rename a `title_ru` that has shipped.** It is the key of the players' cards (`anime_card` table): a new
name loses their progress. If a rename is needed, add a database migration that renames the rows too.

## New anime

`python tools/add_titles.py --help`. It only adds titles and tracks, and never changes old rows. Check the
matches it prints and the names in `RUSSIAN`: once shipped, a name cannot be changed. Popularity comes
with them, no need to run the refresh below.

## Refresh popularity

1. Preview, about 3 minutes, run it in the background: `python tools/update_popularity.py --cache <temp file> --dry-run`.
   The site allows 90 requests a minute, so never run two downloads at the same time.
2. Read both lists it prints.
   - "Matched by series name": is it the right series?
   - "Not found": a well-known title here is a mistake. Add it to `ALIASES`, or fix a damaged title in
     `info.json` (titles used to lose a leading number: «день» instead of «91 день»).
3. Write: the same command without `--dry-run`. Only `popularity` may differ in the diff.
4. Run `./gradlew :app:testDebugUnitTest --rerun`: without `--rerun` Gradle skips the tests, because it
   does not notice a changed `info.json`. `QuestionPickerTest` runs on the real catalog.
5. Show the user the top of each mode's pool. Numbers alone do not show whether «Изи» is easy.

Wrong options come from titles of similar popularity and never from the same series. Random ones gave
the answer away: the only familiar title was the right one.
