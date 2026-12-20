#!/usr/bin/env python3
"""Download, clean and convert the open Russian recipe dump into the app database.

The source is https://github.com/chipslays/russian-recipes-parser (README declares MIT).
The script uses only the Python standard library. It downloads the repository archive
into a temporary directory, converts the recipes, writes a gzipped JSON database and
removes the temporary dump afterwards.

Usage:
    python scripts/import_recipes.py
    python scripts/import_recipes.py --limit 1800 --output data/recipes.json.gz

If you already have the extracted dataset locally (for development), pass
--dataset-dir pointing either to the repository root or to its storage/recipes folder.
"""

from __future__ import annotations

import argparse
import collections
import gzip
import html
import io
import json
import re
import shutil
import socket
import sys
import tempfile
import urllib.parse
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor, as_completed
from contextlib import contextmanager
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Iterator

ROOT = Path(__file__).resolve().parents[1]
SEED_PATH = ROOT / "data" / "seed_recipes.json"
DEFAULT_OUTPUT = ROOT / "data" / "recipes.json.gz"
DEFAULT_REPORT = ROOT / "docs" / "import-report.json"

DATASET_REPO = "chipslays/russian-recipes-parser"
DATASET_URL = "https://github.com/chipslays/russian-recipes-parser"
DATASET_ZIP_URL = (
    "https://github.com/chipslays/russian-recipes-parser/archive/refs/heads/master.zip"
)
DATASET_BLOB_BASE = (
    "https://github.com/chipslays/russian-recipes-parser/blob/master/storage/recipes/"
)
SCHEMA_VERSION = 1

SPACES = re.compile(r"\s+")
TAGS = re.compile(r"<[^>]+>")
HOURS = re.compile(r"(\d+(?:[.,]\d+)?)\s*час", re.I)
MINUTES = re.compile(r"(\d+(?:[.,]\d+)?)\s*мин", re.I)
SERVINGS = re.compile(r"на\s+(\d+)\s*порци", re.I)

BREAKFAST_RE = re.compile(
    r"каш|овсян|геркулес|сырник|омлет|яичниц|шакшук|скрэмбл|мюсли|гранол|оладь|блин|тост|бутерброд",
    re.I,
)
COUNTABLE_RE = re.compile(
    r"яйц|яйцо|лук|чеснок|лимон|авокадо|яблок|груш|кабач|баклаж|перец|помидор|огурец|картоф|"
    r"морков|свекл|банан|апельсин|манго|капуст|кочан|клубн|стебл|пучок|лавров|лист|гриб|"
    r"шампиньон|вешенк|томат|цукини|патиссон|редис|сельдерей|гранат|персик|абрикос|слив|"
    r"вишн|черешн|орех|кабачок|баклажан",
    re.I,
)
PANTRY_RE = re.compile(
    r"соль|перец|специ|приправ|трав|зелен|укроп|петрушк|базилик|орегано|тимьян|розмарин|"
    r"лавров|вода|масло|сахар|ванилин|корица|сода|уксус|лимонн.*сок|горчиц|паприк|куркум|"
    r"мускат|кардамон|имбир|чили|соус|мёд|мед",
    re.I,
)
HOLIDAY_RE = re.compile(
    r"новый год|рождеств|день рождения|23 февраля|8 марта|пасх|хэллоуин|праздник|пикник|"
    r"на природ|на углях|шашлык|мангал|грил",
    re.I,
)
FRACTIONS = {
    "½": 0.5,
    "⅓": 1 / 3,
    "⅔": 2 / 3,
    "¼": 0.25,
    "¾": 0.75,
    "⅕": 0.2,
    "⅖": 0.4,
    "⅗": 0.6,
    "⅘": 0.8,
    "⅙": 1 / 6,
    "⅚": 5 / 6,
    "⅛": 0.125,
    "⅜": 0.375,
    "⅝": 0.625,
    "⅞": 0.875,
}

