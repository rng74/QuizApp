"""Adds new anime, and new songs of the anime we already have, to app/src/main/assets/info.json.

    python tools/add_titles.py --cache DIR --dry-run   # download and print what would be added
    python tools/add_titles.py --cache DIR             # the same and write info.json

DIR keeps the downloaded pages, so the second run downloads nothing. Empty it to see new pages.
"""

import argparse
import collections
import concurrent.futures
import html
import json
import os
import re
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

import update_popularity as popularity

SITE = "https://anison.fm"
WORKERS = 3
DELAY = 0.34  # seconds between requests to the site, all workers together
MORE_FIELDS = "kind score airedOn{year} franchise"
NOT_ANIME = ("music", "cm", "pv")
MIN_VIEWERS = 50
NEW_SEASONS_FROM = 2023
NEW_SEASON_VIEWERS = 5000

# Russian names of the site that are misspelled, start with a small letter, are taken or too long for a button:
# title_orig -> our name.
RUSSIAN = {
    "Sengoku Youko": "Ёко из Сэнгоку",
    "Trapezium": "Трапеция (2024)",
    "iRis the Movie: Full Energy!!": "IRis: Полные энергии!",
    "Shinjiteita Nakama-tachi ni Dungeon Okuchi de Korosarekaketa ga Gift Mugen Gacha de Level 9999 no Nakama-tachi wo Te ni Irete Moto Party Member to Sekai ni Fukushuu":
        "Я был предан товарищами в глубине подземелья",
    "Saijo no Osewa: Takane no Hana-darake na Meimonkou de, Gakuin Ichi no Ojou-sama Seikatsu Nouryoku Kaimu o Kagenagara Osewa Suru Koto ni Narimashita":
        "Забота об одарённой девушке",
    "Isshun de Chiryou shiteita noni Yakutatazu to Tsuihou sareta Tensai Chiyushi, Yami Healer toshite Tanoshiku Ikiru":
        "Гениальный целитель, который исцелял в одно мгновение, но был изгнан как бесполезный",
    "Kyouran Reijou Nia Liston: Byoujaku Reijou ni Tensei shita Kamigoroshi no Bujin no Karei Naru Musouroku":
        "Безжалостная леди Ния Листон",
    "Mikata ga Yowasugite Hojo Mahou ni Tesshiteita Kyuutei Mahoushi, Tsuihou sarete Saikyou wo Mezashimasu":
        "Придворный маг решил стать сильнейшим после изгнания",
    "Okiraku Ryoushu no Tanoshii Ryouchi Bouei: Seisan-kei Majutsu de Na mo Naki Mura wo Saikyou no Jousai Toshi ni":
        "Весёлая защита владений беспечного лорда",
    "Shirobuta Kizoku desu ga Zense no Kioku ga Haeta node Hiyoko na Otouto Sodatemasu":
        "Хотя я всего лишь аристократ с лишним весом, я смогу вырастить младшего брата",
    "Hazure Skill Kinomi Master: Skill no Mi Tabetara Shinu wo Mugen ni Taberareru You ni Natta Ken ni Tsuite":
        "Парадоксальный навык «Мастер фруктов»",
    "Shinja Zero no Megami-sama to Hajimeru Isekai Kouryaku":
        "Прохождение параллельного мира вместе с богиней, у которой нет последователей",
    "Hell Mode: Yarikomizuki no Gamer wa Hai Settei no Isekai de Musou Suru": "Адский режим",
    "Tenkou-saki no Seiso Karen na Bishoujo ga, Mukashi Danshi to Omotte Issho ni Asonda Osananajimi Datta Ken":
        "Аккуратная и симпатичная девочка в моей новой школе — подруга детства",
    "Kanpeki Sugite Kawaige ga Nai to Konyaku Haki sareta Seijo wa Ringoku ni Urareru":
        "Соседнему королевству продали святую, которая стала слишком совершенной",
    "Koko wa Ore ni Makasete Saki ni Ike to Itte kara 10-nen ga Tattara Densetsu ni Natteita.":
        "Прошло десять лет с момента, как я сказал «Оставьте это на меня и уходите» и стал легендой",
    "Kimi wo Koisuru Ki wa Nai to Itta Jiki Koushaku-sama ga Nazeka Dekiai Shitekimasu":
        "Следующий герцог, который скажет: «Я не хочу любить тебя», будет любить тебя по какой-то причине",
    "Megami Isekai Tensei Nani ni Naritai desu ka Ore Yuusha no Rokkotsu de":
        "Богиня: «Кем хочешь переродиться в другом мире?» — Я: «Ребром героя!»",
    "Fuguushoku Kanteishi ga Jitsu wa Saikyou Datta": "Худшая работа «оценщика» оказалась самой сильной",
    "Sentai Daishikkaku": "Боевой отряд «Полный провал»",
    "Grow Up Show: Himawari no Circus-dan": "Шоу для взрослых: Цирк «Подсолнух»",
    "Tasokare Hotel": "Отель «Тасокарэ»",
    "Kabushikigaisha Magi-Lumiere": "Компания «Маги-Люмьер»",
    "Gekijouban Project Sekai: Kowareta Sekai to Utaenai Miku": "Проект «Мир»: Сломанный мир и непоющая Мику",
    "Seihantai na Kimi to Boku": "Ты и я — полные противоположности",
    "Kimi wa Meido-sama.": "Ты — горничная",
    "Senpai wa Otokonoko": "Моя сэмпай — парень?",
    "Saikyou no Shokugyou wa Yuusha demo Kenja demo Naku Kanteishi Kari Rashii desu yo":
        "Похоже, сильнейшая профессия — это не герой или мудрец, а временный инспектор?",
    "Mezametara Saikyou Soubi to Uchuusenmochi Datta node, Ikkodate Mezashite Youhei toshite Jiyuu ni Ikitai":
        "Я очнулся, будучи пилотом сильнейшего космического корабля, а потому решил стать межгалактическим наёмником",
    "Isekai Yururi Kikou: Kosodate Shinagara Boukensha Shimasu":
        "Приключения в другом мире: Воспитывать детей, будучи авантюристом",
    "Mouse Cursor de Genjitsu wo Sousa Dekiru You ni Natta node, Onna no Ko wo Ippai Click Shimaasu":
        "С помощью курсора мыши я могу управлять реальностью, так что теперь буду кликать девушек по полной!",
    "Futari Solo Camp": "Соло-кемпинг на двоих",
    "2.5-jigen no Ririsa": "Соблазн 2,5-мерного измерения",
    "Dead Dead Demon's Dededede Destruction": "Мёртвые-мёртвые демоны",
    "Oomuro-ke Dear Sisters": "Сёстры Омуро",
    "Kujima Utaeba Ie Hororo": "Дом, в котором щебечет Кудзима",
    "Clevatess": "Клеватесс: Король демонических зверей, младенец и герой-нежить",
    "Beyblade X": "Бейблэйд Икс",
}


