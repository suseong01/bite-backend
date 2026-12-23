#!/usr/bin/env python3
"""
더미 시드(`dummy_data.py`)가 리뷰 사진으로 쓰는 음식 사진을 모으고 내려받는다. (이슈 #101)

** 로컬 개발·더미 데이터 전용이다. **
- 사진은 Wikimedia Commons 의 CC0·퍼블릭 도메인·CC BY·CC BY-SA 라이선스 파일만 쓴다.
  파일 목록·작가·라이선스는 `scripts/dummy_images_manifest.json` 에 남기고(저장소에 포함), 이미지 파일 자체는 올리지 않는다.
- 시드 사진의 S3 key 는 `dummy/<분야 id>/<NN>.jpg` 이고, 같은 key 를 여러 리뷰가 함께 쓴다.
  그래서 시드 리뷰를 API 로 지우면(ReviewDeleteService → deleteQuietly) 다른 리뷰의 사진이 깨질 수 있다.
  시드 회원은 비밀번호가 없어 로그인할 수 없으므로 일반 경로로는 생기지 않는다.
- 공개 서비스 화면에 쓰려면 라이선스(CC BY / CC BY-SA 저작자 표시)를 따로 확인한다.

필요 패키지: 없음(Python 3.10+ 표준 라이브러리). 항상 프로젝트 루트에서 실행한다.

    py -3 scripts/fetch_dummy_images.py manifest    # Commons 에서 후보를 찾아 manifest 를 (다시) 만든다
    py -3 scripts/fetch_dummy_images.py download    # manifest 대로 data/dummy_images/ 에 내려받는다
    py -3 scripts/fetch_dummy_images.py check       # manifest 와 내려받은 파일이 맞는지 확인한다

내려받은 뒤 S3 에 올리는 것은 사람이 한다(자격증명은 이 스크립트가 다루지 않는다).

    aws s3 sync data/dummy_images/dummy s3://$S3_BUCKET/dummy/
"""

from __future__ import annotations

import argparse
import html
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zlib
from pathlib import Path
from typing import Dict, List, Optional

API = "https://commons.wikimedia.org/w/api.php"
USER_AGENT = "bite-seed-image-fetcher/1.0 (dummy data for a student project)"
MANIFEST_PATH = Path("scripts/dummy_images_manifest.json")
EXCLUDE_PATH = Path("scripts/dummy_images_exclude.json")  # 눈으로 보고 뺀 파일 제목(음식이 아니거나 화질·구도가 나쁜 것)
CACHE_DIR = Path("data/dummy_images/.cache")  # 카테고리 조회 결과 캐시(다시 만들 때 요청을 아낀다)
OUT_DIR = Path("data/dummy_images")
PER_CATEGORY = 20  # 분야당 사진 수. dummy_data.py 의 PHOTOS_PER_CATEGORY 와 같아야 한다
THUMB_WIDTH = 1024
MIN_WIDTH, MIN_HEIGHT = 800, 600
REQUEST_GAP_SECONDS = 5  # Commons 는 빠른 연속 요청에 429 를 준다
ALLOWED_LICENSE = re.compile(r"^(CC0|CC BY(-SA)? \d|Public domain|PD[ -])", re.IGNORECASE)

# 시드 분야 id → 사진을 찾을 Commons 카테고리들(여러 개에서 번갈아 뽑아 메뉴가 고르게 섞이게 한다)
SOURCES: Dict[int, List[str]] = {
    1: ["Bibimbap", "Bulgogi", "Galbitang", "Sundubu-jjigae", "Doenjang-jjigae", "Kimchi-jjigae",
        "Samgyeopsal-gui", "Japchae", "Korean barbecue", "Korean cuisine"],
    2: ["Jajangmyeon", "Jjamppong", "Tangsuyuk", "Mapo doufu", "Fried rice", "Chinese cuisine"],
    3: ["Sushi", "Ramen", "Tonkatsu", "Udon", "Sashimi", "Gyudon", "Japanese cuisine"],
    4: ["Pasta", "Spaghetti", "Lasagna", "Steaks", "Beefsteaks", "Pizzas", "Pizza margherita", "Risotto",
        "Carbonara", "Gnocchi", "Ravioli", "Pasta dishes"],
    5: ["Tteokbokki", "Gimbap", "Sundae (food)", "Korean fried food", "Eomuk", "Korean street food"],
    6: ["Coffee drinks", "Caffè latte", "Croissants", "Cakes", "Scones", "Cappuccino"],
    7: ["Hamburgers", "Cheeseburgers", "French fries", "Fried chicken", "Chicken nuggets", "Hot dogs",
        "Onion rings", "Chicken sandwiches"],
    8: ["Highball", "Beer glasses", "Draft beer", "Soju", "Cocktails", "Mojitos", "Beer", "Fish and chips",
        "Nachos", "Mixed drinks", "Pub food"],
    9: ["Sandwiches", "Wraps (food)", "Omelettes", "Dumplings", "Soups", "Pancakes", "Bento", "Lunch boxes",
        "Salads"],
}