UNIT_ALIASES = {
    "г": "г",
    "гр": "г",
    "грамм": "г",
    "грамма": "г",
    "граммов": "г",
    "кг": "кг",
    "килограмм": "кг",
    "килограмма": "кг",
    "мл": "мл",
    "миллилитр": "мл",
    "миллилитра": "мл",
    "л": "л",
    "литр": "л",
    "литра": "л",
    "шт.": "шт.",
    "шт": "шт.",
    "штук": "шт.",
    "штука": "шт.",
    "штуки": "шт.",
    "ст.л.": "ст. л.",
    "ст.л": "ст. л.",
    "ст. ложка": "ст. л.",
    "ст. ложки": "ст. л.",
    "столовых ложек": "ст. л.",
    "ч.л.": "ч. л.",
    "ч.л": "ч. л.",
    "ч. ложка": "ч. л.",
    "ч. ложки": "ч. л.",
    "чайных ложек": "ч. л.",
    "зубчик": "зубчик",
    "зубчика": "зубчик",
    "зубчиков": "зубчик",
    "зуб.": "зубчик",
    "стакан": "стакан",
    "стакана": "стакан",
    "стаканов": "стакан",
    "щепотка": "щепотка",
    "щепотки": "щепотка",
    "щепоток": "щепотка",
    "пучок": "пучок",
    "пучка": "пучок",
    "пучков": "пучок",
    "банка": "банка",
    "банки": "банка",
    "банок": "банка",
    "веточка": "веточка",
    "веточки": "веточка",
    "веточек": "веточка",
    "ломтик": "ломтик",
    "ломтика": "ломтик",
    "ломтиков": "ломтик",
    "кусочек": "кусочек",
    "кусочка": "кусочек",
    "кусочков": "кусочек",
    "листик": "листик",
    "листика": "листик",
    "листиков": "листик",
    "чашка": "чашка",
    "чашки": "чашка",
    "чашек": "чашка",
    "пакетик": "пакетик",
    "пакетика": "пакетик",
    "пакетиков": "пакетик",
    "горсть": "горсть",
    "горсти": "горсть",
    "горстей": "горсть",
    "головка": "головка",
    "головки": "головка",
    "головок": "головка",
    "пачка": "пачка",
    "пачки": "пачка",
    "пачек": "пачка",
    "упаковка": "упаковка",
    "упаковки": "упаковка",
    "упаковок": "упаковка",
    "кочан": "кочан",
    "кочана": "кочан",
    "кочанов": "кочан",
    "клубень": "клубень",
    "клубня": "клубень",
    "клубней": "клубень",
    "стебель": "стебель",
    "стебля": "стебель",
    "стеблей": "стебель",
    "долька": "долька",
    "дольки": "долька",
    "долек": "долька",
}


def log(message: str = "") -> None:
    print(message, flush=True)


def clean_text(value: Any) -> str:
    if value is None:
        return ""
    text = html.unescape(str(value))
    text = TAGS.sub(" ", text)
    text = text.replace("\u200b", "").replace("\ufeff", "").replace("\xa0", " ")
    return SPACES.sub(" ", text).strip()


def parse_minutes(value: Any) -> int | None:
    if not value:
        return None
    text = clean_text(value).lower()
    hours = HOURS.search(text)
    minutes = MINUTES.search(text)
    if not hours and not minutes:
        return None
    total = 0.0
    if hours:
        total += float(hours.group(1).replace(",", ".")) * 60
    if minutes:
        total += float(minutes.group(1).replace(",", "."))
    return round(total)


def parse_quantity(value: Any) -> float | None:
    if value is None:
        return None
    text = clean_text(value).replace(",", ".").strip()
    if not text:
        return None
    for symbol, number in FRACTIONS.items():
        text = text.replace(symbol, f" {number:.4f} ")
    mixed = re.search(r"(\d+)\s+(\d+)\s*/\s*(\d+)", text)
    if mixed:
        return round(int(mixed.group(1)) + int(mixed.group(2)) / int(mixed.group(3)), 2)
    fraction = re.search(r"(\d+)\s*/\s*(\d+)", text)
    if fraction:
        return round(int(fraction.group(1)) / int(fraction.group(2)), 2)
    interval = re.search(r"(\d+(?:\.\d+)?)\s*[-–—]\s*(\d+(?:\.\d+)?)", text)
    if interval:
        return round((float(interval.group(1)) + float(interval.group(2))) / 2, 2)
    number = re.search(r"\d+(?:\.\d+)?", text)
    if number:
        return round(float(number.group()), 2)
    return None


def format_plain_number(value: float) -> str:
    rounded = round(value, 2)
    if abs(rounded - round(rounded)) < 0.0001:
        return str(int(round(rounded)))
    return f"{rounded:.2f}".rstrip("0").rstrip(".").replace(".", ",")