class Site:
    """Public pages of the site, kept in a folder."""

    def __init__(self, cache):
        self.cache = cache
        self.lock = threading.Lock()
        self.next_time = 0
        os.makedirs(cache, exist_ok=True)

    def get(self, path, name):
        file = os.path.join(self.cache, name)
        if not os.path.exists(file):
            text = self.download(path)
            with open(file + ".part", "w", encoding="utf-8") as out:
                out.write(text)
            os.replace(file + ".part", file)
        with open(file, encoding="utf-8") as saved:
            return saved.read()

    def download(self, path):
        for attempt in range(4):
            with self.lock:
                time.sleep(max(0, self.next_time - time.time()))
                self.next_time = time.time() + DELAY
            try:
                request = urllib.request.Request(SITE + path, headers={"User-Agent": "AnimeQuizCatalog"})
                return urllib.request.urlopen(request, timeout=30).read().decode("utf-8")
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return ""
                problem = error
            except OSError as error:
                problem = error
            print(f"{path}: {problem}", file=sys.stderr)
            time.sleep(5 * (attempt + 1))
        raise RuntimeError(f"{path} failed, nothing was changed")

    def titles(self):
        """Every anime of the site: id -> path of its page."""
        paths = re.findall(r"<loc>https://anison\.fm(/catalog/(\d+)/[^<]*)</loc>", self.get("/sitemap.xml", "sitemap.xml"))
        return {int(number): urllib.parse.quote(html.unescape(path), safe="/%+") for path, number in paths}

    def pages(self, paths):
        with concurrent.futures.ThreadPoolExecutor(WORKERS) as pool:
            return dict(pool.map(lambda i: (i, self.get(paths[i], f"{i}.html")), paths))


def clean(text):
    return " ".join(html.unescape(re.sub(r"<[^>]+>", "", text)).split())