# 사진 묶음(dummy_menus.PHOTO_GROUPS) slug → Commons 카테고리. 분야 사진에 없거나 모자라는 메뉴만 받는다(이슈 #159)
MENU_SOURCES: Dict[str, List[str]] = {
    "galbi": ["Galbi", "LA galbi"],
    "sushi": ["Nigiri sushi", "Sushi"],
    "beefnoodle": ["Beef noodle soup", "Lu rou fan"],
    "pizza": ["Pizza margherita", "Pepperoni pizzas"],
    "steak": ["Beefsteaks"],
    "risotto": ["Risotto"],
    "croissant": ["Breads of South Korea"],
    "chickenburger": ["Chicken sandwiches"],
    "fries": ["French fries"],
    "chicken": ["search:후라이드 치킨 Korea", "search:Korean fried chicken"],
    "salad": ["Salads"],
    "dumpling": ["search:만두 dumpling Korea", "Jiaozi"],
    "gukbap": ["Dwaeji-gukbap", "Sundaeguk", "Gukbap"],
    "sundae": ["search:순대", "search:Sundae sausage Korean"],
    "suyuk": ["Bossam", "Jokbal"],
    "naengmyeon": ["Naengmyeon"],
    "kalguksu": ["Kalguksu", "Sujebi"],
    "makguksu": ["Makguksu", "Soba"],
    "guksu": ["search:잔치국수", "search:비빔국수"],
    "jeon": ["Pajeon", "Jeon (food)"],
    "samgyeopsal": ["search:삼겹살", "search:samgyeopsal"],
    "jeyuk": ["search:제육볶음", "search:낙지볶음"],
    "jjigae": ["search:김치찌개", "search:된장찌개"],
    "tofu": ["search:순두부찌개", "search:두부 Korean tofu dish"],
    "dakgalbi": ["search:닭갈비", "search:dakgalbi"],
    "samgyetang": ["Samgyetang", "Baeksuk"],
    "gamjatang": ["search:감자탕", "search:해장국"],
    "gomtang": ["Seolleongtang", "Gomguk"],
    "chueotang": ["search:추어탕", "search:chueotang"],
    "maeuntang": ["search:매운탕", "search:maeuntang"],
    "agujjim": ["Agu-jjim", "Jjim"],
    "gejang": ["Gejang"],
    "eel": ["Unadon", "Jangeo-gui"],
    "gopchang": ["search:곱창", "search:gopchang"],
    "shellfish": ["search:조개구이", "search:grilled clams Korea"],
    "juk": ["Juk"],
    "beef": ["Hanwoo", "Yukhoe"],
    "duck": ["Roast duck"],
    "cake": ["Cakes"],
    "bingsu": ["Patbingsu", "Bingsu"],
    "pho": ["Pho", "Bún chả"],
    "thai": ["Phat Thai", "Tom yam"],
    "yangkkochi": ["Chuan (food)", "Yakitori"],
    "taco": ["Tacos", "Burritos"],
    "course": ["Haute cuisine", "Amuse-bouche"],
    "vegan": ["Vegan food"],
}
PER_MENU = 10


class Throttle:
    """요청 사이에 간격을 두고, 429·5xx 는 늘려 가며 다시 시도한다."""

    def __init__(self) -> None:
        self.last = 0.0

    def get(self, url: str) -> bytes:
        for attempt in range(6):
            wait = REQUEST_GAP_SECONDS - (time.monotonic() - self.last)
            if wait > 0:
                time.sleep(wait)
            self.last = time.monotonic()
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            try:
                with urllib.request.urlopen(req, timeout=60) as resp:
                    return resp.read()
            except urllib.error.HTTPError as e:
                if e.code not in (429, 500, 502, 503, 504) or attempt == 5:
                    raise
                time.sleep(30 * (attempt + 1))
            except urllib.error.URLError:
                if attempt == 5:
                    raise
                time.sleep(3 * (attempt + 1))
        raise RuntimeError("unreachable")


