"""Adds "popularity" to app/src/main/assets/info.json: how many Shikimori users have watched a title.

    python tools/update_popularity.py            # download, match, write info.json
    python tools/update_popularity.py --cache X  # keep the downloaded list in X and reuse it

Only the public list of anime is downloaded, sorted by popularity; nothing about the app is sent.
Titles that are not found get 0 and count as rare, so check the printed list of misses.
"""

import argparse
import collections
import concurrent.futures
import json
import os
import re
import sys
import time
import unicodedata
import urllib.request

INFO = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "info.json")
API = "https://shikimori.io/api/graphql"
PAGES = 160  # 50 titles a page; past this only a few dozen people have watched each title
WORKERS = 3
DELAY = 0.9  # seconds between requests on average: the site allows 90 a minute
QUERY = (
    # Without censored:false the site leaves out boys' and girls' love, "Banana Fish" included.
    "{ animes(page:%d, limit:50, order:popularity, censored:false)"
    " { id name russian english synonyms statusesStats{status count} } }"
)

# Catalog names that no rule can match: title_orig -> the exact name on Shikimori.
ALIASES = {
    "Kiseijuu": "Kiseijuu: Sei no Kakuritsu",
    "Evangelion": "Shinseiki Evangelion",
    "Eureka 7": "Koukyoushihen Eureka Seven",
    "Mokushiroku no Yonkishi": "Nanatsu no Taizai: Mokushiroku no Yonkishi",
    "Kono Naka ni Hitori Imoto ga Iru": "Kono Naka ni Hitori, Imouto ga Iru!",
    "Ixion Saga Dimension Transfer": "Ixion Saga DT",
    "Kubikiri Cycle: Aoiro Savant to Zaregoto Tsukai": "Kubikiri Cycle: Aoiro Savant to Zaregotozukai",
    "Youkai Apato no Yuuga na Nichijou": "Youkai Apartment no Yuuga na Nichijou",
    "Pretear": "Shin Shirayuki-hime Densetsu Pretear",
    "Da Capo": "D.C.: Da Capo",
    "Sasaki to P-chan": "Sasaki to Pii-chan",
    "Jigoku Sensei Nube": "Jigoku Sensei Nube (2025)",
    "Guimi Zhi Zhu": "Guimi Zhi Zhu: Xiaochou Pian",
    "Danjo no Yuujou wa Seiritsu Suru": "Danjo no Yuujou wa Seiritsu suru? (Iya, Shinai!!)",
    "Tensei shitara Dragon no Tamago datta: Saikyou Igai Mezasa Nee": "Tensei shitara Dragon no Tamago datta",
    "Nijusseiki Denki Mokuroku": "Nijusseiki Denki Mokuroku: Eureka Evrika",
    "Toukutsu-Ou": "Dogulwang",
    "Twisted-Wonderland": "Disney Twisted-Wonderland The Animation: Episode of Heartslabyul",
    "Kono Koi de Hanaji wo Tomete": "Wuliao Jiu Wanjie",
    "Hasan Fugou: The Richest Man in the Game": "Kui Cheng Shoufu Cong Youxi Kaishi",
    "Ryuzoku": "Long Zu",
    "Takkyuu Shoujo - Senkou no Kanata e": "Baise Shandian",
    "Boku to Roboco": "Boku to Roboko Movie",
    "Juuou Bushin Dandivine": "Juuou Mujin Dandivine",
    "Battle Spirits Re: Zekkai no Kuu": "Battle Spirits [Re] Zekkai no Kuu",
    "High School! Kimengumi": "High School! Kimengumi (2026)",
    "Shinkansen Henkei Robo Shinkalion: Change the World": "Shinkalion: Change the World",
    "SutoPuri: Hajimari no Monogatari - Strawberry School Festival!!!":
        "SutoPuri Movie: Hajimari no Monogatari - Strawberry School Festival!!!",
    "Rabbits Kingdom": "Rabbits Kingdom the Movie",
    "Ateuma Chara no Kuse Shite, Supadari Ouji ni Chouai Sarete Imasu.":
        "Ateuma Chara no Kuse shite, Super Darling Ouji ni Chouai sareteimasu.",
}


