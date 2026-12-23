#!/usr/bin/env python3
"""
한국관광공사 TourAPI 의 음식점 목록을 받아 `store` 와 이름·좌표로 연결하고 연결률을 보고한다. (이슈 #159)
더미 시드의 가게 선정에 쓴다. DB 는 읽기만 한다.

필요 패키지: 없음(Python 3.9+ 표준 라이브러리). docker 의 `bite-mysql` 컨테이너(가게 적재 완료)가 필요하다.
인증키는 환경변수 TOUR_API_SERVICE_KEY(디코딩된 원문)로만 받는다. 키와 요청 주소는 출력하지 않는다.
항상 프로젝트 루트에서 실행한다.

    python3 scripts/match_tourapi.py              # 목록을 받아(받은 적이 있으면 재사용) 연결
    python3 scripts/match_tourapi.py --refresh    # 목록을 다시 받는다

결과: data/dummy/tourapi_places.json(받은 목록), data/dummy/tourapi_match.tsv(연결 결과). 둘 다 저장소에 올리지 않는다.
"""

from __future__ import annotations

import argparse
import json
import math
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

import dummy_data as sd

API_URL = "https://apis.data.go.kr/B551011/KorService2/areaBasedList2"
RESTAURANT_CONTENT_TYPE = "39"
PAGE_SIZE = 1000
PLACES_PATH = sd.OUT_DIR / "tourapi_places.json"
MATCH_PATH = sd.OUT_DIR / "tourapi_match.tsv"
SAME_NAME_METERS = 100  # 이름이 같으면 이 거리까지 같은 가게로 본다
CONTAINED_NAME_METERS = 50  # 포함 관계는 앱의 대표사진 조회(FUNC-STORE-008)와 같은 반경만 본다
MIN_CONTAINED_LENGTH = 2
CELL_DEGREES = 0.002  # 격자 한 칸. 위도·경도 모두 위 반경보다 커서 주변 9칸만 보면 된다

# 이름 정규화 규칙은 StoreKakaoNormalizer(FUNC-STORE-012)와 같다
COMPANY = re.compile(r"\(주\)|㈜|주식회사")
PARENTHESIZED = re.compile(r"\([^)]*\)")
TRAILING_BRANCH = re.compile(r"(?<=\S)\s+(?!\S*반점$)\S+점$")
NOT_LETTER_OR_DIGIT = re.compile(r"[\W_]")
BRANCH_SUFFIX = re.compile(r"(?<=.)(본점|점)$")


@dataclass(frozen=True)
class Place:
    content_id: str
    title: str
    lat: float
    lng: float
    image: str
    license_type: str  # 공공누리 유형(cpyrhtDivCd). 사진이 없으면 빈 문자열


@dataclass(frozen=True)
class Candidate:
    store_id: int
    name: str
    lat: float
    lng: float


@dataclass(frozen=True)
class Match:
    place: Place
    store_id: int
    exact: bool
    meters: float


def normalize_name(name: str) -> str:
    compact = COMPANY.sub("", name.lower())
    without_note = PARENTHESIZED.sub("", compact)
    if without_note.strip():
        compact = without_note
    compact = NOT_LETTER_OR_DIGIT.sub("", compact.replace("&", "앤"))
    return BRANCH_SUFFIX.sub("", compact)


def name_keys(name: str) -> set:
    """지점명을 붙인 이름과 뗀 이름."""
    keys = {normalize_name(name), normalize_name(TRAILING_BRANCH.sub("", name.strip(), count=1))}
    keys.discard("")
    return keys