def _plain(value: str) -> str:
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", value or ""))).strip()


def query_category(net: Throttle, category: str, limit: int = 100) -> List[dict]:
    name = re.sub(r"[^A-Za-z0-9_-]+", "_", category)
    if not category.isascii():  # 한글 검색어는 이름이 겹치지 않게 해시를 붙인다
        name += f"{zlib.crc32(category.encode('utf-8')):08x}"
    cache = CACHE_DIR / (name + ".json")
    if cache.exists():
        return json.loads(cache.read_text(encoding="utf-8"))
    found = _query_category(net, category, limit)
    cache.parent.mkdir(parents=True, exist_ok=True)
    cache.write_text(json.dumps(found, ensure_ascii=False), encoding="utf-8")
    return found


def _query_category(net: Throttle, category: str, limit: int) -> List[dict]:
    """카테고리의 파일 중 조건(JPEG·크기·라이선스)에 맞는 후보. 제목 순으로 정렬해 항상 같은 순서가 나온다."""
    found: List[dict] = []
    cont: Dict[str, str] = {}
    while len(found) < limit:
        if category.startswith("search:"):  # 분류가 없는 음식은 파일 검색으로 찾는다
            source = {"generator": "search", "gsrsearch": category[len("search:"):], "gsrnamespace": "6",
                      "gsrlimit": "50"}
        else:
            source = {"generator": "categorymembers", "gcmtitle": "Category:" + category, "gcmtype": "file",
                      "gcmlimit": "50"}
        params = {
            "action": "query", "format": "json", **source,
            "prop": "imageinfo", "iiprop": "url|mime|size|extmetadata", "iiurlwidth": str(THUMB_WIDTH),
            "iiextmetadatafilter": "LicenseShortName|Artist",
        }
        params.update(cont)
        data = json.loads(net.get(API + "?" + urllib.parse.urlencode(params)))
        if "error" in data:  # 요청 제한 같은 오류 응답을 "후보 없음"으로 캐시하지 않는다
            raise RuntimeError(f"Commons 오류: {data['error'].get('code')}")
        for page in (data.get("query", {}).get("pages") or {}).values():
            info = (page.get("imageinfo") or [None])[0]
            if not info or info.get("mime") != "image/jpeg":
                continue
            if info.get("width", 0) < MIN_WIDTH or info.get("height", 0) < MIN_HEIGHT:
                continue
            meta = info.get("extmetadata") or {}
            license_name = _plain((meta.get("LicenseShortName") or {}).get("value", ""))
            if not ALLOWED_LICENSE.match(license_name):
                continue
            found.append({
                "title": page["title"],
                "page_url": info.get("descriptionurl", ""),
                "thumb_url": info.get("thumburl", ""),
                "author": _plain((meta.get("Artist") or {}).get("value", "")) or "unknown",
                "license": license_name,
            })
        if "continue" not in data:
            break
        cont = {k: v for k, v in data["continue"].items()}
    found.sort(key=lambda x: x["title"])
    return found[:limit]


def build_manifest() -> dict:
    net = Throttle()
    images: List[dict] = []
    excluded = set(json.loads(EXCLUDE_PATH.read_text(encoding="utf-8"))) if EXCLUDE_PATH.exists() else set()
    used_titles: set = set(excluded)
    for category_id, sources in SOURCES.items():
        pools = []
        for name in sources:
            try:
                pools.append([c for c in query_category(net, name)])
            except urllib.error.HTTPError as e:
                print(f"  [건너뜀] {name}: HTTP {e.code}", file=sys.stderr)
                pools.append([])
            print(f"분야 {category_id} · {name}: 후보 {len(pools[-1])}")
        picked: List[dict] = []
        index = 0
        while len(picked) < PER_CATEGORY and any(index < len(p) for p in pools):
            for pool in pools:
                if index < len(pool) and len(picked) < PER_CATEGORY and pool[index]["title"] not in used_titles:
                    used_titles.add(pool[index]["title"])
                    picked.append(pool[index])
            index += 1
        if len(picked) < PER_CATEGORY:
            print(f"[경고] 분야 {category_id}: {len(picked)}장뿐입니다(목표 {PER_CATEGORY}). SOURCES 를 늘리세요.",
                  file=sys.stderr)
        for n, item in enumerate(picked, 1):
            images.append({"key": f"dummy/{category_id}/{n:02d}.jpg", "category_id": category_id, **item})
    return {
        "note": "더미 시드 전용 사진 목록. 출처 Wikimedia Commons, 라이선스·작가는 항목별로 표기. 이슈 #101",
        "per_category": PER_CATEGORY,
        "images": images,
    }