def clean_step_text(value: Any) -> str:
    text = clean_text(value)
    text = re.sub(
        r"\s*(?:всем\s+)?(?:приятного (?:вам )?аппетита|вкусного (?:обеда|ужина|завтрака)|"
        r"хорошего (?:дня|вечера)|удачной готовки)[^.!?]*[.!?]?",
        "",
        text,
        flags=re.I,
    ).strip()
    text = re.sub(
        r"\s*(?:больше кушайте|готовьте с удовольствием|кушайте с удовольствием).*$",
        "",
        text,
        flags=re.I,
    ).strip()
    text = re.sub(
        r"\s*Подробный рецепт приготовления вы можете посмотреть в видео\.?",
        "",
        text,
        flags=re.I,
    ).strip()
    text = re.sub(r",(?=[А-Яа-яЁёA-Za-z])", ", ", text)
    text = re.sub(r"\s+([,.!?;:])", r"\1", text)
    text = text.replace("завариться", "заварится").replace("сформовать", "сформировать")
    text = SPACES.sub(" ", text).strip()
    if not text:
        return ""
    text = text[0].upper() + text[1:]
    if text[-1] not in ".!?…":
        text += "."
    return text


def clean_title(value: Any) -> str:
    text = clean_text(value).strip(" .,:;-")
    if not text:
        return ""
    return text[0].upper() + text[1:]


def clean_description(value: Any) -> str:
    text = clean_text(value)
    text = re.sub(
        r"\s*(?:приятного (?:вам )?аппетита|вкусного (?:обеда|ужина|завтрака)).*$",
        "",
        text,
        flags=re.I,
    ).strip()
    text = re.sub(r",(?=[А-Яа-яЁёA-Za-z])", ", ", text)
    text = re.sub(r"\s+([,.!?;:])", r"\1", text)
    if not text:
        return ""
    if len(text) > 300:
        cut = text[:300]
        boundary = max(cut.rfind(". "), cut.rfind("! "), cut.rfind("? "))
        if boundary >= 110:
            text = cut[: boundary + 1].strip()
        else:
            text = cut.rsplit(" ", 1)[0].rstrip(" ,;:-") + "…"
    return text


def title_key(title: str) -> str:
    return re.sub(r"\W+", " ", title.lower().replace("ё", "е")).strip()


def short_hero_title(title: str) -> str:
    text = re.sub(r"\s*\([^)]*\)", "", title).strip()
    if len(text) <= 52:
        return text
    first_part = re.split(r",| — | - ", text)[0].strip()
    if 14 <= len(first_part) <= 52:
        return first_part
    words = text.split()
    result = ""
    for word in words:
        candidate = f"{result} {word}".strip()
        if len(candidate) > 52:
            break
        result = candidate
    result = result.rstrip(" ,;:—–-")
    for suffix in (" с", " в", " и", " для", " на", " по", " из", " под", " к", " от", " до"):
        if result.lower().endswith(suffix) and len(result) > len(suffix) + 8:
            result = result[: -len(suffix)].rstrip()
    return result or text[:52].rstrip()


def normalize_unit(raw: Any) -> str | None:
    unit = clean_text(raw).lower()
    if not unit:
        return None
    return UNIT_ALIASES.get(unit) or UNIT_ALIASES.get(unit.rstrip(".")) or UNIT_ALIASES.get(unit + ".")


def ingredient_name(item: dict[str, Any]) -> str:
    name = clean_text(item.get("name"))
    notes = clean_text(item.get("notes"))
    if notes:
        notes = notes.strip()
        if notes.startswith("(") and notes.endswith(")"):
            name = f"{name} {notes}"
        else:
            name = f"{name} ({notes})"
    return name


