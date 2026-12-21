#!/usr/bin/env python3
"""Fill imageUrl for imported recipes with photos from Wikimedia Commons.

Usage:
    python scripts/fetch_wikimedia_images.py
    python scripts/fetch_wikimedia_images.py --limit 500
    python scripts/fetch_wikimedia_images.py --dry-run-queries

The script:
* reads the current gzipped recipe database (data/recipes.json.gz);
* extracts a short English dish phrase for every imported recipe using a Russian
  dish/ingredient dictionary (no external Python packages required);
* queries the public Wikimedia Commons API with a descriptive User-Agent and a
  0.3-0.5 second pause between requests;
* applies hard MIME, size, aspect-ratio and filename filters;
* caches candidate lists by keyword in scripts/wikimedia_cache.json and assigns
  different candidates within one keyword group to different recipes;
* updates imageUrl and a dataVersion marker, then writes data/recipes.json.gz.

The primary generator is generator=search. Wikimedia's CirrusSearch backend
sometimes answers with "cirrussearch-too-busy-error"; in that case the script
falls back to generator=allimages with a filename prefix and token filtering.
"""

from __future__ import annotations

import argparse
import collections
import gzip
import io
import json
import os
import random
import re
import socket
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_DB = ROOT / "data" / "recipes.json.gz"
DEFAULT_CACHE = Path(__file__).resolve().parent / "wikimedia_cache.json"
DEFAULT_REPORT = ROOT / "docs" / "wikimedia-images-report.json"

API_URL = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "ShkvorchRecipeApp/1.3 (contact@example.com)"
# upload.wikimedia.org enforces Wikimedia's robot policy with a browser-like UA.
# The app uses the same literal value in ImageRequest headers.
IMAGE_USER_AGENT = (
    "Mozilla/5.0 (Linux; Android 14; ShkvorchRecipeApp/1.3; "
    "+https://github.com/yctuk/Shkvorch)"
)
SEARCH_SUFFIX = " food"
CACHE_VERSION = 1

ALLOWED_MIME = {"image/jpeg", "image/webp"}
BLACKLIST_RE = re.compile(
    r"\b(?:logo|icon|map|diagram|chart|flag|stamp|book|cookbook|poster|cover|"
    r"drawing|painting|illustration|sketch|screenshot|seal|coat[ _-]?of[ _-]?arms|"
    r"museum|musee|musée|collection|antique|antiquity|ceramic|porcelain|faience|"
    r"earthenware|stoneware|artifact|artefact|ornament|accession|auction|am\s+\d+|"
    r"yearbook|annual|newspaper|magazine|journal|advertisement)\b",
    re.I,
)
STOP_TOKENS = {"the", "and", "with", "of"}
COOKING_MODIFIERS = {
    "baked", "fried", "boiled", "stewed", "stuffed", "roasted", "cream", "hot",
}

PALETTE_RANDOM_SEED = 20261221


def log(message: str = "") -> None:
    print(message, flush=True)


def utc_now() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def normalize(text: str) -> str:
    return re.sub(r"\s+", " ", (text or "").lower().replace("ё", "е")).strip()


# ---------------------------------------------------------------------------
# Dish keyword extraction (Russian -> short English search phrase)
# ---------------------------------------------------------------------------

