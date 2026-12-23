# Daily Challenge QA

- [`TEST_CASES.md`](TEST_CASES.md): test cases, results of the 2026-10-02 emulator pass, and the bugs found
- [`screenshots/`](screenshots/): screenshots from that manual pass
- [`regress_daily.py`](regress_daily.py): automated regression of the same cases
- [`adbui.py`](adbui.py): small adb + uiautomator helper. Python 3.10+, standard library only.

## Running the regression

1. Start an emulator (or plug in a device) so that `adb devices` shows exactly one device.
2. Run one of these from this folder:

```bash
python regress_daily.py --build
```

```bash
python regress_daily.py
```

The first command builds and installs the debug APK. The second uses whatever build is already installed.

Options:

| flag | |
|---|---|
| `--apk PATH` | install a specific APK first |
| `--serial ID` | choose a device when several are connected |
| `--online` | keep the network on. **Online runs are submitted to production daily stats.** |
| `--only TC-05,TC-12` | report only these cases (the scenario still runs as needed) |
| `--out DIR` | output folder (default `runs/<timestamp>/`) |

adb is found through `ADB`, `ANDROID_HOME`/`ANDROID_SDK_ROOT`, `sdk.dir` in `local.properties`, or `PATH`.

**Warning:** the script runs `pm clear kz.yers.quiz` several times, so it wipes app data on the target device.
It turns Wi‑Fi/data off for offline mode and turns them back on at the end.
A full run takes about 6 minutes.

## Output

`runs/<timestamp>/` contains:

- `report.md`: results table, then each check with its screenshots
- `results.json`
- `crash.log`, only if the app crashed during the run

Result statuses:

- `PASS`: the case passed.
- `FAIL` / `ERROR`: a regression, or the harness broke. The exit code is 1.
- `XFAIL`: a known bug from TEST_CASES.md is still present. This is expected.
- `XPASS`: a known bug looks fixed. Remove its `known_bug=` marker in the script so the case becomes a normal check.

## How it works

- The script finds UI elements by their visible Russian text from `uiautomator dump`, so it doesn't need test tags.
- The daily set is the same for everyone on a given day. The first scenario plays a mixed run (wrong, timeout and picked answers) and records the correct titles. It then clears app data and plays a perfect 5/5 run with those titles. This also checks that the set is deterministic.
- Streak-strip highlight colours are read straight from screenshot pixels, with a built-in PNG decoder (no Pillow needed).