def parse(page):
    """Names, type, year and tracks from the page of one anime."""
    body = page[page.find('class="anime-page') :]
    head, *rows = re.split(r'<p class="anime-row__title">(.*?)</p>', body, flags=re.S)
    facts = re.findall(r'anime-title__title">(.*?)</p>\s*</div>\s*<p class="anime-subtitle">(.*?)</p>', head, re.S)
    facts = {clean(name): clean(value) for name, value in facts}
    year = re.search(r"\d{4}", facts.get("период выхода", ""))
    original = re.search(r'artist-box__subtitle">(.*?)</div>', head, re.S)
    russian = re.search(r'artist-box__title">(.*?)</p>', head, re.S)
    tracks = [
        {"album_name": clean(album), "song_name": clean(song), "song_link": f"/resources/preplay/{number}.mp3"}
        for album, block in zip(rows[::2], rows[1::2])
        for number, song in re.findall(r'song-sign anime-box__title[^"]*" data-id="(\d+)" data-title="([^"]*)"', block)
    ]
    return {
        "original": clean(original[1]) if original else "",
        "russian": clean(russian[1]).replace(" - ", " — ") if russian else "",
        "type": facts.get("тип", ""),
        "year": int(year[0]) if year else None,
        "tracks": [track for track in tracks if track["song_name"]],
    }


def is_anime(page):
    return bool(re.match(r"ТВ|Web|ONA|OVA|Фильм|(полно|коротко)метражный", page["type"]))


def aired(row):
    return (row["airedOn"] or {}).get("year") or 0


def ask_shikimori(query):
    body = json.dumps({"query": query}).encode()
    headers = {"Content-Type": "application/json", "User-Agent": "AnimeQuizCatalog"}
    for attempt in range(5):
        try:
            time.sleep(popularity.DELAY)
            request = urllib.request.Request(popularity.API, body, headers)
            return json.load(urllib.request.urlopen(request, timeout=25))["data"]["animes"]
        except OSError as error:
            print(f"shikimori: {error}", file=sys.stderr)
            time.sleep(5 * (attempt + 1))
    raise RuntimeError("shikimori failed, nothing was changed")


class Shikimori:
    """The popular list, plus a search by name for titles that are not in it."""

    def __init__(self, cache):
        self.list_file = os.path.join(cache, "shikimori.json")
        self.search_file = os.path.join(cache, "searched.json")
        if not os.path.exists(self.list_file):
            popularity.QUERY = popularity.QUERY.replace("statusesStats", MORE_FIELDS + " statusesStats")
            self.save(self.list_file, popularity.download())
        self.rows = self.load(self.list_file)
        self.searched = self.load(self.search_file) if os.path.exists(self.search_file) else {}
        self.matcher = popularity.Matcher(self.rows)

    @staticmethod
    def load(file):
        with open(file, encoding="utf-8") as saved:
            return json.load(saved)

    @staticmethod
    def save(file, data):
        with open(file, "w", encoding="utf-8") as out:
            json.dump(data, out, ensure_ascii=False)

    def find(self, page):
        """The same anime by name and year, or None. A common beginning of the name is not enough."""
        row = self.sure(self.matcher, page)
        if row:
            return row
        name = popularity.ALIASES.get(page["original"], page["original"])
        if name not in self.searched:
            text = json.dumps(name, ensure_ascii=False)
            self.searched[name] = ask_shikimori(
                "{ animes(search:%s, limit:5, censored:false) { id name russian english synonyms %s"
                " statusesStats{status count} } }" % (text, MORE_FIELDS)
            )
            self.save(self.search_file, self.searched)
        return self.sure(popularity.Matcher(self.searched[name]), page)

    @staticmethod
    def sure(matcher, page):
        how, row = matcher.find(page["russian"], page["original"])
        if how not in ("name", "russian", "synonym") or row["kind"] in NOT_ANIME:
            return None
        return row if page["year"] is None or abs(aired(row) - page["year"]) <= 1 else None


def poster_id(track):
    return int(re.search(r"(\d+)\.jpg", track["poster_link"])[1])


def with_new_season(shikimori, blocks):
    """Our titles whose series had something popular since NEW_SEASONS_FROM: they have new songs."""

    def series(row):
        return row["franchise"] or row["id"]

    fresh = {
        series(row)
        for row in shikimori.rows
        if aired(row) >= NEW_SEASONS_FROM
        and row["kind"] in ("tv", "ona", "movie")
        and popularity.watched(row) >= NEW_SEASON_VIEWERS
    }
    found = {name: shikimori.matcher.find(rows[0]["title_ru"], name)[1] for name, rows in blocks.items()}
    return [name for name, row in found.items() if row and series(row) in fresh]