# More specific dish names win over the generic family logic below.
NAMED_DISHES = [
    (r"\bборщ", "borscht"),
    (r"\bщи\b", "shchi"),
    (r"солянк", "solyanka soup"),
    (r"\bух[аиуе]\b", "fish soup"),
    (r"буйабес", "bouillabaisse"),
    (r"том[\s-]*ям", "tom yum soup"),
    (r"мисо", "miso soup"),
    (r"харчо", "kharcho soup"),
    (r"рассольник", "rassolnik soup"),
    (r"капустняк", "kapusnyak soup"),
    (r"окрошк", "okroshka"),
    (r"винегрет", "vinaigrette salad"),
    (r"оливье", "olivier salad"),
    (r"цезар", "caesar salad"),
    (r"капрезе", "caprese salad"),
    (r"табул", "tabbouleh"),
    (r"греческ\w* салат|салат.*греческ", "greek salad"),
    (r"мимоз", "mimosa salad"),
    (r"карбонар", "pasta carbonara"),
    (r"болоньез|болонез", "pasta bolognese"),
    (r"лазан", "lasagna"),
    (r"бефстроган", "beef stroganoff"),
    (r"гуляш", "goulash"),
    (r"чахохбил", "chicken stew"),
    (r"\bплов\b", "pilaf"),
    (r"ризотто", "risotto"),
    (r"\bазу\b", "beef stew"),
    (r"жульен", "mushroom julienne"),
    (r"голубц", "cabbage rolls"),
    (r"вареник|пельмен|манты|мантов|хинкал", "dumplings"),
    (r"шашлык|кебаб", "kebab"),
    (r"\bстейк", "steak"),
    (r"сосиск|колбас|сардельк", "sausages"),
    (r"драник", "potato pancakes"),
    (r"сырник", "syrniki"),
    (r"панкейк", "pancakes"),
    (r"блин", "pancakes"),
    (r"оладь", "fritters"),
    (r"кекс.*кружк|кружк.*кекс", "chocolate mug cake"),
    (r"бургер", "burger"),
    (r"пицц", "pizza"),
    (r"хумус", "hummus"),
    (r"суфле", "souffle"),
    (r"хачапури", "khachapuri"),
    (r"джамбалай", "jambalaya"),
    (r"буженин", "roast pork"),
    (r"колдун", "dumplings"),
    (r"каннеллон", "cannelloni"),
    (r"бризол", "meat rolls"),
    (r"клецк", "dumplings"),
    (r"рататуй", "ratatouille"),
    (r"свекольник", "beetroot soup"),
    (r"долма", "dolma"),
    (r"пастуший пирог", "shepherds pie"),
    (r"тортиль", "tortilla"),
    (r"баффало", "chicken wings"),
    (r"крыл(?:ышк|ь|ь[а-я]*)", "chicken wings"),
    (r"паштет", "pate"),
    (r"ростбиф", "roast beef"),
    (r"хот.?дог", "hot dog"),
    (r"шницел", "schnitzel"),
    (r"греч", "buckwheat porridge"),
    (r"перлов", "barley porridge"),
    (r"пшен", "millet porridge"),
    (r"овсян|геркулес", "oatmeal porridge"),
    (r"манн", "semolina porridge"),
    (r"льнян.*каш", "flaxseed porridge"),
]

INGREDIENTS = [
    ("chicken", r"курин|куриц|цыплен|цыплят"),
    ("turkey", r"индейк"),
    ("beef", r"говядин|говяж|телятин"),
    ("pork", r"свинин|\bсвин"),
    ("lamb", r"баранин|барань"),
    ("salmon", r"лосос|семг|сёмг|горбуш"),
    ("tuna", r"тунц"),
    ("mackerel", r"скумбр"),
    ("herring", r"сельд|селедк"),
    ("seafood", r"морепродукт|кревет|кальмар|миди|осьминог|гребеш"),
    ("fish", r"\bрыб|рыбн"),
    ("sausage", r"сосиск|колбас|сардельк|бекон|ветчин"),
    ("mushrooms", r"гриб|шампиньон|вешенк"),
    ("cheese", r"сыр(?!ник)|сырн|моцарелл|фет\b|адыгейск|рикотт|плавлен"),
    ("cottage cheese", r"творог"),
    ("egg", r"яйц|яичн"),
    ("potato", r"картоф|картошк"),
    ("pumpkin", r"тыкв"),
    ("zucchini", r"кабач"),
    ("eggplant", r"баклажан"),
    ("cabbage", r"капуст"),
    ("carrot", r"морков"),
    ("beetroot", r"свекл"),
    ("beans", r"фасол"),
    ("lentils", r"чечевиц"),
    ("peas", r"горох|горошек"),
    ("tomato", r"помидор|томат"),
    ("cucumber", r"огурец|огурц"),
    ("spinach", r"шпинат"),
    ("broccoli", r"брокколи"),
    ("avocado", r"авокадо"),
    ("corn", r"кукуруз"),
    ("asparagus", r"спарж"),
    ("parsnip", r"пастернак"),
    ("buckwheat", r"греч"),
    ("couscous", r"кускус|кус.?кус"),
    ("quinoa", r"киноа"),
    ("rice", r"\bрис\b|рисов"),
    ("oatmeal", r"овсян|геркулес"),
    ("flour", r"\bмук[аиу]\b|мучн"),
    ("apple", r"яблок|яблоч"),
    ("pear", r"\bгруш"),
    ("banana", r"банан"),
    ("orange", r"апельсин"),
    ("lemon", r"лимон"),
    ("berries", r"ягод|черник|малин|клубник|вишн|черешн|смородин|брусник|клюкв"),
    ("chocolate", r"шоколад"),
    ("honey", r"мед\b|медом|медовая|медовый"),
    ("trout", r"форел"),
    ("hake", r"\bхек"),
    ("cod", r"треск"),
    ("pike", r"щук"),
    ("carp", r"\bкарп|\bкарас"),
    ("flounder", r"камбал"),
    ("liver", r"печен[ьи]"),
    ("meat", r"\bмяс"),
    ("minced meat", r"фарш"),
    ("nuts", r"орех|миндал"),
]