def add_menu_images(manifest: dict, net: Throttle) -> dict:
    """분야 사진은 그대로 두고(이미 S3 에 올라가 있다) 메뉴 사진 항목만 다시 만든다."""
    images = [i for i in manifest["images"] if not i["key"].startswith("dummy/menu/")]
    excluded = set(json.loads(EXCLUDE_PATH.read_text(encoding="utf-8"))) if EXCLUDE_PATH.exists() else set()
    used_titles = excluded | {i["title"] for i in images}
    for slug, sources in MENU_SOURCES.items():
        pools = []
        for name in sources:
            for attempt in range(3):
                try:
                    pools.append(query_category(net, name))
                    break
                except RuntimeError as e:  # 검색 서버가 바쁘면 잠시 뒤 다시 시도한다
                    if attempt == 2:
                        print(f"  [건너뜀] {name}: {e}", file=sys.stderr)
                        pools.append([])
                    else:
                        time.sleep(30)
        picked: List[dict] = []
        for index in range(max((len(p) for p in pools), default=0)):
            for pool in pools:
                if index < len(pool) and len(picked) < PER_MENU and pool[index]["title"] not in used_titles:
                    used_titles.add(pool[index]["title"])
                    picked.append(pool[index])
        print(f"메뉴 {slug}: {len(picked)}장 (후보 {', '.join(str(len(p)) for p in pools)})")
        images += [{"key": f"dummy/menu/{slug}/{n:02d}.jpg", "category_id": 0, **item}
                   for n, item in enumerate(picked, 1)]
    return {**manifest, "images": images}


def cmd_menu_manifest(_: argparse.Namespace) -> None:
    manifest = add_menu_images(load_manifest(), Throttle())
    MANIFEST_PATH.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"저장: {MANIFEST_PATH} ({len(manifest['images'])}장)")


def load_manifest() -> dict:
    return json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))


def cmd_manifest(_: argparse.Namespace) -> None:
    manifest = build_manifest()
    MANIFEST_PATH.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"저장: {MANIFEST_PATH} ({len(manifest['images'])}장)")


def cmd_download(_: argparse.Namespace) -> None:
    net = Throttle()
    images = load_manifest()["images"]
    done = skipped = failed = 0
    for item in images:
        path = OUT_DIR / item["key"]
        if path.exists() and path.stat().st_size > 0:
            skipped += 1
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        try:
            body = net.get(item["thumb_url"])
        except urllib.error.HTTPError as e:
            print(f"[실패] {item['key']}: HTTP {e.code} {item['title']}", file=sys.stderr)
            failed += 1
            continue
        if not body.startswith(b"\xff\xd8"):
            print(f"[실패] {item['key']}: JPEG 가 아닙니다 {item['title']}", file=sys.stderr)
            failed += 1
            continue
        path.write_bytes(body)
        done += 1
    print(f"내려받음 {done}, 이미 있음 {skipped}, 실패 {failed} → {OUT_DIR}")
    if failed:
        sys.exit(1)


def cmd_check(_: argparse.Namespace) -> None:
    manifest = load_manifest()
    missing = [i["key"] for i in manifest["images"] if not (OUT_DIR / i["key"]).exists()]
    per: Dict[int, int] = {}
    for i in manifest["images"]:
        if i["category_id"]:  # 메뉴 사진(0)은 장수 목표가 없다
            per[i["category_id"]] = per.get(i["category_id"], 0) + 1
    print("분야별 장수:", ", ".join(f"{k}={v}" for k, v in sorted(per.items())))
    short = [k for k, v in per.items() if v < manifest["per_category"]]
    if missing:
        print(f"[없음] 내려받지 않은 파일 {len(missing)}개: {', '.join(missing[:5])} ...")
    if short:
        print(f"[부족] 목표({manifest['per_category']}장) 미만인 분야: {short}")
    if missing or short:
        sys.exit(1)
    print("OK")


def main(argv: Optional[List[str]] = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("manifest").set_defaults(func=cmd_manifest)
    sub.add_parser("menu-manifest").set_defaults(func=cmd_menu_manifest)
    sub.add_parser("download").set_defaults(func=cmd_download)
    sub.add_parser("check").set_defaults(func=cmd_check)
    sys.stdout.reconfigure(encoding="utf-8")
    args = parser.parse_args(argv)
    args.func(args)


if __name__ == "__main__":
    main()