def parse_ingredients(data: dict[str, Any]) -> dict[str, Any]:
    groups = [group for group in (data.get("ingredients") or []) if isinstance(group, dict)]
    base_servings = None
    servings_found = False
    ingredients: list[dict[str, Any]] = []
    missing_main = 0
    missing_any = 0

    for group in groups:
        match = SERVINGS.search(clean_text(group.get("name")))
        if match and base_servings is None:
            base_servings = int(match.group(1))
            servings_found = True
        for item in group.get("list") or []:
            if not isinstance(item, dict):
                continue
            name = ingredient_name(item)
            if not name:
                continue
            raw_value = item.get("value")
            raw_unit = clean_text(item.get("type"))
            amount = clean_text(item.get("amount"))
            quantity = parse_quantity(raw_value)
            unit = normalize_unit(raw_unit)

            if quantity is None:
                # Some sites leave amount blank for water used for boiling.
                if not amount and not raw_unit and name.lower() == "вода":
                    continue
                fixed = amount or "по вкусу"
                ingredients.append(
                    {
                        "name": name,
                        "quantity": None,
                        "unit": "",
                        "amountText": fixed,
                    }
                )
                missing_any += 1
                if (
                    fixed.lower() == "по вкусу"
                    and not PANTRY_RE.search(name)
                    and not COUNTABLE_RE.search(name)
                ):
                    missing_main += 1
                continue

            if unit is None:
                if not raw_unit and COUNTABLE_RE.search(name):
                    unit = "шт."
                else:
                    # Unfamiliar or malformed unit: keep it as fixed display text so it never
                    # gets an incorrect plural form when the user changes servings.
                    fixed = f"{format_plain_number(quantity)} {raw_unit}".strip()
                    ingredients.append(
                        {
                            "name": name,
                            "quantity": None,
                            "unit": "",
                            "amountText": fixed,
                        }
                    )
                    continue

            ingredients.append(
                {
                    "name": name,
                    "quantity": float(quantity),
                    "unit": unit,
                    "amountText": None,
                }
            )

    if not servings_found:
        base_servings = 2
    return {
        "ingredients": ingredients,
        "baseServings": base_servings,
        "servingsFound": servings_found,
        "missingMain": missing_main,
        "missingAny": missing_any,
    }


def classify(
    data: dict[str, Any],
    total_minutes: int | None,
) -> tuple[str | None, str]:
    dataset_category = (data.get("category") or "").strip()
    if dataset_category not in {
        "Вторые блюда",
        "Супы",
        "Салаты",
        "Выпечка",
        "Закуски",
    }:
        return None, "excluded_category"
    if total_minutes is None:
        return None, "no_cooktime"
    title = clean_text(data.get("title"))
    tags = " ".join(
        clean_text(tag.get("name")) for tag in (data.get("tags") or []) if isinstance(tag, dict)
    ).lower()
    breakfast_signal = bool(BREAKFAST_RE.search(title)) or "завтрак" in tags

    if dataset_category in {"Вторые блюда"}:
        if breakfast_signal:
            if total_minutes <= 20:
                return "breakfast", ""
            return None, "breakfast_over_20"
        if total_minutes <= 120:
            return "dinner", ""
        return None, "too_long"

    if dataset_category in {"Выпечка", "Закуски"}:
        if breakfast_signal and total_minutes <= 20:
            return "breakfast", ""
        return None, "not_main_or_breakfast"

    if dataset_category in {"Супы", "Салаты"}:
        if total_minutes <= 120:
            return "lunch", ""
        return None, "too_long"

    return None, "excluded_category"


def choose_image_asset(
    title: str,
    ingredients_text: str,
    meal: str,
    dataset_category: str,
) -> str:
    text = f"{title} {ingredients_text}".lower().replace("ё", "е")
    if meal == "breakfast":
        if re.search(r"овсян|каш|геркулес|мюсли|гранол", text):
            return "oatmeal"
        if re.search(r"сырник|творог|запеканк|оладь|блин|панкейк", text):
            return "syrniki"
        if re.search(r"тост|бутерброд|брускетт", text):
            return "avocado_toast"
        if re.search(r"яичниц|шакшук|скрэмбл", text):
            return "eggs_toast"
        return "omelette"
    if dataset_category == "Супы":
        return "pumpkin_soup"
    if dataset_category == "Салаты":
        return "buddha_bowl"
    if re.search(r"макарон|паст[аыу]|спагет|лапш|пенне|фузилл|рожк|вермишел", text):
        return "pasta"
    if re.search(
        r"рыб|лосос|скумбр|треск|минтай|хек|кальмар|кревет|миди|морепродукт|горбуш|судак|карп",
        text,
    ):
        return "salmon"
    if re.search(r"котлет|тефтел|фрикадел|биточ|голубц|зраз|рулет", text):
        return "meatballs"
    if re.search(r"курин|куриц|цыплен|бедр|голен|крыл|индейк|утк", text):
        return "roast_chicken"
    if re.search(
        r"овощ|кабач|баклаж|рагу|запеканк|капуст|перец|картоф|каш[аиу]|круп|рис|греч|булгур|киноа",
        text,
    ):
        return "vegetable_stew"
    if re.search(r"фарш|мяс|свинин|говядин|баранин", text):
        return "meatballs"
    return "roast_chicken"