def ingredient_in(text: str) -> str | None:
    """Return the first ingredient mentioned in the text (left to right)."""
    best: tuple[int, str] | None = None
    for name, pattern in INGREDIENTS:
        match = re.search(pattern, text)
        if match and (best is None or match.start() < best[0]):
            best = (match.start(), name)
    return best[1] if best else None


def extract_keyword(recipe: dict[str, Any]) -> str | None:
    title = normalize(recipe.get("title", ""))
    if not title:
        return None
    ingredient = ingredient_in(title)
    if ingredient is None:
        ingredient = ingredient_in(
            " ".join(normalize(item.get("name", "")) for item in recipe.get("ingredients", []))
        )

    for pattern, phrase in NAMED_DISHES:
        if re.search(pattern, title):
            return phrase

    if re.search(r"салат", title):
        return f"{ingredient} salad" if ingredient else "salad"
    if re.search(r"крем.?суп|суп.?пюре|пюре.?суп", title):
        return f"{ingredient} cream soup" if ingredient else "cream soup"
    if re.search(r"\bсуп|\bбульон", title):
        return f"{ingredient} soup" if ingredient else "soup"
    if re.search(r"паст[аыу]\b|спагет|макарон|лапш|пенне|фузилл|рожк|вермишел", title):
        return f"{ingredient} pasta" if ingredient and ingredient != "flour" else "pasta"
    if re.search(r"запеканк", title):
        return f"{ingredient} casserole" if ingredient else "casserole"
    if re.search(r"фарширован", title):
        return f"stuffed {ingredient}" if ingredient else "stuffed dish"
    if re.search(r"\bпюре\b", title):
        return f"{ingredient} puree" if ingredient else "puree"
    if re.search(r"фрикас", title):
        return f"{ingredient} fricassee" if ingredient else "fricassee"
    if re.search(r"рагу|жаркое", title):
        return f"{ingredient} stew" if ingredient else "stew"
    if re.search(r"котлет", title):
        return f"{ingredient} cutlets" if ingredient else "cutlets"
    if re.search(r"тефтел|фрикадел|биточ|ежик", title):
        return f"{ingredient} meatballs" if ingredient else "meatballs"
    if re.search(r"омлет|фриттат", title):
        return f"{ingredient} omelette" if ingredient else "omelette"
    if re.search(r"яичниц|шакшук|скрэмбл", title):
        return f"{ingredient} fried eggs" if ingredient else "fried eggs"
    if re.search(r"овсян|геркулес", title):
        return f"{ingredient} oatmeal" if ingredient and ingredient != "oatmeal" else "oatmeal porridge"
    if re.search(r"\bкаш[аиу]|кашк", title):
        return f"{ingredient} porridge" if ingredient else "porridge"
    if re.search(r"запеч|духовк", title):
        return f"baked {ingredient}" if ingredient else "baked dish"
    if re.search(r"тушен|томлен", title):
        return f"{ingredient} stew" if ingredient else "stew"
    if re.search(r"жарен|жарка|во фритюре", title):
        return f"fried {ingredient}" if ingredient else "fried dish"
    if re.search(r"вар[её]н|отварн", title):
        return f"boiled {ingredient}" if ingredient else "boiled dish"
    if re.search(r"рулет", title):
        return f"{ingredient} roll" if ingredient else "roll"
    if re.search(r"сэндвич|сандвич|бутерброд|брускетт|тост", title):
        return f"{ingredient} sandwich" if ingredient else "sandwich"
    if ingredient:
        return f"{ingredient} dish"
    return None


def query_tokens(keyword: str) -> list[str]:
    tokens = re.findall(r"[a-z]+", keyword.lower())
    return [token for token in tokens if token not in STOP_TOKENS]


def singularize(token: str) -> str:
    if token.endswith("ies") and len(token) > 4:
        return token[:-3] + "y"
    if token.endswith("es") and len(token) > 4:
        return token[:-2]
    if token.endswith("s") and len(token) > 3:
        return token[:-1]
    return token


def title_is_relevant(title: str, tokens: list[str]) -> bool:
    """Fallback titles must contain the dish head noun and another keyword.

    Example: for "carrot cream soup" the title must contain "soup" and at least
    one of "carrot"/"cream". This rejects e.g. Carrot & Walnut Cake with Cream
    Cheese Icing while keeping "Cream of carrot soup".
    """
    if not tokens:
        return False
    normalized = normalize(title)

    def present(token: str) -> bool:
        return token in normalized or singularize(token) in normalized

    head = tokens[-1]
    if not present(head):
        return False
    if len(tokens) == 1:
        return True
    return any(present(token) for token in tokens[:-1])


# ---------------------------------------------------------------------------
# Wikimedia Commons client, filters and cache
# ---------------------------------------------------------------------------


@dataclass
class FetchOutcome:
    entry: dict[str, Any] | None
    error: str | None = None


