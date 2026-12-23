#!/usr/bin/env python3
"""
수상 가게 목록(`scripts/award_stores.csv`)의 위치를 카카오 장소 검색으로 찾아 `store` 와 연결한다. (이슈 #159)
연결된 행에는 `store` 의 이름·도로명주소(공공데이터)를 CSV 에 채운다. 카카오 검색 결과는 저장하지 않는다. DB 는 읽기만 한다.

필요 패키지: 없음(Python 3.9+ 표준 라이브러리). docker 의 `bite-mysql` 컨테이너(가게 적재 완료)가 필요하다.
인증키는 환경변수 KAKAO_REST_API_KEY 로만 받고 출력하지 않는다. 항상 프로젝트 루트에서 실행한다.

    python3 scripts/locate_awards.py

결과: scripts/award_stores.csv 의 store_name·address 열, data/dummy/award_unmatched.tsv(못 찾은 가게와 이유).
"""

from __future__ import annotations

import argparse
import csv
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

import dummy_data as sd
import match_tourapi as mt

API_URL = "https://dapi.kakao.com/v2/local/search/keyword.json"
CSV_PATH = Path("scripts/award_stores.csv")
UNMATCHED_PATH = sd.OUT_DIR / "award_unmatched.tsv"
FIELDS = ["name", "sido", "address", "store_name", "cuisine", "award_type", "grade", "award_year", "source_url"]
FOOD_GROUPS = {"FD6", "CE7", ""}  # 음식점, 카페, 분류 없음
REQUEST_GAP_SECONDS = 0.1

NOT_FOUND = "카카오에서 찾지 못함"
AMBIGUOUS = "카카오 검색 결과가 여러 곳"
NO_STORE = "store 에 없음"


@dataclass(frozen=True)
class Spot:
    name: str
    address: str
    lat: float
    lng: float
    group: str


def district(address: str) -> str:
    """주소의 둘째 토막(시·군·구). 없으면 빈 문자열."""
    tokens = address.split()
    return tokens[1] if len(tokens) > 1 else ""


def pick_spot(name: str, sido: str, spots: Sequence[Spot], address: str = "") -> Tuple[Optional[Spot], str]:
    """같은 시도의 음식점 중 이름이 같은 곳, 없으면 포함 관계인 곳을 고른다. 목록에 주소가 있으면 같은 시·군·구만 본다.
    여럿이면 지점명까지 같은 곳이 하나일 때만 고른다."""
    keys = mt.name_keys(name)
    local = [s for s in spots if s.group in FOOD_GROUPS and s.address.startswith(sido)
             and (not district(address) or district(s.address) == district(address))]
    matches = [s for s in local if keys & mt.name_keys(s.name)]
    if not matches:
        matches = [s for s in local if any(mt._contained(a, b) for a in keys for b in mt.name_keys(s.name))]
    if len(matches) > 1:
        full = [s for s in matches if mt.normalize_name(s.name) == mt.normalize_name(name)]
        matches = full if len(full) == 1 else matches
    if len(matches) == 1:
        return matches[0], ""
    return None, AMBIGUOUS if matches else NOT_FOUND


def pick_store(name: str, spot: Spot, stores: Sequence[mt.Candidate]) -> Optional[mt.Candidate]:
    """장소 근처의 가게 중 목록 이름이나 카카오 이름과 맞는 곳. 거리 기준은 TourAPI 연결과 같다."""
    places = [mt.Place(str(i), title, spot.lat, spot.lng, "", "") for i, title in enumerate((spot.name, name))]
    grid: Dict[Tuple[int, int], List[mt.Candidate]] = {}
    for store in stores:
        grid.setdefault(mt.cell(store.lat, store.lng), []).append(store)
    matches = [m for p in places for m in mt.match_places([p], grid)]
    if not matches:
        return None
    best = min(matches, key=lambda m: (not m.exact, m.meters, m.store_id))
    return next(s for s in stores if s.store_id == best.store_id)