def load_page(page):
    started = time.time()
    body = json.dumps({"query": QUERY % page}).encode()
    headers = {"Content-Type": "application/json", "User-Agent": "AnimeQuizCatalog"}
    for attempt in range(5):
        try:
            request = urllib.request.Request(API, body, headers)
            rows = json.load(urllib.request.urlopen(request, timeout=25))["data"]["animes"]
            time.sleep(max(0, WORKERS * DELAY - (time.time() - started)))
            return rows
        except Exception as error:
            print(f"page {page}: {error}", file=sys.stderr)
            time.sleep(5 * (attempt + 1))
    raise RuntimeError(f"page {page} failed, nothing was changed")


def download():
    with concurrent.futures.ThreadPoolExecutor(WORKERS) as pool:
        pages = pool.map(load_page, range(1, PAGES + 1))
        return list({row["id"]: row for page in pages for row in page}.values())


def words(text):
    text = unicodedata.normalize("NFKC", text or "").lower().replace("ё", "е")
    return tuple("o" if w == "wo" else w for w in re.findall(r"[^\W_]+", text))


def key(text):
    return "".join(words(text))


def watched(row):
    return sum(s["count"] for s in row["statusesStats"] or [] if s["status"] != "planned")


class Matcher:
    def __init__(self, rows):
        self.rows = rows
        self.indexes = [collections.defaultdict(list) for _ in range(3)]
        by_name, by_russian, by_synonym = self.indexes
        for row in rows:
            by_name[key(row["name"])].append(row)
            by_russian[key(row["russian"])].append(row)
            for other in [row["english"], *(row["synonyms"] or [])]:
                by_synonym[key(other)].append(row)
        self.names = [(words(row["name"]), row) for row in rows]

    def find(self, russian, original):
        original = ALIASES.get(original, original)
        by_name, by_russian, by_synonym = self.indexes
        for how, index, text in (
            ("name", by_name, original),
            ("russian", by_russian, russian),
            ("synonym", by_synonym, original),
            ("synonym", by_synonym, russian),
        ):
            if key(text) and key(text) in index:
                return how, max(index[key(text)], key=watched)
        # "Magi" -> "Magi: The Labyrinth of Magic": the catalog often keeps only the series name.
        wanted = words(original)
        longer = [row for name, row in self.names if wanted and name[: len(wanted)] == wanted]
        if longer:
            return "series", max(longer, key=watched)
        shorter = [row for name, row in self.names if len(name) >= 2 and wanted[: len(name)] == name]
        if shorter:
            return "series", max(shorter, key=watched)
        return None, None


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--cache", help="JSON file for the downloaded list")
    parser.add_argument("--dry-run", action="store_true", help="print the matches, change nothing")
    args = parser.parse_args()

    if args.cache and os.path.exists(args.cache):
        rows = json.load(open(args.cache, encoding="utf-8"))
    else:
        rows = download()
        if args.cache:
            json.dump(rows, open(args.cache, "w", encoding="utf-8"), ensure_ascii=False)

    tracks = json.load(open(INFO, encoding="utf-8"))
    matcher = Matcher(rows)
    titles = {}
    for track in tracks:
        titles.setdefault(track["title_ru"], track)
    found = {t: matcher.find(t, track["title_orig"]) for t, track in titles.items()}

    print(f"{len(rows)} anime downloaded, {len(titles)} titles in the catalog")
    print(dict(collections.Counter(how or "not found" for how, _ in found.values())))
    print("\nMatched by series name (check these):")
    series = [(watched(row), t, titles[t]["title_orig"], row["name"]) for t, (how, row) in found.items() if how == "series"]
    for count, title, original, name in sorted(series, reverse=True):
        print(f"  {count:>7}  {title} | {original} -> {name}")
    print("\nNot found, they keep their popularity, best rated first:")
    for _, title in sorted(((titles[t]["rating"], t) for t, (how, _) in found.items() if how is None), reverse=True):
        print(f"  {title} | {titles[title]['title_orig']}")

    if args.dry_run:
        return
    for track in tracks:
        row = found[track["title_ru"]][1]
        # The list has only the most watched titles; add_titles.py finds rarer ones by name, so keep those.
        track["popularity"] = watched(row) if row else track.get("popularity", 0)
    with open(INFO, "w", encoding="utf-8", newline="\r\n") as file:
        json.dump(tracks, file, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main()