def distance_meters(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    """수백 m 안에서 쓰는 평면 근사."""
    x = math.radians(lng2 - lng1) * math.cos(math.radians((lat1 + lat2) / 2))
    y = math.radians(lat2 - lat1)
    return math.hypot(x, y) * 6_371_000


def cell(lat: float, lng: float) -> Tuple[int, int]:
    return math.floor(lat / CELL_DEGREES), math.floor(lng / CELL_DEGREES)


def neighbor_cells(lat: float, lng: float) -> List[Tuple[int, int]]:
    row, col = cell(lat, lng)
    return [(row + i, col + j) for i in (-1, 0, 1) for j in (-1, 0, 1)]


def _contained(a: str, b: str) -> bool:
    shorter, longer = sorted((a, b), key=len)
    return len(shorter) >= MIN_CONTAINED_LENGTH and shorter in longer


def match_places(places: Sequence[Place], grid: Dict[Tuple[int, int], List[Candidate]]) -> List[Match]:
    """장소마다 가게를 하나 고른다. 이름이 같은 곳이 먼저고, 그다음이 가까운 곳이다.
    한 가게는 한 장소에만 연결한다."""
    found: List[Match] = []
    for place in places:
        keys = name_keys(place.title)
        for key in neighbor_cells(place.lat, place.lng):
            for store in grid.get(key, []):
                meters = distance_meters(place.lat, place.lng, store.lat, store.lng)
                if meters > SAME_NAME_METERS:
                    continue
                store_keys = name_keys(store.name)
                if keys & store_keys:
                    found.append(Match(place, store.store_id, True, meters))
                elif meters <= CONTAINED_NAME_METERS and any(_contained(a, b) for a in keys for b in store_keys):
                    found.append(Match(place, store.store_id, False, meters))
    found.sort(key=lambda m: (not m.exact, m.meters, m.place.content_id, m.store_id))
    used_places: set = set()
    used_stores: set = set()
    matches: List[Match] = []
    for m in found:
        if m.place.content_id in used_places or m.store_id in used_stores:
            continue
        used_places.add(m.place.content_id)
        used_stores.add(m.store_id)
        matches.append(m)
    return matches


def parse_page(body: str) -> Tuple[List[Place], int]:
    """응답 한 쪽을 (장소 목록, 전체 건수)로 바꾼다. 좌표가 없는 장소는 뺀다."""
    response = json.loads(body).get("response") or {}
    code = (response.get("header") or {}).get("resultCode")
    if code != "0000":
        raise ValueError(f"TourAPI 결과 코드가 정상이 아닙니다: {code}")
    data = response["body"]
    items = data.get("items") or {}
    rows = items.get("item", [])
    places: List[Place] = []
    for row in [rows] if isinstance(rows, dict) else rows:
        try:
            lat, lng = float(row["mapy"]), float(row["mapx"])
        except (KeyError, ValueError):
            continue
        if not lat or not lng:
            continue
        image = row.get("firstimage") or ""
        places.append(Place(str(row["contentid"]), row.get("title") or "", lat, lng, image,
                            (row.get("cpyrhtDivCd") or "") if image else ""))
    return places, int(data["totalCount"])


def fetch_places(service_key: str) -> List[Place]:
    places: List[Place] = []
    for page in range(1, 1000):
        query = urllib.parse.urlencode({
            "serviceKey": service_key, "MobileOS": "ETC", "MobileApp": "BITE", "_type": "json",
            "contentTypeId": RESTAURANT_CONTENT_TYPE, "numOfRows": PAGE_SIZE, "pageNo": page,
        })
        # 예외 메시지에는 인증키가 든 주소가 있을 수 있어 종류만 남긴다
        try:
            with urllib.request.urlopen(f"{API_URL}?{query}", timeout=60) as resp:
                body = resp.read().decode("utf-8")
            rows, total = parse_page(body)
        except urllib.error.HTTPError as e:
            sys.exit(f"[오류] TourAPI 호출 실패: HTTP {e.code}")
        except (urllib.error.URLError, OSError) as e:
            sys.exit(f"[오류] TourAPI 연결 실패: {type(e).__name__}")
        except (ValueError, KeyError) as e:
            sys.exit(f"[오류] TourAPI 응답을 읽지 못했습니다({type(e).__name__}). 키와 활용신청 상태를 확인하세요.")
        places.extend(rows)
        print(f"  {page}쪽: 누적 {len(places)} / 전체 {total}")
        if page * PAGE_SIZE >= total:
            break
    return places


def load_places(refresh: bool) -> List[Place]:
    if PLACES_PATH.exists() and not refresh:
        return [Place(**row) for row in json.loads(PLACES_PATH.read_text(encoding="utf-8"))]
    service_key = os.environ.get("TOUR_API_SERVICE_KEY", "").strip()
    if not service_key:
        sys.exit("[중단] 환경변수 TOUR_API_SERVICE_KEY 가 없습니다.")
    places = fetch_places(service_key)
    PLACES_PATH.parent.mkdir(parents=True, exist_ok=True)
    PLACES_PATH.write_text(json.dumps([vars(p) for p in places], ensure_ascii=False), encoding="utf-8")
    return places


def load_grid(db: sd.Db, places: Sequence[Place]) -> Dict[Tuple[int, int], List[Candidate]]:
    """장소 주변 칸에 있는 영업 중(휴업 포함) 가게만 격자에 담는다."""
    wanted = {key for p in places for key in neighbor_cells(p.lat, p.lng)}
    grid: Dict[Tuple[int, int], List[Candidate]] = {}
    rows = db.rows("SELECT id, lat, lng, name FROM store WHERE status IN ('OPEN', 'SUSPENDED') "
                   "AND geocode_status = 'OK'")
    for row in rows:
        lat, lng = float(row[1]), float(row[2])
        key = cell(lat, lng)
        if key in wanted:
            grid.setdefault(key, []).append(Candidate(int(row[0]), row[3], lat, lng))
    return grid


def report(places: Sequence[Place], matches: Sequence[Match]) -> str:
    def pct(part: int, whole: int) -> str:
        return f"{part * 100 / whole:.1f}%" if whole else "-"

    with_image = [p for p in places if p.image]
    matched_image = [m for m in matches if m.place.image]
    licenses = Counter(m.place.license_type or "(표시 없음)" for m in matched_image)
    return "\n".join([
        f"TourAPI 음식점 {len(places)}곳 (사진 있음 {len(with_image)}곳)",
        f"store 연결 {len(matches)}곳 ({pct(len(matches), len(places))}), "
        f"이름 일치 {sum(m.exact for m in matches)} / 포함 {sum(not m.exact for m in matches)}",
        f"연결된 곳 중 사진 있음 {len(matched_image)}곳",
        "사진 이용 조건(cpyrhtDivCd): " + (", ".join(f"{k} {v}" for k, v in sorted(licenses.items())) or "-"),
    ])


def main(argv: Optional[Sequence[str]] = None) -> None:
    parser = argparse.ArgumentParser(description="TourAPI 음식점과 store 연결")
    parser.add_argument("--container", default="bite-mysql", help="MySQL docker 컨테이너 이름")
    parser.add_argument("--refresh", action="store_true", help="TourAPI 목록을 다시 받는다")
    args = parser.parse_args(argv)

    places = load_places(args.refresh)
    matches = match_places(places, load_grid(sd.Db(args.container), places))
    MATCH_PATH.parent.mkdir(parents=True, exist_ok=True)
    MATCH_PATH.write_text("store_id\tcontent_id\ttitle\tlicense_type\tmeters\n" + "".join(
        f"{m.store_id}\t{m.place.content_id}\t{m.place.title}\t{m.place.license_type}\t{m.meters:.0f}\n"
        for m in sorted(matches, key=lambda m: m.store_id)), encoding="utf-8")
    print(report(places, matches))
    print(f"연결 결과: {MATCH_PATH}")


if __name__ == "__main__":
    main()