def parse_spots(body: str) -> List[Spot]:
    return [Spot(d.get("place_name", ""), d.get("road_address_name") or d.get("address_name", ""),
                 float(d["y"]), float(d["x"]), d.get("category_group_code", ""))
            for d in json.loads(body)["documents"]]


def search(api_key: str, query: str) -> List[Spot]:
    url = f"{API_URL}?{urllib.parse.urlencode({'query': query, 'size': 15})}"
    request = urllib.request.Request(url, headers={"Authorization": f"KakaoAK {api_key}"})
    try:
        with urllib.request.urlopen(request, timeout=10) as resp:
            return parse_spots(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        sys.exit(f"[오류] 카카오 호출 실패: HTTP {e.code}")
    except (urllib.error.URLError, OSError) as e:
        sys.exit(f"[오류] 카카오 연결 실패: {type(e).__name__}")


def main(argv: Optional[Sequence[str]] = None) -> None:
    parser = argparse.ArgumentParser(description="수상 가게를 store 와 연결")
    parser.add_argument("--container", default="bite-mysql", help="MySQL docker 컨테이너 이름")
    args = parser.parse_args(argv)
    api_key = os.environ.get("KAKAO_REST_API_KEY", "").strip()
    if not api_key:
        sys.exit("[중단] 환경변수 KAKAO_REST_API_KEY 가 없습니다.")

    with open(CSV_PATH, encoding="utf-8", newline="") as f:
        rows = list(csv.DictReader(f))
    spots: Dict[Tuple[str, str], Spot] = {}
    reasons: Dict[Tuple[str, str], str] = {}
    known: Dict[Tuple[str, str], str] = {}
    for r in rows:
        key = (r["sido"], r["name"])
        known[key] = known.get(key) or r["address"]
    for key, address in known.items():
        sido, name = key
        query = " ".join(filter(None, [sido, district(address), name]))
        spot, reason = pick_spot(name, sido, search(api_key, query), address)
        if spot:
            spots[key] = spot
        else:
            reasons[key] = reason
        time.sleep(REQUEST_GAP_SECONDS)

    db = sd.Db(args.container)
    grid = mt.load_grid(db, [mt.Place("", s.name, s.lat, s.lng, "", "") for s in spots.values()])
    linked: Dict[Tuple[str, str], mt.Candidate] = {}
    for key, spot in spots.items():
        nearby = [c for cell in mt.neighbor_cells(spot.lat, spot.lng) for c in grid.get(cell, [])]
        store = pick_store(key[1], spot, nearby)
        if store:
            linked[key] = store
        else:
            reasons[key] = NO_STORE

    addresses: Dict[int, str] = {}
    if linked:
        ids = ", ".join(str(s.store_id) for s in linked.values())
        addresses = {int(r[0]): "" if r[1] == "NULL" else r[1]
                     for r in db.rows(f"SELECT id, road_address FROM store WHERE id IN ({ids})")}
    for row in rows:
        store = linked.get((row["sido"], row["name"]))
        row["store_name"] = store.name if store else ""
        if store:
            row["address"] = addresses.get(store.store_id, "")
    with open(CSV_PATH, "w", encoding="utf-8", newline="") as f:
        writer = csv.DictWriter(f, FIELDS, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)
    UNMATCHED_PATH.parent.mkdir(parents=True, exist_ok=True)
    UNMATCHED_PATH.write_text("sido\tname\treason\n" + "".join(
        f"{sido}\t{name}\t{reason}\n" for (sido, name), reason in sorted(reasons.items())), encoding="utf-8")

    total = len(linked) + len(reasons)
    print(f"이름 {total}개 중 store 연결 {len(linked)}개 (서로 다른 가게 {len({s.store_id for s in linked.values()})}곳)")
    for reason in (NOT_FOUND, AMBIGUOUS, NO_STORE):
        print(f"  {reason}: {sum(r == reason for r in reasons.values())}")
    print(f"못 찾은 목록: {UNMATCHED_PATH}")


if __name__ == "__main__":
    main()
