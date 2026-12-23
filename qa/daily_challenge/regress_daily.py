#!/usr/bin/env python3
"""Daily Challenge (Дневной вызов) regression suite for kz.yers.quiz.

Drives a connected emulator/device through adb + uiautomator, re-runs the cases from
TEST_CASES.md, saves a screenshot per checkpoint and writes a report.

    python regress_daily.py                  # use installed app, offline mode (default)
    python regress_daily.py --build          # ./gradlew assembleDebug + install first
    python regress_daily.py --apk path.apk   # install a given APK first
    python regress_daily.py --online         # keep network on (submits runs to PROD Firestore!)
    python regress_daily.py --only TC-01,TC-11

Offline is the default because every fresh install that finishes a daily run online is
counted in the production "играют / место / угадали 3+" stats. Offline, the audio fails to
load and the app asks what to do (since 6.1); the script picks "Играть без звука" each time.

Known bugs are marked `known_bug=...`: while the bug is present the case reports XFAIL
(not a regression); once fixed it reports XPASS so you know to drop the marker.

Exit code: 0 when there are no FAIL/ERROR results, 1 otherwise.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import re
import subprocess
import sys
import time
import traceback
from dataclasses import dataclass, field
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from adbui import PACKAGE, Device, Node  # noqa: E402

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[1]
DAILY_TRACKS = 5
DAILY_COINS_PER_CORRECT = 10
MAX_POINTS_PER_TRACK = 20  # 10 s × 2 (daily multiplier)

RU_MONTHS_NOMINATIVE = (
    "ЯНВАРЬ ФЕВРАЛЬ МАРТ АПРЕЛЬ МАЙ ИЮНЬ ИЮЛЬ АВГУСТ СЕНТЯБРЬ ОКТЯБРЬ НОЯБРЬ ДЕКАБРЬ".split()
)
RU_MONTHS_GENITIVE = (
    "ЯНВАРЯ ФЕВРАЛЯ МАРТА АПРЕЛЯ МАЯ ИЮНЯ ИЮЛЯ АВГУСТА СЕНТЯБРЯ ОКТЯБРЯ НОЯБРЯ ДЕКАБРЯ".split()
)

# --------------------------------------------------------------------------------------
# Result bookkeeping
# --------------------------------------------------------------------------------------


@dataclass
class Result:
    tc: str
    title: str
    status: str  # PASS FAIL XFAIL XPASS SKIP ERROR
    details: list[str] = field(default_factory=list)
    screenshots: list[str] = field(default_factory=list)


class Suite:
    def __init__(self, dev: Device, out: Path, only: set[str] | None):
        self.d = dev
        self.out = out
        self.only = only
        self.results: list[Result] = []
        self.shot_no = 0

    def wanted(self, tc: str) -> bool:
        return self.only is None or tc in self.only

    def shot(self, name: str) -> str:
        self.shot_no += 1
        p = self.out / f"{self.shot_no:02d}_{name}.png"
        self.d.screenshot(p)
        return p.name

    def record(self, tc: str, title: str, checks: list[tuple[bool, str]], shots: list[str],
               known_bug: str | None = None) -> None:
        failed = [msg for ok, msg in checks if not ok]
        if known_bug:
            status = "XFAIL" if failed else "XPASS"
            details = ([f"known bug: {known_bug}"] + [f"✗ {m}" for m in failed]) if failed else [
                f"known bug looks FIXED: {known_bug}"]
        else:
            status = "FAIL" if failed else "PASS"
            details = [f"{'✓' if ok else '✗'} {m}" for ok, m in checks]
        self.results.append(Result(tc, title, status, details, shots))
        print(f"[{status:5}] {tc} {title}")
        for line in details:
            if status in ("FAIL", "XFAIL", "XPASS"):
                print(f"        {line}")

    def error(self, tc: str, title: str, exc: BaseException) -> None:
        shots = []
        try:
            shots.append(self.shot(f"{tc}_error"))
        except Exception:
            pass
        self.results.append(Result(tc, title, "ERROR", [repr(exc), traceback.format_exc()], shots))
        print(f"[ERROR] {tc} {title}: {exc!r}")

    def skip(self, tc: str, title: str, why: str) -> None:
        self.results.append(Result(tc, title, "SKIP", [why]))
        print(f"[SKIP ] {tc} {title}: {why}")


# --------------------------------------------------------------------------------------
# App-specific helpers
# --------------------------------------------------------------------------------------


@dataclass
class Answered:
    index: int
    chosen: str | None  # None → let it time out
    correct_title: str
    banner: str  # "МИМО!" / "ВРЕМЯ!" / "" (correct)
    chosen_marked_wrong: bool
    score_after: int


class App:
    def __init__(self, d: Device, online: bool = False):
        self.d = d
        self.online = online
        self.w, self.h = self.screen_size()

    def screen_size(self) -> tuple[int, int]:
        sizes = re.findall(r"(\d+)x(\d+)", self.d.shell("wm size"))
        # An overridden size, if any, comes last.
        return (int(sizes[-1][0]), int(sizes[-1][1])) if sizes else (1080, 2400)

    def fresh_start(self) -> None:
        self.d.force_stop()
        self.d.clear_data()
        self.d.launch()
        deadline = time.time() + 40
        while time.time() < deadline:
            kind, node = self.d.wait_any(["ПРОПУСТИТЬ", r"^ГЛАВНАЯ$"], timeout=25)
            if kind != "ПРОПУСТИТЬ":
                # Home composes first; onboarding is pushed once DataStore resolves. Re-check.
                time.sleep(2.5)
                if not self.d.find("ПРОПУСТИТЬ") and self.d.find(r"^ГЛАВНАЯ$"):
                    return
                continue
            time.sleep(1.0)  # onboarding pager is still animating in on a cold start
            self.d.tap_node(node)
            time.sleep(1.5)
        raise AssertionError("could not get past onboarding")

    def relaunch(self) -> None:
        self.d.force_stop()
        self.d.launch()
        self.d.wait_for(r"^ГЛАВНАЯ$", 25)
        time.sleep(2)

    def open_daily_tab(self) -> list[Node]:
        for attempt in range(3):
            self.d.tap_text(r"^ДНЕВНОЙ$")
            try:
                self.d.wait_for(r"ТРЕКОВ ДНЯ|НА СЕГОДНЯ ВСЁ", 8)
                break
            except AssertionError:
                if attempt == 2:
                    raise
        time.sleep(1.0)  # live stats / local state land a moment later
        return self.d.dump()

    def open_home(self) -> None:
        self.d.tap_text(r"^ГЛАВНАЯ$")
        self.d.wait_for("ДРУГИЕ РЕЖИМЫ", 15)

    def start_daily(self) -> None:
        self.d.tap_text(r"^ИГРАТЬ$")
        self.d.wait_for(r"^1 / 5$", 30)

    # ---- quiz screen ---------------------------------------------------
    def counter(self, nodes: list[Node]) -> tuple[int, int] | None:
        for n in nodes:
            m = re.fullmatch(r"(\d+) / (\d+)", n.text)
            if m:
                return int(m.group(1)), int(m.group(2))
        return None

    def score(self, nodes: list[Node]) -> int | None:
        # The score bubble is the numeric text in the top bar, under the clock.
        cands = [n for n in nodes if n.text.isdigit() and n.bounds[0] > self.w * 0.6 and n.bounds[1] < self.h * 0.16]
        # Lower than the seconds of the clock, which are in the row above it.
        cands.sort(key=lambda n: -n.bounds[1])
        return int(cands[0].text) if cands else None

    def option_buttons(self, nodes: list[Node], locked: bool = False) -> list[tuple[Node, str]]:
        """Answer buttons paired with the title text inside them; [locked]: also ones that wait for the track."""
        texts = [n for n in nodes if n.text]
        out = []
        for c in nodes:
            l, t, r, b = c.bounds
            if not (c.clickable or locked) or not (r - l > (0 if locked else 0.8 * self.w)) or t < 0.5 * self.h:
                continue
            inside = [x.text for x in texts if l <= x.center[0] <= r and t <= x.center[1] <= b
                      and x.text not in ("✓", "✕")]
            if inside and inside[0].upper() not in ("ДАЛЬШЕ", "К РЕЗУЛЬТАТАМ", "ИЗ КАКОГО АНИМЕ ЭТОТ ТРЕК?"):
                out.append((c, inside[0]))
        return out

    def revealed(self, nodes: list[Node]) -> tuple[str, str, bool]:
        """After answering: (correct title, banner, was the chosen option marked ✕)."""
        texts = [n for n in nodes if n.text]
        tick = next((n for n in texts if n.text == "✓"), None)
        correct = ""
        if tick:
            row = [n for n in texts if abs(n.center[1] - tick.center[1]) < 60 and n.bounds[0] < tick.bounds[0]
                   and n.text not in ("✓", "✕")]
            row.sort(key=lambda n: n.bounds[0])
            correct = row[0].text if row else ""
        banner = next((n.text for n in texts if re.match(r"МИМО!|ВРЕМЯ!|ВЕРНО! \+\d+$", n.text)), "")
        cross = any(n.text == "✕" for n in texts)
        return correct, banner, cross

    def skip_sound(self) -> None:
        """Offline the track can't load: take the "play without sound" way out of the dialog."""
        if self.online:
            return
        self.d.tap_text("^Играть без звука$", 30)
        time.sleep(0.5)

    def dismiss_name_prompt(self) -> None:
        """The first scoring run asks for a leaderboard name on top of the result screen."""
        n = self.d.find("^НЕ СЕЙЧАС$")
        if n:
            self.d.tap_node(n)
            time.sleep(0.7)

    def answer(self, index: int, pick: str | int | None, timeout_wait: float = 20,
               sound_skipped: bool = False) -> Answered:
        """pick: title to choose, option index, or None to wait for the timeout."""
        if self.online:
            self.d.wait_for(rf"^{index} / 5$", 30)
        elif not sound_skipped:
            self.skip_sound()
        nodes = self.d.dump()
        chosen = None
        if pick is not None:
            opts = self.option_buttons(nodes)
            if isinstance(pick, int):
                btn, chosen = opts[pick]
            else:
                match = [(b, t) for b, t in opts if t == pick]
                if not match:
                    raise AssertionError(f"option {pick!r} not offered; options: {[t for _, t in opts]}")
                btn, chosen = match[0]
            self.d.tap_node(btn)
        self.d.wait_for("^ДАЛЬШЕ$|^К РЕЗУЛЬТАТАМ$", timeout_wait if pick is None else 10)
        time.sleep(0.4)
        nodes = self.d.dump()
        correct, banner, cross = self.revealed(nodes)
        return Answered(index, chosen, correct, banner, cross, self.score(nodes) or 0)

    def next_question(self) -> None:
        self.d.tap_text("^ДАЛЬШЕ$|^К РЕЗУЛЬТАТАМ$")

    def played_chips(self, nodes: list[Node]) -> tuple[int, int, int] | None:
        got = self.d.find(r"^УГАДАНО \d+ ИЗ \d+$", nodes)
        pts = self.d.find(r"^\d+ ОЧК(О|А|ОВ)$", nodes)
        if not got or not pts:
            return None
        c, t = map(int, re.findall(r"\d+", got.text))
        return c, t, int(pts.text.split()[0])

    def streak_cells(self, png: Path, nodes: list[Node]) -> dict[str, tuple[int, int, int]]:
        labels = ("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
        first = next((n for n in nodes if n.text in labels), None)
        if not first:
            return {}
        row = sorted((n for n in nodes if (n.text in labels or n.text == "✓")
                      and abs(n.center[1] - first.center[1]) < 40), key=lambda n: n.bounds[0])
        cells = {}
        for label, n in zip(labels, row):
            cells[label] = self.d.pixel(png, max(n.bounds[0] - 15, 0), n.center[1])
        return cells

    def share_text_from_chooser(self) -> str | None:
        self.d.tap_text("^Текстом$")
        time.sleep(2)
        n = self.d.find("АНИМЕ КВИЗ")
        text = n.text if n else None
        self.d.back()
        time.sleep(1)
        return text


def is_white(rgb):
    return min(rgb) > 235


def is_filled(rgb):  # Done (orange) or Today (red) — anything clearly not white/grey
    r, g, b = rgb
    return max(rgb) - min(rgb) > 60


# --------------------------------------------------------------------------------------
# Scenarios
# --------------------------------------------------------------------------------------


def scenario_first_run(s: Suite, app: App, online: bool) -> dict:
    """Fresh install: not-played state, abort flow, a mixed run, played state, share, persistence."""
    d = s.d
    learned: dict = {}
    app.fresh_start()

    # TC-01 ---------------------------------------------------------------------------
    tc, title = "TC-01", "Daily tab — not-played state"
    if s.wanted(tc):
        try:
            nodes = app.open_daily_tab()
            sh = [s.shot("daily_tab_not_played")]
            checks = [
                (bool(d.find(r"^5 ТРЕКОВ ДНЯ$", nodes)), "headline mentions 5 tracks"),
                (bool(d.find(r"одинаковые для всех игроков, а очки двойные", nodes)), "rules: same tracks, double points"),
                (bool(d.find(r"^ИГРАТЬ$", nodes)), "ИГРАТЬ button visible"),
                (bool(d.find(r"^До конца дня: (\d+ ч )?\d+ мин$", nodes)), "time left today"),
                (bool(d.find(r"^Серия$", nodes)), "no streak on fresh install"),
                (bool(d.find(r"^Ещё 7 дней подряд, и получишь 50 монет$", nodes)), "streak bonus goal"),
                (not d.find("Сегодня уже сыграно", nodes), "not in played state"),
            ]
            if not online:
                checks.append((not d.find("^сыграли$", nodes), "offline: no empty stat panels"))
            s.record(tc, title, checks, sh)
        except Exception as e:
            s.error(tc, title, e)

    # TC-02 ---------------------------------------------------------------------------
    tc, title = "TC-02", "Date label uses genitive month ('2 ОКТЯБРЯ', not '2 ОКТЯБРЬ')"
    if s.wanted(tc):
        try:
            nodes = d.dump()
            label = next((n.text for n in nodes if re.match(r"^\d{1,2} \S+ \d{4} · ", n.text)), "")
            if not label:
                raise AssertionError("date label not found on the Daily tab")
            month = label.split()[1].upper()
            s.record(tc, title, [
                (month in RU_MONTHS_GENITIVE, f"month word {month!r} is genitive"),
            ], [])
        except Exception as e:
            s.error(tc, title, e)

    # TC-03 + TC-04 abort flow ----------------------------------------------------------
    tc, title = "TC-03", "Start daily — quiz screen basics"
    try:
        if not d.find(r"ТРЕКОВ ДНЯ|НА СЕГОДНЯ ВСЁ"):
            app.open_daily_tab()
        app.start_daily()
        nodes = d.dump()
        for _ in range(4):
            # Offline the "track didn't load" dialog may already hide the quiz from the dump.
            if app.counter(nodes) or not d.find("Трек не загрузился", nodes):
                break
            d.tap_node(d.find("^Повторить$", nodes))
            nodes = d.dump()
        sh = [s.shot("daily_q1")]
        # Offline the track never loads, so the options are on screen but still locked.
        opts = {t: b for b, t in app.option_buttons(nodes, locked=not app.online)}
        if s.wanted(tc):
            s.record(tc, title, [
                (app.counter(nodes) == (1, 5), f"counter is 1/5 (got {app.counter(nodes)})"),
                (len(opts) == 4, f"4 distinct answer options (got {len(opts)})"),
                (app.score(nodes) == 0, "score bubble starts at 0"),
                (bool(d.find("^Закрыть$", nodes)), "close (✕) button present"),
                (not d.find("❤|жизн", nodes), "no lives indicator in daily"),
            ], sh)
    except Exception as e:
        s.error(tc, title, e)
        return learned

    # Quit before any answer was revealed: nothing leaked, so the attempt is not used up.
    tc, title = "TC-04", "Quit before the first reveal — confirm dialog, attempt kept"
    try:
        if app.online:
            d.back()
        dlg = d.wait_for("Выйти из игры" if app.online else "Трек не загрузился", 30) and d.dump()
        sh = [s.shot("abort_dialog")]
        checks = [(bool(d.find("^Выйти$", dlg)), "Выйти button")]
        if app.online:
            checks += [
                (bool(d.find("Прогресс не сохранится", dlg)), "warning 'Прогресс не сохранится.'"),
                (bool(d.find("^Остаться$", dlg)), "Остаться button"),
            ]
        d.tap_node(d.find("^Выйти$", dlg))
        home = d.wait_for("ДРУГИЕ РЕЖИМЫ|ТРЕКОВ ДНЯ|НА СЕГОДНЯ ВСЁ", 10)
        checks.append((home is not None, "Выйти leaves the quiz"))
        checks.append((bool(d.find(r"^ИГРАТЬ$", app.open_daily_tab())), "daily is still playable"))
        if s.wanted(tc):
            s.record(tc, title, checks, sh)
    except Exception as e:
        s.error(tc, title, e)
        return learned

    tc, title = "TC-05", "Quitting after a reveal consumes the attempt (no answer-peek replay)"
    tc6, title6 = "TC-06", "On the replayed daily, Q1's 10 s timer still runs"
    try:
        app.start_daily()
        app.skip_sound()
        try:
            d.wait_for("ВРЕМЯ!", 20)
            timed_out = True
        except AssertionError:
            timed_out = False
        if s.wanted(tc6):
            s.record(tc6, title6, [(timed_out, "'ВРЕМЯ!' appears within 20 s on Q1 of the replay")],
                     [s.shot("replay_q1_timeout")])
        d.tap_text("^Закрыть$")
        warned = d.wait_for("Выйти из игры", 5) and bool(d.find("засчитаем текущий счёт"))
        sh = [s.shot("quit_after_reveal_dialog")]
        d.tap_text("^Остаться$")
        time.sleep(1)
        stayed = bool(d.find(r"^1 / 5$"))
        d.back()
        d.tap_text("^Выйти$")
        d.wait_for("ТВОЙ РЕЗУЛЬТАТ", 10)
        d.tap_text("^В МЕНЮ$")
        nodes = app.open_daily_tab()
        sh.append(s.shot("daily_tab_after_quit"))
        if s.wanted(tc):
            s.record(tc, title, [
                (warned, "dialog says the current score will count"),
                (stayed, "Остаться returns to the quiz; Back asks again"),
                (not d.find(r"^ИГРАТЬ$", nodes), "ИГРАТЬ is gone"),
            ], sh)
        app.fresh_start()  # a clean attempt for the rest of the scenario
        app.open_daily_tab()
        app.start_daily()
    except Exception as e:
        s.error(tc, title, e)
        return learned

    # Full mixed run: Q1 option 0, Q2 timeout, Q3..Q5 pick option 0. --------------
    tc, title = "TC-07", "Answer feedback — wrong / timeout / correct reveal"
    answered: list[Answered] = []
    try:
        shots = []
        answered.append(app.answer(1, 0))
        shots.append(s.shot("q1_feedback"))
        app.next_question()
        answered.append(app.answer(2, None))  # timeout
        shots.append(s.shot("q2_timeout"))
        for i in (3, 4, 5):
            app.next_question()
            answered.append(app.answer(i, 0))
            shots.append(s.shot(f"q{i}_feedback"))
        checks = []
        for a in answered:
            right = a.chosen is not None and a.chosen == a.correct_title
            if a.chosen is None:
                checks.append((a.banner == "ВРЕМЯ!", f"Q{a.index} timeout shows 'ВРЕМЯ!' (got {a.banner!r})"))
            elif right:
                checks.append((a.banner.startswith("ВЕРНО") and not a.chosen_marked_wrong, f"Q{a.index} correct: ВЕРНО, no ✕"))
            else:
                checks.append((a.banner == "МИМО!" and a.chosen_marked_wrong,
                               f"Q{a.index} wrong: 'МИМО!' + ✕ on chosen (banner {a.banner!r})"))
            checks.append((bool(a.correct_title), f"Q{a.index} reveals correct title with ✓ ({a.correct_title!r})"))
        prev = 0
        for a in answered:
            right = a.chosen == a.correct_title
            gained = a.score_after - prev
            if right:
                checks.append((2 <= gained <= MAX_POINTS_PER_TRACK and gained % 2 == 0,
                               f"Q{a.index} correct adds an even 2..20 points (+{gained})"))
            else:
                checks.append((gained == 0, f"Q{a.index} miss adds 0 points (+{gained})"))
            prev = a.score_after
        checks.append((bool(d.find("^К РЕЗУЛЬТАТАМ$")), "last question shows 'К результатам'"))
        checks.append((not d.find("ИГРА ОКОНЧЕНА|^Жизни кончились$"), "misses never end a daily run early (no lives)"))
        if s.wanted(tc):
            s.record(tc, title, checks, shots)
        learned["answers"] = [a.correct_title for a in answered]
        learned["first_score"] = prev
        learned["first_correct"] = sum(1 for a in answered if a.chosen == a.correct_title)
        learned["first_results"] = [a.chosen == a.correct_title for a in answered]
    except Exception as e:
        s.error(tc, title, e)
        return learned

    # TC-08 result screen --------------------------------------------------------------
    tc, title = "TC-08", "Result screen after daily"
    try:
        app.next_question()
        d.wait_for("ТВОЙ РЕЗУЛЬТАТ|Как тебя зовут", 15)
        time.sleep(2)  # coins chip is updated after the async streak update
        app.dismiss_name_prompt()
        nodes = d.dump()
        sh = [s.shot("result_screen")]
        c = learned["first_correct"]
        coins = d.find(r"^\+\d+ монет", nodes)
        score_node = [n for n in nodes if n.text.isdigit()]
        checks = [
            (bool(score_node) and int(score_node[0].text) == learned["first_score"],
             f"score {score_node[0].text if score_node else None} == last in-quiz score {learned['first_score']}"),
            (not d.find("ИГРАТЬ СНОВА", nodes), "no 'Играть снова' for daily"),
            (bool(d.find("^В МЕНЮ$", nodes)) and bool(d.find("^ПОДЕЛИТЬСЯ$", nodes)), "menu + share buttons"),
        ]
        if c == 0:
            checks.append((coins is None, "0 correct → no coins"))
        else:
            want = c * DAILY_COINS_PER_CORRECT
            got = int(re.findall(r"\d+", coins.text)[0]) if coins else 0
            checks.append((got >= want, f"coins chip ≥ {want} (got {got}; may include streak bonus)"))
        if s.wanted(tc):
            s.record(tc, title, checks, sh)
    except Exception as e:
        s.error(tc, title, e)

    # TC-09 / TC-10 share -------------------------------------------------------------
    tc, title = "TC-09", "Share as text — header and 5-square grid for daily"
    tc10, title10 = "TC-10", "Share card image shows daily, not a solo mode chip"
    try:
        d.tap_text("^ПОДЕЛИТЬСЯ$")
        d.wait_for("^Поделиться картинкой$", 10)
        nodes = d.dump()
        sh = [s.shot("share_dialog")]
        if s.wanted(tc10):
            s.record(tc10, title10, [
                (not d.find(r"^(ИЗИ|НОРМ|РАНДОМ|ШАРЮ)\b", nodes), "card has no ИЗИ/НОРМ/РАНДОМ/ШАРЮ chip"),
            ], sh)
        text = app.share_text_from_chooser() if s.wanted(tc) else None
        if s.wanted(tc):
            exp = "".join("🟩" if r else "🟥" for r in learned["first_results"])
            grid = ""
            if text:
                lines = text.split("\n")
                grid = lines[1] if len(lines) > 1 else ""
            checks = [
                (bool(text) and text.startswith("АНИМЕ КВИЗ · Дневной вызов"), "header 'АНИМЕ КВИЗ · Дневной вызов'"),
                (bool(text) and f"Счёт: {learned['first_score']}" in text, "contains 'Счёт: <score>'"),
                (bool(text) and "play.google.com" in text, "contains store link"),
            ]
            s.record(tc, title, checks, [])
            s.record("TC-09b", "Share grid has one square per daily track, in order", [
                (grid == exp, f"grid {grid!r} == {exp!r}"),
            ], [])
        if d.find("^Закрыть$"):
            d.tap_text("^Закрыть$")
    except Exception as e:
        s.error(tc, title, e)

    # TC-11 played state ---------------------------------------------------------------
    tc, title = "TC-11", "Daily tab — played state"
    try:
        d.tap_text("^В МЕНЮ$")
        d.wait_for("ДРУГИЕ РЕЖИМЫ", 15)
        nodes = app.open_daily_tab()
        png = s.out / f"{s.shot_no + 1:02d}_daily_tab_played.png"
        sh = [s.shot("daily_tab_played")]
        chips = app.played_chips(nodes)
        checks = [
            (bool(d.find("Сегодня уже сыграно", nodes)), "'Сегодня уже сыграно' text"),
            (not d.find(r"^ИГРАТЬ$", nodes), "ИГРАТЬ hidden"),
            (chips == (learned["first_correct"], 5, learned["first_score"]),
             f"chips УГАДАНО {learned['first_correct']} ИЗ 5 · {learned['first_score']} ОЧКОВ (got {chips})"),
            (bool(d.find(r"^Серия: 1 день$", nodes)), "streak becomes 1"),
            (bool(d.find(r"^Ещё 6 дней подряд, и получишь 50 монет$", nodes)), "next streak bonus hint"),
        ]
        if s.wanted(tc):
            s.record(tc, title, checks, sh)

        tc2, title2 = "TC-12", "Streak strip marks today, not Monday, after the first daily"
        if s.wanted(tc2):
            cells = app.streak_cells(png, nodes)
            today = ["ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС"][dt.date.today().weekday()]
            others_filled = [k for k, v in cells.items() if k != today and is_filled(v)]
            s.record(tc2, title2, [
                (len(cells) == 7, "7 weekday cells found"),
                (is_filled(cells.get(today, (255, 255, 255))), f"today ({today}) highlighted"),
                (not others_filled, f"no other day filled (filled: {others_filled})"),
            ], sh)
    except Exception as e:
        s.error(tc, title, e)

    # TC-13 home card after played -----------------------------------------------------
    tc, title = "TC-13", "Home daily card reflects the played state"
    if s.wanted(tc):
        try:
            app.open_home()
            nodes = d.dump()
            sh = [s.shot("home_after_daily")]
            s.record(tc, title, [
                (bool(d.find(rf"^Угадано {learned['first_correct']} из 5", nodes)), "home card shows the result"),
                (len([n for n in nodes if n.text == "ИГРАТЬ"]) == 1, "only the solo panel says 'ИГРАТЬ' once played"),
            ], sh)
            d.tap_node(d.find("ДНЕВНОЙ ВЫЗОВ"))
            d.wait_for(r"ТРЕКОВ ДНЯ|НА СЕГОДНЯ ВСЁ", 10)
            s.record("TC-13b", "Home card tap after played opens Daily tab (no new run)", [
                (bool(d.find("Сегодня уже сыграно")), "lands on played Daily tab"),
                (not d.find(r"^\d / 5$"), "no quiz started"),
            ], [s.shot("home_card_tap_after_played")])
        except Exception as e:
            s.error(tc, title, e)

    # TC-14 persistence ----------------------------------------------------------------
    tc, title = "TC-14", "Played state persists across force-stop"
    if s.wanted(tc):
        try:
            app.relaunch()
            nodes = app.open_daily_tab()
            s.record(tc, title, [
                (bool(d.find("Сегодня уже сыграно", nodes)), "still played after relaunch"),
                (app.played_chips(nodes) == (learned["first_correct"], 5, learned["first_score"]), "same chips"),
            ], [s.shot("played_after_relaunch")])
        except Exception as e:
            s.error(tc, title, e)

    # TC-15 inbox -----------------------------------------------------------------------
    tc, title = "TC-15", "Notification inbox gets a 'Дневной вызов пройден' entry"
    if s.wanted(tc):
        try:
            app.open_home()
            d.tap_text("Уведомления")
            d.wait_for("УВЕДОМЛЕНИЯ", 10)
            nodes = d.dump()
            msg = d.find(r"очков сегодня", nodes)
            s.record(tc, title, [
                (bool(d.find("Дневной вызов пройден", nodes)), "title present"),
                (bool(msg) and f"{learned['first_score']} очков" in msg.text, f"body mentions score ({msg.text if msg else None!r})"),
            ], [s.shot("inbox")])
            d.back()
        except Exception as e:
            s.error(tc, title, e)

    return learned


def scenario_second_install(s: Suite, app: App, learned: dict) -> None:
    """Same day, wiped data: the daily must be the same 5 tracks; play it perfectly."""
    d = s.d
    if not learned.get("answers") or not all(learned["answers"]):
        s.skip("TC-16", "Determinism + perfect run", "answers from first run not available")
        return
    tc, title = "TC-16", "Same day after clearing data → identical 5 tracks, same order"
    tc2, title2 = "TC-17", "Perfect 5/5 daily — score, 2× points, +50 coins, all-green share"
    try:
        app.fresh_start()
        app.open_daily_tab()
        app.start_daily()
        answered = []
        missing = []
        for i, title_ in enumerate(learned["answers"], start=1):
            d.wait_for(rf"^{i} / 5$|Трек не загрузился", 30)
            app.skip_sound()
            offered = [t for _, t in app.option_buttons(d.dump())]
            if title_ not in offered:
                missing.append((i, title_, offered))
                a = app.answer(i, 0, sound_skipped=True)
            else:
                a = app.answer(i, title_, sound_skipped=True)
            answered.append(a)
            if i == 1:
                s.shot("perfect_q1")
            app.next_question()
        if s.wanted(tc):
            s.record(tc, title, [
                (not missing, f"every learned answer offered at the same question (missing: {missing})"),
                ([a.correct_title for a in answered] == learned["answers"], "revealed titles identical"),
            ], [])
        d.wait_for("ТВОЙ РЕЗУЛЬТАТ|Как тебя зовут", 15)
        time.sleep(2)
        app.dismiss_name_prompt()
        nodes = d.dump()
        sh = [s.shot("perfect_result")]
        score = int(next(n.text for n in nodes if n.text.isdigit()))
        coins = d.find(r"^\+\d+ монет", nodes)
        checks = [
            (all(a.chosen == a.correct_title for a in answered), "all 5 answered correctly"),
            (score == answered[-1].score_after, f"result score {score} == in-quiz score {answered[-1].score_after}"),
            (0 < score <= DAILY_TRACKS * MAX_POINTS_PER_TRACK and score % 2 == 0, f"score {score} even, ≤ 100 (2× rule)"),
            (bool(coins) and coins.text.startswith("+50 монет"), f"'+50 монет' (got {coins.text if coins else None})"),
        ]
        d.tap_text("^ПОДЕЛИТЬСЯ$")
        d.wait_for("^Поделиться картинкой$", 10)
        sh.append(s.shot("perfect_share"))
        checks.append((bool(d.find("^Угадано 5 из 5$")), "share card says 5 из 5"))
        d.tap_text("^Закрыть$")
        d.tap_text("^В МЕНЮ$")
        nodes = app.open_daily_tab()
        sh.append(s.shot("perfect_daily_tab"))
        checks.append((app.played_chips(nodes) == (5, 5, score), f"Daily tab chips 5/5 · {score} ОЧКОВ"))
        if s.wanted(tc2):
            s.record(tc2, title2, checks, sh)
    except Exception as e:
        s.error(tc2, title2, e)


def scenario_offline_start(s: Suite, app: App) -> None:
    tc, title = "TC-18", "Offline: daily should not silently burn the attempt without audio"
    if not s.wanted(tc):
        return
    d = s.d
    try:
        d.set_network(False)
        time.sleep(2)
        app.fresh_start()
        nodes = app.open_daily_tab()
        sh = [s.shot("offline_daily_tab")]
        stats_dash = not d.find("^сыграли$", nodes)
        d.tap_text(r"^ИГРАТЬ$")
        try:
            d.wait_for("Трек не загрузился", 30)
        except AssertionError:
            pass  # recorded as a failure below
        started = bool(d.find(r"^1 / 5$"))
        warned = bool(d.find("интернет|сети|подключ|офлайн|оффлайн"))
        sh.append(s.shot("offline_after_play_tap"))
        s.record("TC-18a", "Offline: no empty stat panels", [(stats_dash, "no stats without a connection")], sh[:1])
        s.record(tc, title, [(warned or not started, f"warned={warned}, quiz started={started}")], sh)
        d.tap_text("^Выйти$")
    except Exception as e:
        s.error(tc, title, e)


# --------------------------------------------------------------------------------------


def write_report(s: Suite, meta: dict) -> Path:
    counts: dict[str, int] = {}
    for r in s.results:
        counts[r.status] = counts.get(r.status, 0) + 1
    md = [f"# Daily Challenge regression — {meta['started']}", ""]
    md += [f"- device: `{meta['device']}`", f"- app version: `{meta['version']}`", f"- mode: {meta['mode']}",
           f"- totals: {', '.join(f'{k} {v}' for k, v in sorted(counts.items()))}", ""]
    md += ["| TC | Title | Status |", "|---|---|---|"]
    md += [f"| {r.tc} | {r.title} | **{r.status}** |" for r in s.results]
    md.append("")
    for r in s.results:
        md.append(f"## {r.tc} — {r.title} — {r.status}")
        md += [f"- {line}" for line in r.details if not line.startswith("Traceback")]
        md += [f"![{x}]({x})" for x in r.screenshots]
        md.append("")
    path = s.out / "report.md"
    path.write_text("\n".join(md), encoding="utf-8")
    (s.out / "results.json").write_text(
        json.dumps({"meta": meta, "results": [r.__dict__ for r in s.results]}, ensure_ascii=False, indent=2),
        encoding="utf-8")
    return path


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--serial", help="adb device serial (default: the only connected device)")
    ap.add_argument("--apk", help="install this APK before testing")
    ap.add_argument("--build", action="store_true", help="run gradlew assembleDebug and install it")
    ap.add_argument("--online", action="store_true", help="keep network on (pollutes production daily stats)")
    ap.add_argument("--only", help="comma-separated TC ids to report (scenarios still run as needed)")
    ap.add_argument("--out", help="output dir (default: runs/<timestamp>)")
    args = ap.parse_args()

    dev = Device(args.serial)
    devices = [l.split()[0] for l in dev.run("devices").splitlines()[1:] if l.strip().endswith("device")]
    if not devices:
        print("No device/emulator connected (adb devices is empty).")
        return 2
    if not args.serial and len(devices) > 1:
        print(f"Several devices connected {devices}; pass --serial.")
        return 2

    if args.build:
        gradlew = PROJECT / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
        subprocess.run([str(gradlew), ":app:assembleDebug", "-q"], cwd=PROJECT, check=True)
        args.apk = str(PROJECT / "app/build/outputs/apk/debug/app-debug.apk")
    if args.apk:
        print(f"Installing {args.apk}")
        dev.install(args.apk)

    started = dt.datetime.now()
    out = Path(args.out) if args.out else HERE / "runs" / started.strftime("%Y%m%d_%H%M%S")
    out.mkdir(parents=True, exist_ok=True)
    version = re.search(r"versionName=(\S+)", dev.shell(f"dumpsys package {PACKAGE}"))
    meta = {
        "started": started.isoformat(timespec="seconds"),
        "device": devices[0] if not args.serial else args.serial,
        "version": version.group(1) if version else "?",
        "mode": "online" if args.online else "offline",
    }
    only = {x.strip() for x in args.only.split(",")} if args.only else None
    suite = Suite(dev, out, only)
    app = App(dev, args.online)
    dev.logcat_clear()

    try:
        dev.set_network(args.online)
        time.sleep(2)
        learned = scenario_first_run(suite, app, args.online)
        scenario_second_install(suite, app, learned)
        if not args.online:
            scenario_offline_start(suite, app)
        else:
            suite.skip("TC-18", "Offline start", "run without --online to cover offline behaviour")
    finally:
        dev.set_network(True)
        crashes = dev.logcat_crashes()
        if crashes:
            (out / "crash.log").write_text(crashes, encoding="utf-8")
            suite.results.append(Result("TC-99", "No app crashes during the run", "FAIL", ["see crash.log"]))
            print("[FAIL ] TC-99 app crashed — see crash.log")
        report = write_report(suite, meta)

    bad = [r for r in suite.results if r.status in ("FAIL", "ERROR")]
    print(f"\nReport: {report}")
    print(f"{len(suite.results)} results, {len(bad)} failing (FAIL/ERROR). XFAIL = known bug still present.")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
