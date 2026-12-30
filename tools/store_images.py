"""Builds the Google Play screenshots and the feature graphic from raw app captures.

    python tools/store_images.py               # everything in store/
    python tools/store_images.py --sheet X.png # plus one overview image to look at

Raw captures live in store/source/ (1080 px wide). Headlines and colours are below.
Needs Chrome; set CHROME if it is not found.
"""

import argparse
import concurrent.futures
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE = ROOT / "store" / "source"
OUT = ROOT / "store" / "screenshots"
FONT = ROOT / "app" / "src" / "main" / "res" / "font" / "russo_one.ttf"
INK = "#0A0A0A"

# output name, capture, background, text colour, headline, line below, phone frame (left, width, height), crop from top
SHOTS = [
    ("1_quiz", "quiz", "#FE9400", INK, "УГАДАЙ АНИМЕ<br>ПО ТРЕКУ", "10 секунд и 4 варианта ответа", (124, 832, 1470), 0),
    ("2_answer", "answer", "#2E9E5B", "#FFFFFF", "УЗНАЙ,<br>ЧТО ИГРАЛО", "Аниме и название песни сразу после ответа", (124, 832, 1470), 0),
    ("3_cards", "cards", "#D92B2B", "#FFFFFF", "СОБИРАЙ<br>КАРТОЧКИ АНИМЕ", "Узнай аниме 3 раза, и постер откроется", (124, 832, 1470), 0),
    ("4_daily", "daily", "#FFD35B", INK, "КАЖДЫЙ ДЕНЬ<br>5 НОВЫХ ТРЕКОВ", "Одинаковые для всех, очки двойные", (84, 912, 1542), 0),
    ("5_duel", "duel", "#7B3AFF", "#FFFFFF", "ДУЭЛЬ С ДРУГОМ<br>ПО КОДУ", "10 одинаковых треков на двоих", (84, 912, 1542), 0),
    ("6_modes", "home", "#006AFE", "#FFFFFF", "4 РЕЖИМА:<br>ОТ ХИТОВ ДО РЕДКИХ", "У каждого режима свой рекорд", (104, 872, 1542), 0),
    ("7_share", "share", "#FE9400", INK, "ПОХВАСТАЙСЯ<br>РЕЗУЛЬТАТОМ", "Картинкой или текстом", (104, 872, 1206), 350),
]

HEAD = f"<!DOCTYPE html><meta charset=utf-8><style>@font-face{{font-family:R;src:url({FONT.as_uri()})}}*{{margin:0;box-sizing:border-box}}"

FEATURE = f"""{HEAD}
body{{width:1024px;height:500px;overflow:hidden;background:#FF9500;position:relative;color:{INK}}}
.r{{position:absolute;inset:0;background:repeating-conic-gradient(from 0deg at 76% 50%,#ffa526 0 6deg,#FF9500 6deg 12deg)}}
.t{{position:absolute;left:64px;top:104px;width:560px}}
h1{{font:400 92px/94px R,sans-serif;letter-spacing:1px}}
p{{font:700 30px/38px Arial;margin-top:22px}}.c{{display:flex;gap:12px;margin-top:26px}}
.c b{{font:400 20px/40px R,sans-serif;background:#fff;border:4px solid {INK};border-radius:24px;padding:0 18px;box-shadow:4px 4px 0 {INK}}}
.f{{position:absolute;left:660px;top:36px;width:296px;height:530px;border:6px solid {INK};border-radius:26px;overflow:hidden;transform:rotate(5deg);box-shadow:12px 12px 0 {INK}}}
.f img{{width:284px;display:block}}</style><div class=r></div><div class=t><h1>УГАДАЙ<br>АНИМЕ</h1>
<p>Слушай трек и выбирай ответ</p><div class=c><b>10 СЕКУНД</b><b>ДУЭЛИ</b><b>5 ТРЕКОВ В ДЕНЬ</b></div></div>
<div class=f><img src="{(SOURCE / 'answer.png').as_uri()}"></div>"""


def shot_html(capture, background, colour, headline, below, frame, crop):
    left, width, height = frame
    return f"""{HEAD}
body{{width:1080px;height:1920px;background:{background};overflow:hidden;font-family:R;color:{colour};text-align:center;position:relative}}
h1{{font-weight:400;font-size:88px;line-height:100px;padding-top:62px}}p{{font-size:38px;margin-top:20px;font-family:Roboto,Arial,sans-serif;font-weight:500}}
.f{{position:absolute;top:400px;left:{left}px;width:{width}px;height:{height}px;border:6px solid {INK};border-radius:36px;overflow:hidden;box-shadow:16px 16px 0 {INK};background:{INK}}}
img{{display:block;width:{width - 12}px;margin-top:-{crop}px}}</style><h1>{headline}</h1><p>{below}</p>
<div class=f><img src="{(SOURCE / (capture + '.png')).as_uri()}"></div>"""


def find_chrome():
    places = [
        os.environ.get("CHROME"),
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
        shutil.which("google-chrome"),
        shutil.which("chromium"),
    ]
    for place in places:
        if place and os.path.exists(place):
            return place
    sys.exit("Chrome not found: set CHROME to its path")


def render(chrome, work, name, html, width, height, target):
    page = work / f"{name}.html"
    page.write_text(html, encoding="utf-8")
    target.unlink(missing_ok=True)
    subprocess.run(
        [chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
         "--force-device-scale-factor=1", f"--user-data-dir={work / ('profile_' + name)}",
         f"--window-size={width},{height}", f"--screenshot={target}", page.as_uri()],
        capture_output=True, timeout=60,
    )
    if not target.exists():
        raise RuntimeError(f"{name}: Chrome made no image")
    print(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--sheet", type=pathlib.Path, help="also write one overview image here")
    args = parser.parse_args()
    missing = [s[1] for s in SHOTS if not (SOURCE / f"{s[1]}.png").exists()]
    if missing:
        sys.exit(f"No capture in store/source: {', '.join(missing)}")
    chrome = find_chrome()
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as temp:
        work = pathlib.Path(temp)
        jobs = [(name, shot_html(*rest), 1080, 1920, OUT / f"{name}.png") for name, *rest in SHOTS]
        jobs.append(("feature", FEATURE, 1024, 500, ROOT / "store" / "feature_graphic.png"))
        with concurrent.futures.ThreadPoolExecutor(4) as pool:
            list(pool.map(lambda job: render(chrome, work, *job), jobs))
        if args.sheet:
            images = "".join(f'<img src="{(OUT / (s[0] + ".png")).as_uri()}">' for s in SHOTS)
            style = "<!DOCTYPE html><style>*{margin:0}body{background:#888;display:flex;gap:16px;padding:8px}img{height:960px}</style>"
            render(chrome, work, "sheet", style + images, 16 + 556 * len(SHOTS), 976, args.sheet.resolve())


if __name__ == "__main__":
    main()