class CommonsClient:
    def __init__(
        self,
        cache: dict[str, Any],
        cache_path: Path,
        sleep_min: float,
        sleep_max: float,
        retry_empty: bool,
        refresh: bool,
        max_attempts: int = 3,
        max_prefix_fallbacks: int = 3,
    ) -> None:
        self.cache = cache
        self.cache_path = cache_path
        self.sleep_min = sleep_min
        self.sleep_max = sleep_max
        self.retry_empty = retry_empty
        self.refresh = refresh
        self.max_attempts = max_attempts
        self.max_prefix_fallbacks = max_prefix_fallbacks
        self.last_request_at = 0.0
        self.search_next_attempt_at = 0.0
        self.stats = collections.Counter()
        self.rejected = collections.Counter()

    def _pace(self) -> None:
        wait = random.uniform(self.sleep_min, self.sleep_max)
        elapsed = time.monotonic() - self.last_request_at
        if elapsed < wait:
            time.sleep(wait - elapsed)

    def _call(self, params: dict[str, Any]) -> dict[str, Any]:
        params = dict(params)
        params.setdefault("action", "query")
        params.setdefault("format", "json")
        url = f"{API_URL}?{urllib.parse.urlencode(params)}"
        last_error = "unknown network error"
        for attempt in range(1, self.max_attempts + 1):
            self._pace()
            request = urllib.request.Request(
                url,
                headers={
                    "User-Agent": USER_AGENT,
                    "Accept": "application/json",
                },
            )
            try:
                with urllib.request.urlopen(request, timeout=45) as response:
                    payload = json.loads(response.read().decode("utf-8"))
                self.last_request_at = time.monotonic()
                return payload
            except urllib.error.HTTPError as error:
                self.last_request_at = time.monotonic()
                retry_after = error.headers.get("Retry-After")
                wait = max(
                    float(retry_after) if retry_after and retry_after.isdigit() else 0,
                    min(60.0, 2.0 ** attempt),
                )
                last_error = f"HTTP {error.code}"
                log(f"  ! API HTTP {error.code}; retry {attempt}/{self.max_attempts} in {wait:.1f}s")
                if error.code in {429, 500, 502, 503, 504} and attempt < self.max_attempts:
                    time.sleep(wait)
                    continue
                return {"__error": last_error}
            except (urllib.error.URLError, TimeoutError, socket.timeout, OSError) as error:
                self.last_request_at = time.monotonic()
                wait = min(30.0, 1.5 * attempt)
                last_error = str(error)
                log(f"  ! API network error: {error}; retry {attempt}/{self.max_attempts} in {wait:.1f}s")
                if attempt < self.max_attempts:
                    time.sleep(wait)
            except json.JSONDecodeError as error:
                self.last_request_at = time.monotonic()
                last_error = f"invalid JSON: {error}"
                if attempt < self.max_attempts:
                    time.sleep(1.5 * attempt)
        return {"__error": last_error}

    def _cache_entry(self, keyword: str) -> dict[str, Any] | None:
        entry = self.cache.get("queries", {}).get(keyword)
        if not isinstance(entry, dict) or entry.get("status") != "ok":
            return None
        if self.refresh:
            return None
        if not entry.get("candidates") and self.retry_empty:
            return None
        return entry

    def get_entry(self, keyword: str) -> FetchOutcome:
        if not keyword:
            return FetchOutcome(None, "no keyword")
        cached = self._cache_entry(keyword)
        if cached is not None:
            self.stats["cache_hits"] += 1
            if not cached.get("candidates"):
                self.stats["cached_empty"] += 1
            return FetchOutcome(cached)

        entry: dict[str, Any] | None = None
        error_message: str | None = None
        if time.monotonic() >= self.search_next_attempt_at:
            search_result = self._search(keyword)
            if search_result.get("busy"):
                self.search_next_attempt_at = time.monotonic() + 20.0
                log("  CirrusSearch is busy; using allimages fallback, retrying search after 20s")
            elif search_result.get("error"):
                error_message = search_result["error"]
            else:
                entry = search_result["entry"]
                if entry.get("candidates"):
                    self.stats["search_queries"] += 1
        if not entry or not entry.get("candidates"):
            fallback_entry = self._allimages_fallback(keyword)
            if fallback_entry.get("candidates"):
                entry = fallback_entry
                error_message = None
                self.stats["allimages_fallbacks"] += 1
            elif entry is None:
                entry = fallback_entry
                if entry.get("error"):
                    error_message = entry["error"]

        if entry is None:
            return FetchOutcome(None, error_message or "no API result")
        entry.setdefault("keyword", keyword)
        entry.setdefault("fetchedAt", utc_now())
        entry["status"] = "ok"
        entry["candidateCount"] = len(entry.get("candidates", []))
        entry.setdefault("rejected", dict(self.rejected))
        self.cache.setdefault("queries", {})[keyword] = entry
        save_json_atomic(self.cache_path, self.cache)
        self.stats["api_queries"] += 1
        if not entry.get("candidates"):
            self.stats["empty_queries"] += 1
        return FetchOutcome(entry)

    def _search(self, keyword: str) -> dict[str, Any]:
        payload = self._call(
            {
                "generator": "search",
                "gsrnamespace": "6",
                "gsrsearch": f"filetype:bitmap {keyword}{SEARCH_SUFFIX}",
                "gsrlimit": "20",
                "prop": "imageinfo",
                "iiprop": "url|size|mime",
                "iiurlwidth": "800",
            }
        )
        if payload.get("__error"):
            return {"error": payload["__error"]}
        api_error = payload.get("error")
        if api_error:
            code = api_error.get("code", "")
            if code == "cirrussearch-too-busy-error":
                return {"busy": True}
            return {"error": f"{code}: {api_error.get('info', '')}"}
        pages = list((payload.get("query") or {}).get("pages", {}).values())
        pages.sort(key=lambda page: page.get("index", 10**9))
        candidates = []
        for page in pages:
            candidate = self._candidate_from_page(page)
            if candidate is not None:
                candidates.append(candidate)
        return {
            "entry": {
                "method": "search",
                "searchQuery": f"filetype:bitmap {keyword}{SEARCH_SUFFIX}",
                "candidates": candidates,
                "returned": len(pages),
                "status": "ok",
            }
        }

    def _allimages_fallback(self, keyword: str) -> dict[str, Any]:
        tokens = query_tokens(keyword)
        informative = [
            token
            for token in tokens
            if token not in COOKING_MODIFIERS and token not in {"dish", "food"}
        ]
        if not informative:
            return {"method": "allimages", "candidates": [], "returned": 0, "status": "ok"}

        prefixes: list[str] = [keyword]
        for token in informative:
            if token not in prefixes:
                prefixes.append(token)
        prefixes = prefixes[: self.max_prefix_fallbacks]
        chosen: list[dict[str, Any]] = []
        seen: set[str] = set()
        returned = 0
        for prefix in prefixes:
            payload = self._call(
                {
                    "generator": "allimages",
                    "gaiprefix": prefix,
                    "gailimit": "50",
                    "prop": "imageinfo",
                    "iiprop": "url|size|mime",
                    "iiurlwidth": "800",
                }
            )
            if payload.get("__error"):
                return {
                    "method": "allimages",
                    "candidates": chosen,
                    "returned": returned,
                    "status": "ok",
                    "error": payload["__error"],
                }
            if payload.get("error"):
                return {
                    "method": "allimages",
                    "candidates": chosen,
                    "returned": returned,
                    "status": "ok",
                    "error": payload["error"].get("code", "allimages error"),
                }
            pages = list((payload.get("query") or {}).get("pages", {}).values())
            returned += len(pages)
            for page in pages:
                title = page.get("title", "")
                if not title_is_relevant(title, tokens):
                    self.rejected["allimages_title"] += 1
                    continue
                candidate = self._candidate_from_page(page)
                if candidate and candidate["thumbUrl"] not in seen:
                    seen.add(candidate["thumbUrl"])
                    chosen.append(candidate)
            if len(chosen) >= 8:
                break

        return {
            "method": "allimages",
            "searchQuery": keyword,
            "prefixesTried": prefixes,
            "candidates": chosen[:20],
            "returned": returned,
            "status": "ok",
        }

    def _candidate_from_page(self, page: dict[str, Any]) -> dict[str, Any] | None:
        title = page.get("title", "")
        info = next(iter(page.get("imageinfo") or []), None)
        if not title or not info:
            self.rejected["missing_info"] += 1
            return None
        mime = (info.get("mime") or "").lower()
        if mime not in ALLOWED_MIME:
            self.rejected["mime"] += 1
            return None
        width = int(info.get("width") or 0)
        height = int(info.get("height") or 0)
        if width < 500 or height < 500:
            self.rejected["too_small"] += 1
            return None
        # Reject strongly portrait images (width much smaller than height).
        if width < height * 0.75:
            self.rejected["too_portrait"] += 1
            return None
        thumb = info.get("thumburl") or ""
        if not thumb.startswith(("http://", "https://")):
            self.rejected["no_thumb"] += 1
            return None
        if BLACKLIST_RE.search(title):
            self.rejected["blacklist_title"] += 1
            return None
        return {
            "title": title,
            "pageId": page.get("pageid"),
            "thumbUrl": strip_tracking_params(thumb),
            "pageUrl": info.get("descriptionurl"),
            "width": width,
            "height": height,
            "mime": mime,
        }