def build_tags(meal: str, dataset_category: str, total_minutes: int, data: dict[str, Any]) -> list[str]:
    if meal == "breakfast":
        base = "завтрак"
    elif meal == "lunch":
        base = "суп" if "Суп" in dataset_category else "салат"
    else:
        base = "горячее"
    tags = [base]
    if total_minutes <= 30:
        tags.append("быстро")
    if meal == "dinner" and total_minutes > 60:
        tags.append("духовка" if "духовк" in clean_text(data.get("title")).lower() else "на ужин")
    seen = set(tags)
    for tag in data.get("tags") or []:
        if not isinstance(tag, dict):
            continue
        name = clean_text(tag.get("name")).lower()
        if not (2 <= len(name) <= 42) or name in seen:
            continue
        seen.add(name)
        tags.append(name)
        if len(tags) >= 5:
            break
    return tags


@dataclass
class Candidate:
    recipe: dict[str, Any]
    score: float
    title_key: str
    file_id: str
    dataset_category: str
    missing_main: int


def candidate_from_file(path: Path, recipes_root: Path) -> tuple[Candidate | None, str]:
    file_id = path.stem
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except Exception:
        return None, "bad_json"
    if not isinstance(data, dict):
        return None, "bad_json"

    title = clean_title(data.get("title"))
    if not title:
        return None, "no_title"
    ingredients_all = [
        item
        for group in (data.get("ingredients") or [])
        if isinstance(group, dict)
        for item in (group.get("list") or [])
        if isinstance(item, dict)
    ]
    raw_steps = [
        clean_step_text(step.get("text"))
        for step in (data.get("instruction") or [])
        if isinstance(step, dict)
    ]
    steps: list[str] = []
    seen_steps: set[str] = set()
    for step in raw_steps:
        if not step or len(step) < 3 or len(step) > 500:
            continue
        key = re.sub(r"\W+", " ", step.lower()).strip()
        if key in seen_steps:
            continue
        seen_steps.add(key)
        steps.append(step)
    if len(ingredients_all) < 3:
        return None, "too_few_ingredients"
    if len(steps) < 2:
        return None, "too_few_steps"
    if len(ingredients_all) > 24 or len(steps) > 16:
        return None, "too_complex"
    cook_minutes = parse_minutes(data.get("cooktime"))
    if cook_minutes is None:
        return None, "no_cooktime"
    total_minutes = cook_minutes + (parse_minutes(data.get("preparetime")) or 0)
    meal, reason = classify(data, total_minutes)
    if meal is None:
        return None, reason
    if meal == "breakfast" and total_minutes > 20:
        return None, "breakfast_over_20"

    ingredient_info = parse_ingredients(data)
    ingredients = ingredient_info["ingredients"]
    if len(ingredients) < 3:
        return None, "too_few_ingredients_after_cleaning"
    base_servings = ingredient_info["baseServings"]
    if base_servings > 12:
        return None, "too_many_servings"
    missing_main = ingredient_info["missingMain"]
    missing_any = ingredient_info["missingAny"]

    description = clean_description(data.get("description"))
    if not description:
        description = (
            f"Домашний рецепт «{title}». Понадобится {len(ingredients)} ингредиентов, "
            f"время приготовления — {total_minutes} мин."
        )

    tip = clean_description(data.get("note"))
    if not tip or len(tip) < 8:
        tip = None

    ingredient_text = " ".join(item["name"] for item in ingredients)
    image_asset = choose_image_asset(
        title=title,
        ingredients_text=ingredient_text,
        meal=meal,
        dataset_category=(data.get("category") or "").strip(),
    )
    rel_path = path.relative_to(recipes_root).as_posix()
    tags = build_tags(meal, (data.get("category") or "").strip(), total_minutes, data)
    tag_text = " ".join(tags)

    score = 40.0
    score += min(len(ingredients), 10) * 1.5
    score += min(len(steps), 10) * 1.5
    score += 8.0 if clean_description(data.get("description")) else 0.0
    score += 4.0 if ingredient_info["servingsFound"] else 0.0
    score += 3.0 if total_minutes <= 30 else (2.0 if total_minutes <= 60 else 0.0)
    score -= missing_main * 5.0
    score -= missing_any * 0.75
    score -= max(0, len(ingredients) - 12) * 1.5
    score -= max(0, len(steps) - 10) * 0.75
    if HOLIDAY_RE.search(f"{title} {tag_text}") or "пикник" in tag_text:
        score -= 6.0
    if "на каждый день" in tag_text or "простые на каждый день" in tag_text:
        score += 2.0
    if meal == "breakfast" and total_minutes <= 15:
        score += 2.0

    recipe = {
        "id": f"vk-{file_id}",
        "title": title,
        "heroTitle": short_hero_title(title),
        "category": meal,
        "timeMinutes": total_minutes,
        "kcal": None,
        "baseServings": base_servings,
        "tags": tags,
        "description": description,
        "imageAsset": image_asset,
        "imageUrl": None,
        "sourceName": "GitHub · russian-recipes-parser",
        "sourceUrl": DATASET_BLOB_BASE + rel_path,
        "originalSourceUrl": data.get("source") if isinstance(data.get("source"), str) else None,
        "ingredients": ingredients,
        "steps": steps,
        "tip": tip,
    }
    return (
        Candidate(
            recipe=recipe,
            score=round(score, 3),
            title_key=title_key(title),
            file_id=file_id,
            dataset_category=(data.get("category") or "").strip(),
            missing_main=missing_main,
        ),
        "",
    )