def new_titles(pages, shikimori, blocks):
    """Rows of the anime that are not in the catalog, and the reasons for those left out."""
    added, skipped = {}, []
    names = {popularity.key(row[field]) for rows in blocks.values() for row in rows for field in ("title_ru", "title_orig")}
    for number, page in pages.items():
        russian = RUSSIAN.get(page["original"], page["russian"])
        row = shikimori.find(page) if is_anime(page) and page["tracks"] else None
        viewers = popularity.watched(row) if row else 0
        if not is_anime(page):
            reason = f"not an anime: {page['type'] or 'no type'}"
        elif not page["tracks"]:
            reason = "no tracks"
        elif not re.search("[а-яё]", russian, re.I):
            reason = "no Russian title"
        elif not row:
            reason = "not found on Shikimori"
        elif viewers < MIN_VIEWERS:
            reason = f"only {viewers} viewers"
        elif {popularity.key(russian), popularity.key(page["original"])} & names:
            reason = "the name is already taken, add another one to RUSSIAN"
        else:
            names |= {popularity.key(russian), popularity.key(page["original"])}
            title = {
                "title_ru": russian,
                "title_orig": page["original"],
                "poster_link": f"/resources/poster/150/{number}.jpg",
            }
            numbers = {"rating": float(row["score"]), "popularity": viewers}
            added[page["original"]] = [{**title, **track, **numbers} for track in page["tracks"]]
            print(f"  {viewers:>7}  {page['year']}  {russian} | {page['original']} -> {row['name']} ({len(page['tracks'])})")
            continue
        skipped.append(f"{page['original']} | {page['russian']}: {reason}")
    return added, skipped


def with_new_songs(ours, tracks):
    """Our rows of one title with its new songs put where the site has them. A second upload of a song is left out."""
    names = {(row["album_name"], row["song_name"].lower()) for row in ours}
    known = {row["song_link"]: index for index, row in enumerate(ours)}
    after = collections.defaultdict(list)
    place = -1
    for track in tracks:
        if track["song_link"] in known:
            place = known[track["song_link"]]
        elif (track["album_name"], track["song_name"].lower()) not in names:
            same = {key: ours[0][key] for key in ours[0] if key not in track}
            after[place].append({key: {**same, **track}[key] for key in ours[0]})
    return after[-1] + [row for index, old in enumerate(ours) for row in (old, *after[index])]


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--cache", required=True, help="folder for the downloaded pages")
    parser.add_argument("--dry-run", action="store_true", help="print the changes, write nothing")
    parser.add_argument("--out", default=popularity.INFO, help="write here instead of info.json")
    args = parser.parse_args()

    site = Site(args.cache)
    shikimori = Shikimori(args.cache)
    with open(popularity.INFO, encoding="utf-8") as file:
        catalog = json.load(file)
    blocks = collections.defaultdict(list)
    for track in catalog:
        blocks[track["title_orig"]].append(track)
    ours = {name: poster_id(rows[0]) for name, rows in blocks.items()}
    paths = site.titles()

    print("New titles:")
    unknown = {number: path for number, path in paths.items() if number not in ours.values()}
    pages = {number: parse(page) for number, page in site.pages(unknown).items()}
    added, skipped = new_titles(pages, shikimori, blocks)

    print("\nNew songs of our titles:")
    renewed = [name for name in with_new_season(shikimori, blocks) if ours[name] in paths]
    pages = site.pages({ours[name]: paths[ours[name]] for name in renewed})
    links = {track["song_link"] for track in catalog}
    songs = 0
    for name in renewed:
        tracks = parse(pages[ours[name]])["tracks"]
        elsewhere = links - {row["song_link"] for row in blocks[name]}
        rows = with_new_songs(blocks[name], [track for track in tracks if track["song_link"] not in elsewhere])
        if len(rows) > len(blocks[name]):
            songs += len(rows) - len(blocks[name])
            print(f"  +{len(rows) - len(blocks[name])}  {rows[0]['title_ru']} | {name}")
            blocks[name] = rows

    print("\nSkipped:", *skipped, sep="\n  ")
    blocks.update(added)
    result = [track for name in sorted(blocks, key=str.lower) for track in blocks[name]]
    print(f"\n{len(added)} new titles with {sum(map(len, added.values()))} songs, {songs} new songs of {len(renewed)} our titles")
    print(f"{len(catalog)} -> {len(result)} tracks")
    if not args.dry_run:
        with open(args.out, "w", encoding="utf-8", newline="\r\n") as file:
            json.dump(result, file, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main()
