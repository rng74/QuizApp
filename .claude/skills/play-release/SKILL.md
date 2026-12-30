---
name: play-release
description: Prepare a release of the quiz app for Google Play - version, checks, store texts, screenshots, and a draft of the store page in Play Console. Use it when the user wants to release a version, update the Play listing, or refresh the store screenshots.
---

# Release to Google Play

The signing key is not in the repository. The user builds and signs the bundle themselves in
Android Studio (Build > Generate Signed App Bundle). Never ask for the key password.

## 1. Code

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run `./gradlew :app:testDebugUnitTest`, then `./gradlew :app:assembleRelease` (about 3 minutes, in the background).
3. Run the daily challenge regression with the `emulator-qa` skill.
4. If `firestore.rules` changed, the user has to agree before they are published. Older app versions
   must keep working with the new rules.

## 2. Texts

`STORE_LISTING.md` holds every text and its limit: name 30, short description 80, full description 4000,
"What's new" 500. Check each claim against the code. Keep the app name: the app is found by it in search.

## 3. Pictures

1. Capture the screens in `store/source/` (see `emulator-qa`, size 1080x1920): `quiz`, `answer`, `daily`,
   `duel`, `home`, `share`, `cards`. `StoreScreenshotTest` makes `cards` (1080x1920) and `home` (1080x2400). Turn «Постеры аниме» off in Settings first: the store page shows only our own design.
   Pick a question with well-known titles and a correct answer. On `cards` show only closed cards at 1 of 3:
   at 2 of 3 the poster is already recognisable.
2. Headlines and colours are in `tools/store_images.py`. Build everything:
   `python tools/store_images.py --sheet <temp folder>/sheet.png`.
3. Look at the sheet: cut text, empty areas, old design.

## 4. Draft in Play Console

Only when the user asked for it. Open the app's main store page in their browser.

- Uploading through the asset library attaches the files at once, in random order. To fix the order,
  detach them and attach one by one. Remove the old pictures from the page, not from the library.
- Press «Сохранить как проект», reload the page and check that texts and pictures are still there.
- Do not press «Далее», do not send anything for review and do not create a release without a clear yes.
- Declarations (age rating, trader status, Data safety) are the user's to fill in. Tell them what the
  app does: ads, public player names, anonymous sign-in. `STORE_LISTING.md` section 8 has the answers.

## 5. Tell the user

- What is ready, what is only a draft, and what was not checked.
- Send the store page for review together with the new bundle, otherwise it shows a design players do not have yet.
- Rollout: 100% at once if track selection, popularity or titles changed, because players on different
  versions get different daily and duel tracks. Otherwise start at 20%.
- Install the update over the previous version on a real phone first: records, coins and streak must survive.

Afterwards update `ROADMAP.md`.