def strip_tracking_params(url: str) -> str:
    """Drop utm_* params added by Commons API while keeping the thumbnail URL."""
    parsed = urllib.parse.urlsplit(url)
    if not parsed.query:
        return url
    query = [
        (key, value)
        for key, value in urllib.parse.parse_qsl(parsed.query, keep_blank_values=True)
        if not key.lower().startswith("utm_")
    ]
    return urllib.parse.urlunsplit(
        (parsed.scheme, parsed.netloc, parsed.path, urllib.parse.urlencode(query), parsed.fragment)
    )


# ---------------------------------------------------------------------------
# Database / cache helpers and assignment
# ---------------------------------------------------------------------------


def load_cache(path: Path) -> dict[str, Any]:
    if not path.exists():
        return {"version": CACHE_VERSION, "queries": {}}
    try:
        cache = json.loads(path.read_text(encoding="utf-8"))
        if cache.get("version") != CACHE_VERSION:
            raise ValueError("unexpected cache version")
        cache.setdefault("queries", {})
        return cache
    except Exception as error:
        raise RuntimeError(f"Could not read cache {path}: {error}") from error


def save_json_atomic(path: Path, data: Any, indent: int | None = 2) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temp = path.with_name(path.name + ".tmp")
    if indent is None:
        text = json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n"
    else:
        text = json.dumps(data, ensure_ascii=False, indent=indent) + "\n"
    temp.write_text(text, encoding="utf-8", newline="\n")
    os.replace(temp, path)