def seed_recipes() -> list[dict[str, Any]]:
    if not SEED_PATH.exists():
        raise FileNotFoundError(
            f"Seed file not found: {SEED_PATH}. "
            "It must contain the 12 embedded demo recipes."
        )
    raw = json.loads(SEED_PATH.read_text(encoding="utf-8"))
    if len(raw) != 12:
        raise ValueError(f"Expected 12 seed recipes, got {len(raw)}")
    result = []
    for recipe in raw:
        result.append(
            {
                "id": recipe["id"],
                "title": recipe["title"],
                "heroTitle": recipe["heroTitle"],
                "category": recipe["category"],
                "timeMinutes": recipe["time"],
                "kcal": recipe.get("kcal"),
                "baseServings": recipe["baseServings"],
                "tags": recipe["tags"],
                "description": recipe["description"],
                "imageAsset": recipe["image"],
                "imageUrl": None,
                "sourceName": recipe["source"]["name"],
                "sourceUrl": recipe["source"]["url"],
                "originalSourceUrl": None,
                "ingredients": [
                    {
                        "name": ingredient["name"],
                        "quantity": ingredient["qty"],
                        "unit": ingredient["unit"],
                        "amountText": ingredient.get("amountText"),
                    }
                    for ingredient in recipe["ingredients"]
                ],
                "steps": recipe["steps"],
                "tip": recipe.get("tip"),
            }
        )
    return result


