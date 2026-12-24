---
name: emulator-qa
description: Check the quiz app on an Android emulator without touching real players' data. Use it to verify a UI or gameplay change on a device, run the daily challenge regression, check small screens or large text, or take app screenshots.
---

# Emulator checks

The debug build talks to the production Firebase. Always block the servers first, unless the user
asks for an online check: an online run lands in the real leaderboard, daily stats and Analytics.

1. Build: `./gradlew :app:assembleDebug`.
2. Start the emulator as a background task: `python tools/emulator.py run --port 5558`.
   Small screen: add `--size 1080x1920`.
3. Prepare it: `python tools/emulator.py prepare --port 5558`. It stops with an error if Firebase is
   still reachable; do not test then.
4. Test (below), then read crashes: `adb -s emulator-5558 logcat -b crash -d`.
5. Stop: `python tools/emulator.py stop --port 5558`. The emulator's files are deleted with it.

On Windows set `PYTHONIOENCODING=utf-8`, otherwise Russian output breaks.

## Daily challenge regression

```bash
python qa/daily_challenge/regress_daily.py --serial emulator-5558 --out <folder>
```

It takes about 6 minutes: run it in the background. It wipes the app's data on that device, so never
point it at a real phone. Everything must be `PASS`. On a loaded computer a case can fail on timing:
repeat it with nothing else running before calling it a bug.

## Your own scenario

`qa/daily_challenge/adbui.py` finds elements by their visible Russian text:

```python
import sys; sys.path.insert(0, "qa/daily_challenge")
from adbui import Device
d = Device("emulator-5558")
d.force_stop(); d.clear_data(); d.launch()
d.wait_for("^ПРОПУСТИТЬ$", 40); d.tap_text("^ПРОПУСТИТЬ$")
d.wait_for("^ГЛАВНАЯ$", 15); d.screenshot("home.png")
```

- A question lasts 10 seconds and one `dump()` takes about a second. Read the options and tap at once.
- For layout changes check 1080x2400, 1080x1920 and landscape, and one run with
  `adb shell settings put system font_scale 1.3`. Keep the system button bar on: it takes height.
- Two emulators at once slow each other down enough to break timing checks.
- After changing startup code, launch and rotate the app several times: a crash there once passed all unit tests.

## What this does not cover

Real ads and revenue, duels, friends and the leaderboard on the live server, updating over the previous
version. Say so in the report.