def load_database(path: Path) -> dict[str, Any]:
    with path.open("rb") as handle:
        magic = handle.read(2)
    if magic == b"\x1f\x8b":
        with gzip.open(path, "rt", encoding="utf-8") as handle:
            database = json.load(handle)
    else:
        database = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(database, dict) or not isinstance(database.get("recipes"), list):
        raise ValueError("Not a recipe database")
    return database


def save_database_atomic(path: Path, database: dict[str, Any]) -> int:
    raw = json.dumps(database, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    buffer = io.BytesIO()
    with gzip.GzipFile(fileobj=buffer, mode="wb", compresslevel=9, mtime=0) as handle:
        handle.write(raw)
    temp = path.with_name(path.name + ".tmp")
    temp.write_bytes(buffer.getvalue())
    os.replace(temp, path)
    return len(raw)


def assign_images(
    recipes: list[dict[str, Any]],
    cache: dict[str, Any],
) -> tuple[int, dict[str, int]]:
    """Deterministically distribute candidates within each keyword group."""
    groups: dict[str, list[dict[str, Any]]] = collections.defaultdict(list)
    no_keyword = 0
    for recipe in sorted(recipes, key=lambda item: item["id"]):
        keyword = extract_keyword(recipe)
        if not keyword:
            no_keyword += 1
            continue
        groups[keyword].append(recipe)

    usage: collections.Counter[str] = collections.Counter()
    changed = 0
    stats: dict[str, int] = {"groups": 0, "no_keyword": no_keyword, "without_candidates": 0}
    for keyword in sorted(groups):
        entry = cache.get("queries", {}).get(keyword)
        candidates = entry.get("candidates", []) if isinstance(entry, dict) else []
        if not candidates:
            stats["without_candidates"] += len(groups[keyword])
            continue
        stats["groups"] += 1
        offset = sum(keyword.encode("utf-8")) % len(candidates)
        for index, recipe in enumerate(groups[keyword]):
            minimum = min(usage[c["thumbUrl"]] for c in candidates)
            choices = [c for c in candidates if usage[c["thumbUrl"]] == minimum]
            candidate = choices[(index + offset) % len(choices)]
            usage[candidate["thumbUrl"]] += 1
            old_url = recipe.get("imageUrl")
            if old_url != candidate["thumbUrl"]:
                changed += 1
            recipe["imageUrl"] = candidate["thumbUrl"]
            recipe["imagePageUrl"] = candidate.get("pageUrl")
    return changed, stats


def cached_candidate_is_valid(
    candidate: dict[str, Any], keyword: str, method: str
) -> bool:
    """Re-apply current hard filters to cached candidates.

    Search results are ranked semantically, so their titles do not have to
    contain the literal query tokens. For allimages fallback, require title
    relevance because it is only a filename-prefix lookup.
    """
    mime = (candidate.get("mime") or "").lower()
    if mime not in ALLOWED_MIME:
        return False
    width = int(candidate.get("width") or 0)
    height = int(candidate.get("height") or 0)
    if width < 500 or height < 500 or width < height * 0.75:
        return False
    current_thumb = strip_tracking_params(candidate.get("thumbUrl") or "")
    if not current_thumb.startswith(("http://", "https://")):
        return False
    if BLACKLIST_RE.search(candidate.get("title", "")):
        return False
    if method != "search" and not title_is_relevant(
        candidate.get("title", ""), query_tokens(keyword)
    ):
        return False
    candidate["thumbUrl"] = current_thumb
    return True


def sanitize_cache(cache: dict[str, Any]) -> tuple[int, int]:
    """Drop candidates invalidated by newer filters; remove entries that became empty."""
    removed_candidates = 0
    removed_entries = 0
    for keyword, entry in list(cache.get("queries", {}).items()):
        if not isinstance(entry, dict):
            del cache["queries"][keyword]
            removed_entries += 1
            continue
        original = entry.get("candidates", [])
        method = entry.get("method", "")
        valid = [
            candidate
            for candidate in original
            if cached_candidate_is_valid(candidate, keyword, method)
        ]
        if len(valid) != len(original):
            removed_candidates += len(original) - len(valid)
            entry["candidates"] = valid
            entry["candidateCount"] = len(valid)
        if original and not valid:
            del cache["queries"][keyword]
            removed_entries += 1
    return removed_candidates, removed_entries


def verify_sample(
    image_urls: list[str],
    sample_size: int,
    rng_seed: int,
) -> list[dict[str, Any]]:
    if sample_size <= 0 or not image_urls:
        return []
    rng = random.Random(rng_seed)
    sample = rng.sample(image_urls, min(sample_size, len(image_urls)))
    results: list[dict[str, Any]] = []
    for url in sample:
        status = None
        content_type = None
        error_message = None
        for attempt in range(3):
            try:
                request = urllib.request.Request(
                    url,
                    method="HEAD",
                    headers={"User-Agent": IMAGE_USER_AGENT, "Accept": "image/*"},
                )
                with urllib.request.urlopen(request, timeout=30) as response:
                    status = response.status
                    content_type = (response.headers.get("Content-Type") or "").lower()
                break
            except Exception as error:
                error_message = f"{type(error).__name__}: {error}"
                time.sleep(1.5 * (attempt + 1))
        results.append(
            {
                "url": url,
                "status": status,
                "contentType": content_type,
                "ok": status == 200 and bool(content_type and content_type.startswith("image/")),
                "error": None if status == 200 else error_message,
            }
        )
        time.sleep(0.25)
    return results


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", default=str(DEFAULT_DB))
    parser.add_argument("--output", default=None, help="Defaults to --input")
    parser.add_argument("--cache", default=str(DEFAULT_CACHE))
    parser.add_argument("--report", default=str(DEFAULT_REPORT))
    parser.add_argument("--limit", type=int, default=0, help="Only process the first N imported recipes (0 = all)")
    parser.add_argument("--sleep-min", type=float, default=0.30)
    parser.add_argument("--sleep-max", type=float, default=0.50)
    parser.add_argument("--retry-empty", action="store_true")
    parser.add_argument("--refresh", action="store_true")
    parser.add_argument("--max-prefix-fallbacks", type=int, default=3)
    parser.add_argument("--verify-sample", type=int, default=15)
    parser.add_argument("--seed", type=int, default=PALETTE_RANDOM_SEED)
    parser.add_argument("--dry-run-queries", action="store_true", help="Print keyword distribution; no network")
    args = parser.parse_args()

    if hasattr(sys.stdout, "reconfigure"):
        try:
            sys.stdout.reconfigure(encoding="utf-8", errors="replace")
            sys.stderr.reconfigure(encoding="utf-8", errors="replace")
        except Exception:
            pass
    if args.sleep_min < 0.30 or args.sleep_max > 0.50 or args.sleep_min > args.sleep_max:
        raise SystemExit("Pause must stay within 0.30-0.50 seconds to respect Wikimedia API etiquette")

    input_path = Path(args.input)
    output_path = Path(args.output) if args.output else input_path
    cache_path = Path(args.cache)
    report_path = Path(args.report)

    database = load_database(input_path)
    imported = [recipe for recipe in database["recipes"] if not recipe.get("hasLocalImage")]
    if args.limit and args.limit > 0:
        imported = imported[: args.limit]
    log(f"Imported recipes targeted: {len(imported)} (limit={args.limit or 'all'})")

    keywords = {recipe["id"]: extract_keyword(recipe) for recipe in imported}
    distribution = collections.Counter(keyword for keyword in keywords.values() if keyword)

    if args.dry_run_queries:
        log(f"Recipes with keyword: {sum(distribution.values())}/{len(imported)}; unique keywords: {len(distribution)}")
        log("Top keywords:")
        for keyword, count in distribution.most_common(40):
            log(f"  {count:4d}  {keyword}")
        missing = [recipe["title"] for recipe in imported if not keywords[recipe["id"]]]
        log(f"Missing keyword: {len(missing)}")
        for title in missing[:30]:
            log(f"  - {title}")
        return 0

    cache = load_cache(cache_path)
    removed_candidates, removed_entries = sanitize_cache(cache)
    if removed_candidates or removed_entries:
        save_json_atomic(cache_path, cache)
        log(
            f"Cache sanitized: removed {removed_candidates} filtered candidates "
            f"and {removed_entries} empty query entries"
        )
    cleared_existing = 0
    for recipe in database["recipes"]:
        page_url = recipe.get("imagePageUrl")
        if page_url and BLACKLIST_RE.search(urllib.parse.unquote(page_url)):
            recipe["imageUrl"] = None
            recipe.pop("imagePageUrl", None)
            cleared_existing += 1
    if cleared_existing:
        log(f"Cleared {cleared_existing} previously assigned images by current blacklist")
    client = CommonsClient(
        cache=cache,
        cache_path=cache_path,
        sleep_min=args.sleep_min,
        sleep_max=args.sleep_max,
        retry_empty=args.retry_empty,
        refresh=args.refresh,
        max_prefix_fallbacks=args.max_prefix_fallbacks,
    )

    failed_queries: list[dict[str, Any]] = []
    unique_keywords = sorted(distribution)
    for number, keyword in enumerate(unique_keywords, start=1):
        outcome = client.get_entry(keyword)
        cached = outcome.entry and outcome.entry.get("candidates")
        log(
            f"[{number:3d}/{len(unique_keywords)}] {keyword!r} -> "
            f"{len(cached) if cached else 0} candidates"
            + (f" ({outcome.error})" if outcome.error else "")
        )
        if outcome.error and not cached:
            failed_queries.append({"keyword": keyword, "error": outcome.error})

    changed, assignment_stats = assign_images(imported, cache)
    log(f"Assignments changed: {changed}; {assignment_stats}")

    now = utc_now()
    report_data = {
        "generatedAt": now,
        "provider": "Wikimedia Commons",
        "api": API_URL,
        "userAgent": USER_AGENT,
        "targetImported": len(imported),
        "keywords": {
            "totalUnique": len(unique_keywords),
            "withCandidates": sum(
                1 for keyword in unique_keywords
                if cache.get("queries", {}).get(keyword, {}).get("candidates")
            ),
            "empty": sum(
                1 for keyword in unique_keywords
                if not cache.get("queries", {}).get(keyword, {}).get("candidates")
            ),
            "top": [{"keyword": keyword, "recipes": count} for keyword, count in distribution.most_common(30)],
        },
        "clientStats": dict(client.stats),
        "filteredOut": dict(client.rejected),
        "assignment": assignment_stats,
        "failedQueries": failed_queries,
        "verification": [],
    }

    if changed:
        old_version = int(database.get("dataVersion", 2))
        database["dataVersion"] = old_version + 1
        database["generatedAt"] = now
        database["imagesUpdatedAt"] = now
        database["imageSearch"] = {
            "provider": "Wikimedia Commons",
            "api": API_URL,
            "userAgent": USER_AGENT,
            "licenseNotice": "Wikimedia Commons files are contributed under various licenses; see imagePageUrl for author and license details.",
        }
        imported_in_db = [recipe for recipe in database["recipes"] if not recipe.get("hasLocalImage")]
        with_image = sum(1 for recipe in imported_in_db if recipe.get("imageUrl"))
        database["imagesCount"] = with_image
        report_data["dataVersion"] = database["dataVersion"]
        report_data["withImageUrl"] = with_image
        report_data["withoutImageUrl"] = len(imported_in_db) - with_image
        report_data["bytes"] = save_database_atomic(output_path, database)
        log(
            f"Wrote {output_path} — dataVersion {database['dataVersion']}, "
            f"images {with_image}/{len(imported_in_db)}"
        )
    else:
        report_data["dataVersion"] = int(database.get("dataVersion", 2))
        imported_in_db = [recipe for recipe in database["recipes"] if not recipe.get("hasLocalImage")]
        report_data["withImageUrl"] = sum(1 for recipe in imported_in_db if recipe.get("imageUrl"))
        report_data["withoutImageUrl"] = len(imported_in_db) - report_data["withImageUrl"]
        log("No URL changes; database file not rewritten")

    image_urls = [
        recipe["imageUrl"]
        for recipe in database["recipes"]
        if recipe.get("imageUrl") and not recipe.get("hasLocalImage")
    ]
    report_data["verification"] = verify_sample(image_urls, args.verify_sample, args.seed)
    report_data["verificationOk"] = sum(1 for item in report_data["verification"] if item["ok"])
    report_data["verificationCheck"] = len(report_data["verification"])
    save_json_atomic(report_path, report_data)
    log(
        f"Image verification: {report_data['verificationOk']}/{report_data['verificationCheck']} "
        f"sample URLs returned HTTP 200 image/*"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