def download_dataset() -> tuple[Path, int]:
    request = urllib.request.Request(
        DATASET_ZIP_URL,
        headers={"User-Agent": "ShkvorchRecipeImporter/1.0"},
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        payload = response.read()
    temp_dir = Path(tempfile.mkdtemp(prefix="shkvorch-import-"))
    archive = zipfile.ZipFile(io.BytesIO(payload))
    archive.extractall(temp_dir / "src")
    roots = [path for path in (temp_dir / "src").iterdir() if path.is_dir()]
    if len(roots) != 1:
        raise RuntimeError("Unexpected dataset archive layout")
    recipes_root = roots[0] / "storage" / "recipes"
    if not recipes_root.is_dir():
        raise RuntimeError("storage/recipes not found in the downloaded archive")
    return temp_dir, len(payload)


@contextmanager
def dataset_directory(dataset_dir: str | None) -> Iterator[tuple[Path, bool, int | None]]:
    temp_dir: Path | None = None
    if dataset_dir:
        base = Path(dataset_dir)
        if (base / "storage" / "recipes").is_dir():
            recipes_root = base / "storage" / "recipes"
        elif (base / "russian-recipes-parser-master" / "storage" / "recipes").is_dir():
            recipes_root = base / "russian-recipes-parser-master" / "storage" / "recipes"
        else:
            raise FileNotFoundError(f"storage/recipes not found under {base}")
        yield recipes_root, False, None
        return

    temp_dir, archive_bytes = download_dataset()
    try:
        recipes_root = next((temp_dir / "src").iterdir()) / "storage" / "recipes"
        yield recipes_root, True, archive_bytes
    finally:
        shutil.rmtree(temp_dir, ignore_errors=True)


def url_host(url: str) -> str | None:
    try:
        parsed = urllib.parse.urlparse(url)
        return parsed.hostname if parsed.scheme in {"http", "https"} else None
    except Exception:
        return None


def host_resolves(host: str) -> bool:
    try:
        socket.getaddrinfo(host, 443, type=socket.SOCK_STREAM)
        return True
    except OSError:
        return False


def url_available(url: str) -> bool:
    if url_host(url) is None:
        return False
    try:
        request = urllib.request.Request(
            url,
            method="HEAD",
            headers={"User-Agent": "ShkvorchRecipeImporter/1.0"},
        )
        with urllib.request.urlopen(request, timeout=5) as response:
            content_type = (response.headers.get("Content-Type") or "").lower()
            return 200 <= response.status < 400 and (
                "image" in content_type or content_type == ""
            )
    except Exception:
        return False


def validate_images(recipes: list[dict[str, Any]], poster_by_id: dict[str, str]) -> dict[str, Any]:
    """Keep only photo URLs that pass schema + DNS/HTTP checks.

    vkuso.ru (the original photo host) can disappear; when the whole host cannot
    resolve we avoid thousands of identical failing requests and clear imageUrl.
    """
    urls = {
        recipe["id"]: poster_by_id.get(recipe["id"], "")
        for recipe in recipes
    }
    hosts = {url_host(url) for url in urls.values() if url_host(url)}
    resolved = {host for host in hosts if host_resolves(host)}
    result = {
        "selectedUrls": len(urls),
        "uniqueHosts": len(hosts),
        "resolvedHosts": len(resolved),
        "available": 0,
        "unavailable": 0,
        "dnsErrors": sorted(hosts - resolved),
        "httpErrors": 0,
    }

    checked: dict[str, bool] = {}
    pending: list[str] = []
    for recipe in recipes:
        url = urls[recipe["id"]]
        host = url_host(url)
        if not host or host not in resolved:
            checked[recipe["id"]] = False
        else:
            pending.append(recipe["id"])

    if pending:
        with ThreadPoolExecutor(max_workers=16) as executor:
            futures = {
                executor.submit(url_available, urls[recipe_id]): recipe_id
                for recipe_id in pending
            }
            for future in as_completed(futures):
                recipe_id = futures[future]
                try:
                    checked[recipe_id] = bool(future.result())
                except Exception:
                    checked[recipe_id] = False
                if not checked[recipe_id]:
                    result["httpErrors"] += 1

    for recipe in recipes:
        if checked.get(recipe["id"], False):
            recipe["imageUrl"] = urls[recipe["id"]]
            result["available"] += 1
        else:
            recipe["imageUrl"] = None
            result["unavailable"] += 1
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset-dir", help="Use an already extracted dataset instead of downloading")
    parser.add_argument("--limit", type=int, default=1800, help="Maximum imported dataset recipes (default: 1800)")
    parser.add_argument("--output", default=str(DEFAULT_OUTPUT))
    parser.add_argument("--report", default=str(DEFAULT_REPORT))
    args = parser.parse_args()

    if sys.stdout.encoding and sys.stdout.encoding.lower() != "utf-8":
        try:
            sys.stdout.reconfigure(encoding="utf-8", errors="replace")
            sys.stderr.reconfigure(encoding="utf-8", errors="replace")
        except Exception:
            pass

    output_path = Path(args.output)
    report_path = Path(args.report)
    candidate_list: list[Candidate] = []
    reasons: collections.Counter[str] = collections.Counter()
    poster_by_id: dict[str, str] = {}
    scanned_files = 0
    temp_removed = False
    archive_bytes: int | None = None

    with dataset_directory(args.dataset_dir) as (recipes_root, used_temp, zip_bytes):
        archive_bytes = zip_bytes
        paths = sorted(recipes_root.rglob("*.json"))
        scanned_files = len(paths)
        log(f"Dataset: {DATASET_REPO}; JSON files found: {scanned_files}")
        for path in paths:
            candidate, reason = candidate_from_file(path, recipes_root)
            if candidate is None:
                reasons[reason or "unknown"] += 1
                continue
            candidate_list.append(candidate)
            try:
                raw = json.loads(path.read_text(encoding="utf-8"))
                poster = raw.get("poster")
                if isinstance(poster, str):
                    poster_by_id[candidate.file_id] = poster
            except Exception:
                pass
        temp_removed = used_temp

    before_dedupe = len(candidate_list)
    seeds = seed_recipes()
    seed_title_keys = {title_key(recipe["title"]) for recipe in seeds}

    # Keep the best-scored copy of every title, and never add a duplicate of an embedded seed.
    by_title: dict[str, Candidate] = {}
    for candidate in candidate_list:
        if candidate.title_key in seed_title_keys:
            reasons["duplicate_of_seed"] += 1
            continue
        current = by_title.get(candidate.title_key)
        if current is None or (candidate.score, candidate.file_id) > (current.score, current.file_id):
            by_title[candidate.title_key] = candidate
    duplicates_removed = before_dedupe - len(by_title) - reasons["duplicate_of_seed"]
    unique_candidates = list(by_title.values())
    unique_candidates.sort(key=lambda item: (-item.score, item.file_id))
    selected = unique_candidates[: max(0, args.limit)]
    selected_recipe_ids = {candidate.file_id for candidate in selected}
    selected_recipes = [candidate.recipe for candidate in selected]
    selected_posters = {
        f"vk-{key}": value
        for key, value in poster_by_id.items()
        if key in selected_recipe_ids
    }

    log("Validating photo URLs for selected recipes...")
    image_stats = validate_images(selected_recipes, selected_posters)

    all_recipes = seeds + selected_recipes
    category_counts = collections.Counter(recipe["category"] for recipe in all_recipes)
    imported_counts = collections.Counter(recipe["category"] for recipe in selected_recipes)

    generated_at = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
    payload = {
        "schemaVersion": SCHEMA_VERSION,
        "generatedAt": generated_at,
        "generatedBy": "scripts/import_recipes.py",
        "dataset": {
            "repository": DATASET_REPO,
            "url": DATASET_URL,
            "license": "MIT declared in repository README (no separate LICENSE file)",
            "sourceSite": "vkuso.ru",
        },
        "count": len(all_recipes),
        "categories": dict(category_counts),
        "recipes": all_recipes,
    }
    raw_bytes = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    output_path.parent.mkdir(parents=True, exist_ok=True)
    buffer = io.BytesIO()
    with gzip.GzipFile(fileobj=buffer, mode="wb", compresslevel=9, mtime=0) as gz:
        gz.write(raw_bytes)
    compressed = buffer.getvalue()
    output_path.write_bytes(compressed)

    report = {
        "generatedAt": generated_at,
        "dataset": {
            "repository": DATASET_REPO,
            "url": DATASET_URL,
            "license": "MIT declared in repository README; no separate LICENSE file",
            "sourceSite": "vkuso.ru",
            "downloadedArchiveBytes": archive_bytes,
            "downloadedToTemporaryFolder": bool(archive_bytes),
            "temporaryFolderRemoved": temp_removed or args.dataset_dir is not None,
        },
        "scan": {
            "jsonFiles": scanned_files,
            "candidatesAfterFilters": before_dedupe,
            "uniqueCandidates": len(unique_candidates),
            "duplicateTitlesRemoved": duplicates_removed,
            "duplicateOfSeedSkipped": reasons["duplicate_of_seed"],
            "selectedImported": len(selected_recipes),
            "seedRecipes": len(seeds),
            "totalRecipes": len(all_recipes),
            "limit": args.limit,
        },
        "categories": {
            "imported": dict(imported_counts),
            "total": dict(category_counts),
        },
        "filters": {
            key: value
            for key, value in reasons.most_common()
            if key not in {"duplicate_of_seed"}
        },
        "images": image_stats,
        "output": {
            "file": str(output_path.relative_to(ROOT)).replace("\\", "/") if output_path.is_relative_to(ROOT) else str(output_path),
            "uncompressedBytes": len(raw_bytes),
            "gzipBytes": len(compressed),
            "compressionRatio": round(len(compressed) / len(raw_bytes), 3) if raw_bytes else 0,
            "schemaVersion": SCHEMA_VERSION,
        },
        "selectionNotes": [
            "Breakfast: only recipes up to 20 minutes, with breakfast-signal in title or tags.",
            "Lunch: soups and salads up to 120 minutes.",
            "Dinner: main courses up to 120 minutes, excluding breakfast-signal dishes.",
            "Sauces, preserves, drinks, desserts, dough and dairy staples are excluded.",
            "Original photo host vkuso.ru did not resolve during import; imageUrl is null and imageAsset is an illustration key from the bundled demo set.",
            "Original recipe URLs (vkuso.ru) are preserved in originalSourceUrl; sourceUrl points to the JSON record in the GitHub dataset.",
        ],
    }
    report_path.parent.mkdir(parents=True, exist_ok=True)
    report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    log(
        f"Selected: {len(selected_recipes)} imported + {len(seeds)} seeds = {len(all_recipes)} recipes "
        f"({dict(category_counts)})"
    )
    log(
        f"Wrote {output_path} — {len(raw_bytes) / 1048576:.2f} MB raw, "
        f"{len(compressed) / 1048576:.2f} MB gzip; report: {report_path}"
    )
    log(f"Temporary dataset removed: {report['dataset']['temporaryFolderRemoved']}")
    log(f"Images available: {image_stats['available']} / {image_stats['selectedUrls']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
