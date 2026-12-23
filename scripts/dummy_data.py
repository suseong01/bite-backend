#!/usr/bin/env python3
"""
로컬 개발용 더미 데이터(회원·리뷰·리뷰 메뉴·팔로우)를 docker 의 `bite-mysql` 컨테이너에 적재한다.
점수 배치(FUNC-RANKING-006·007)와 랭킹·화면 개발에서 "리뷰가 많은 서비스"를 흉내 내기 위한 도구다.

** 로컬 개발 DB 전용이다. 운영 DB 에는 쓰지 않는다. **
- 대상은 `--container`(기본 bite-mysql)의 docker 컨테이너뿐이다. 접속 비밀번호는 컨테이너 환경변수를 쓰므로
  `.env` 를 읽지 않고, 이 파일과 로그에 비밀번호가 남지 않는다.
- 만드는 회원 이메일은 `seedNNNNN.<유형>@dummy.bite.test` 이고 `reset` 은 이 패턴만 지운다. 실제 가입자는 건드리지 않는다.
- 비밀번호 해시는 NULL 이라 이 회원으로는 로그인할 수 없다(비밀번호를 저장소에 두지 않기 위해서다).

필요 패키지: 없음(Python 3.10+ 표준 라이브러리). docker 와 `bite-mysql` 컨테이너(schema.sql·seed_common.sql·가게 적재 완료)가 필요하다.
항상 프로젝트 루트에서 실행한다.

    python3 scripts/dummy_data.py seed                    # (윈도우는 python3 대신 py -3) medium(기본): 회원 2천, 리뷰 약 6만
    python3 scripts/dummy_data.py seed --scale small      # 빠른 확인
    python3 scripts/dummy_data.py verify                  # 분포·랭킹 후보 수·배치 결과 요약
    python3 scripts/dummy_data.py snapshot                # 지금 DB 의 시드 데이터 전체를 파일로 저장
    python3 scripts/dummy_data.py reset                   # 시드 데이터만 삭제

리뷰 사진(review_photo, 이슈 #101): 리뷰의 97% 에 1~7장을 붙인다. 이미지는 `scripts/fetch_dummy_images.py` 로 받아 S3 의
`dummy/<분야 id>/<NN>.jpg` 에 올려 두며(리뷰들이 같은 key 를 공유), DB 에는 key 만 넣는다. 사진 생성은 별도 난수열이라
리뷰·점수 결과는 사진 유무와 상관없이 같다. 사진도 `seed`·`snapshot` 에 함께 들어간다.

`snapshot` 은 시드 데이터 전체(member·review·review_menu·review_photo·member_follow, 점수 4개 테이블 reviewer_stat·reviewer_expertise·
review_weight·store_score, 랭킹 2개 테이블 ranking·trend_keyword)를 `db/dummy/` 에 한 파일로 저장한다
(저장소에 포함, 회원·리뷰 id 는 상대값).
같은 `--scale`·`--seed` 의 스냅샷이 있으면 `seed` 는 데이터를 생성하지 않고 그 파일을 그대로 적재한다(점수·랭킹 배치 불필요).
그래서 팀원 DB 의 가게 데이터가 조금 달라도 같은 리뷰와 같은 점수가 들어간다. 스냅샷에 든 가게가 DB 에 없으면 경고하고
기존 방식으로 새로 생성한다. 스냅샷이 없거나 형식이 옛것이면 마찬가지로 생성한다.
점수 4개 테이블은 실제 배치를 돌리지 않고 `seed` 가 개발용으로 단순한 값(build_scores)을 직접 채운다.
랭킹도 마찬가지로 `seed` 가 배치 규칙(후보 리뷰 10건·리뷰어 8명 이상, 지역 × 카테고리 Top100, 트렌드 Top10, 키워드)을
흉내 내 직접 채운다(build_rankings). 기준일은 오늘(기준 시각의 날짜)과 전날 두 날이며, 전날은 순위 변동(▲·NEW)을
화면에서 볼 수 있게 오늘 값을 결정적으로 흔들어 만든다.
카테고리는 전체(0)·기본·특화 세 가지다. 특화 랭킹과 BITE 100 특화 선정이 비지 않도록, 리뷰가 몰리는 가게에 특화마다
`Scale.specialty_stores` 곳 이상을 넣고 인기도에 하한을 둔다(이슈 #151). 가게의 특화 분류(#102)가 끝난 DB 가 필요하다.
스냅샷 만드는 법(한 명이 한 번): `seed` → `snapshot`. 실제 점수 배치는 운영 로직이라 건드리지 않는다.

같은 `--seed` 와 같은 `--anchor-date` 면 같은 데이터가 나온다(기본 anchor 는 오늘이라 날짜는 매일 달라진다).
"""

from __future__ import annotations

import argparse
import bisect
import csv
import itertools
import json
import math
import random
import re
import subprocess
import sys
import zlib
from dataclasses import dataclass, field, replace
from datetime import date, datetime, time, timedelta
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Set, Tuple

from dummy_menus import CATEGORY_MENUS, PHOTO_GROUPS, menu_board

EMAIL_DOMAIN = "dummy.bite.test"
EMAIL_PATTERN = f"seed%@{EMAIL_DOMAIN}"
OUT_DIR = Path("data/dummy")  # 생성한 SQL(저장소에 올리지 않음)
SNAPSHOT_DIR = Path("db/dummy")  # 계산 결과 스냅샷(저장소에 포함, 팀원이 함께 사용)
BITE100_SQL = SNAPSHOT_DIR / "bite100_dummy.sql"  # 적재한 랭킹으로 BITE 100 선정 더미를 넣는다
BITE100_YEAR = 2025  # BITE100_SQL 의 @year 와 같아야 한다
TOURAPI_MATCH_PATH = OUT_DIR / "tourapi_match.tsv"  # match_tourapi.py 결과
AWARD_CSV_PATH = Path("scripts/award_stores.csv")  # 미쉐린·블루리본 수상 가게 목록
PHOTO_MANIFEST_PATH = Path(__file__).resolve().parent / "dummy_images_manifest.json"
INSERT_CHUNK = 2000
DEFAULT_SEED = 20261221
# 스냅샷 테이블(FK 순서): (테이블, 저장할 컬럼 또는 None=전체, 컬럼 → 상대 id 종류, 시드 범위 조건 종류).
# m=회원 id, r=리뷰 id 는 시작 번호를 빼서 저장하고 적재 때 더한다. review_menu.id 는 자동 증가라 저장하지 않는다.
SNAPSHOT_TABLES = [
    ("member", None, {"id": "m"}, "id"),
    ("review", None, {"id": "r", "member_id": "m"}, "member_id"),
    ("review_menu", ["review_id", "menu_name"], {"review_id": "r"}, "review_id"),
    # review_photo.id 는 자동 증가라 저장하지 않는다. store_id 는 가게 id 그대로(시드 가게는 스냅샷이 고정한다)
    ("review_photo", ["review_id", "member_id", "store_id", "image_key", "sort_order", "geo_verified", "taken_at",
                      "created_at"], {"review_id": "r", "member_id": "m"}, "member_id"),
    ("member_follow", None, {"follower_id": "m", "following_id": "m"}, "follower_id"),
    ("store_award", ["store_id", "award_type", "grade", "award_year", "created_by"], {"created_by": "m"},
     "created_by"),
    ("reviewer_stat", None, {"member_id": "m"}, "member_id"),
    ("reviewer_expertise", None, {"member_id": "m"}, "member_id"),
    ("review_weight", None, {"review_id": "r"}, "review_id"),
    ("store_score", None, {}, "store_id"),
    ("ranking", None, {}, "store_id"),
    ("trend_keyword", None, {}, "trend_date"),
]
# 컬럼 앞 두 개만으로는 순서가 정해지지 않는 테이블은 기본키 순서로 정렬해 스냅샷이 매번 같은 바이트가 되게 한다
SNAPSHOT_ORDER_BY = {
    "review_photo": "review_id, sort_order",
    "ranking": "ranking_type, ranking_date, region_id, category_id, rank_no",
    "trend_keyword": "trend_date, region_id, rank_no",
    "store_award": "store_id, award_type, award_year",
}
SNAPSHOT_HEADER = "-- dummy_data snapshot v6"
RANKING_DATES_PREFIX = "-- ranking_dates="  # 스냅샷이 넣는 랭킹 기준일 목록(적재 전에 같은 날짜의 기존 행을 지우는 데 쓴다)
HOT_STORES_PREFIX = "-- hot_stores="  # 리뷰가 몰리는 가게 id 목록을 적는 주석 줄(생성 SQL 첫 줄, 스냅샷 둘째 줄)

# ---------------------------------------------------------------------------
# 규모·유형 설정
# ---------------------------------------------------------------------------


@dataclass(frozen=True)
class Scale:
    members: int  # 일반 회원 수(이벤트 몰림 계정은 별도)
    hot_stores: int  # 리뷰가 몰리는 가게 수
    event_stores: int  # 이벤트성 몰림이 일어나는 가게 수
    specialty_stores: int = 0  # 리뷰가 몰리는 가게에 특화 카테고리마다 최소 몇 곳을 넣을지(모자라면 있는 만큼)
    min_region_stores: int = 0  # 시군구마다 리뷰가 몰리는 가게의 최소 수(가게가 적으면 전부)
    min_store_reviews: int = 0  # 리뷰가 몰리는 가게마다 최소 리뷰 수


SCALES: Dict[str, Scale] = {
    "small": Scale(members=300, hot_stores=500, event_stores=5, specialty_stores=20),
    "medium": Scale(members=2000, hot_stores=4000, event_stores=30, specialty_stores=60, min_region_stores=10,
                    min_store_reviews=3),
    "large": Scale(members=20000, hot_stores=40000, event_stores=300, specialty_stores=200, min_region_stores=10,
                   min_store_reviews=3),
}
EVENT_ACCOUNTS_PER_STORE = 25

# 유형 태그(이메일에 들어간다), 비율, 리뷰 수 범위, 별점 편향, 노이즈
ARCHETYPES: List[Tuple[str, float]] = [
    ("nor", 0.53),  # 일반
    ("gen", 0.10),  # 후하게 줌
    ("har", 0.08),  # 짜게 줌
    ("fiv", 0.05),  # 5점만 줌
    ("exp", 0.10),  # 한 분야에 집중한 전문가
    ("inf", 0.03),  # 리뷰 많고 팔로워 많은 영향력
    ("new", 0.06),  # 신규(리뷰 1~3건)
    ("lur", 0.05),  # 눈팅(리뷰 0건, 팔로우만)
]
REVIEW_COUNT_RANGE = {
    "nor": (5, 40),
    "gen": (8, 35),
    "har": (8, 35),
    "fiv": (10, 40),
    "exp": (40, 120),
    "inf": (60, 200),
    "new": (1, 3),
    "lur": (0, 0),
}
BIAS = {"nor": 0.0, "gen": 0.7, "har": -0.8, "exp": 0.0, "inf": 0.1, "new": 0.2}
NOISE = {"nor": 0.6, "gen": 0.6, "har": 0.6, "exp": 0.45, "inf": 0.5, "new": 0.7}
WITHDRAWN_RATE = 0.02
HIDDEN_REVIEW_RATE = 0.01
MENU_RATE = 0.6
LOCAL_SHARE = 0.85  # 리뷰 중 자기 지역(시도) 가게에 쓰는 비율
POPULARITY_EXPONENT = 0.8
SPECIALTY_POPULARITY_RANK = 0.2  # 특화 가게의 인기도 하한. 가게 수(hot_stores) 대비 이 비율 순위의 인기도(small 은 100위)
AWARD_POPULARITY_RANK = 0.03  # 수상 가게의 인기도 하한(같은 방식). 리뷰가 수상 가게에 몰린다

# 리뷰 사진(이슈 #101). key 규칙은 fetch_dummy_images.py 의 manifest 와 같다: dummy/<분야 id>/<NN>.jpg
PHOTOS_PER_CATEGORY = 20  # fetch_dummy_images.py 의 PER_CATEGORY 와 같아야 한다
PHOTO_REVIEW_RATE = 0.97  # 사진이 붙는 리뷰 비율(목표: 95% 이상)
PHOTO_COUNT_WEIGHTS = [(1, 15), (2, 25), (3, 25), (4, 15), (5, 10), (6, 6), (7, 4)]  # (장수, 가중치) 1~7장
PHOTO_SEED_SALT = 0x50484F54  # 사진용 난수열을 리뷰 생성 난수열과 분리하는 값
PHOTO_FALLBACK_CATEGORY = 9  # 사진이 없는 분야(특화 카테고리 등)는 기타 사진을 쓴다

SIDO_WEIGHT_BY_PREFIX = [
    ("서울", 0.30), ("경기", 0.15), ("부산", 0.08), ("인천", 0.05), ("대구", 0.05),
    ("대전", 0.04), ("광주", 0.04), ("울산", 0.03), ("세종", 0.01),
]  # fmt: skip
OTHER_SIDO_TOTAL = 0.25

# ---------------------------------------------------------------------------
# 리뷰 문구
# ---------------------------------------------------------------------------

# {m}=메뉴, {i}=이/가, {n}=은/는 (받침에 맞춰 붙인다). 별점 구간마다 문장과 덧붙임을 따로 둬 내용이 별점과 어긋나지 않게 한다
POSITIVE = [
    "{m} 정말 맛있었어요. 재방문 의사 100%입니다.",
    "{m} 시켰는데 맛도 좋고 양도 넉넉했어요.",
    "직원분들이 친절하고 분위기도 좋아서 또 오고 싶어요. {m} 추천합니다.",
    "웨이팅이 있어도 기다릴 만한 맛이에요. 특히 {m}{i} 최고였습니다.",
    "가성비 좋고 {m} 맛이 일품이에요. 주변에 소개하고 싶은 곳입니다.",
]
NEUTRAL = [
    "{m} 무난했어요. 특별하진 않지만 나쁘지 않았습니다.",
    "{m} 먹었는데 평범한 맛이에요. 가격은 적당했어요.",
    "분위기는 괜찮았고 {m}{n} 보통이었어요. 한 번쯤은 가볼 만합니다.",
    "{m}{n} 기대만큼은 아니었지만 서비스는 좋았어요.",
]
NEGATIVE = [
    "{m} 기대했는데 아쉬웠어요. 가격 대비 만족도가 낮았어요.",
    "서비스가 느리고 {m}도 별로였습니다. 재방문은 어려울 것 같아요.",
    "{m} 맛이 기대 이하였고 위생이 조금 걱정됐어요.",
]
POSITIVE_SUFFIX = ["", " 다음에 또 들를게요.", " 점심시간엔 붐벼요.", " 사진보다 실물이 좋아요."]
NEUTRAL_SUFFIX = ["", " 주차는 조금 불편했어요.", " 점심시간엔 붐벼요."]
NEGATIVE_SUFFIX = ["", " 주차도 불편했어요.", " 기다린 시간이 아까웠어요."]
ADJECTIVES = ["배고픈", "행복한", "느긋한", "부지런한", "씩씩한", "조용한", "용감한", "다정한", "엉뚱한", "재빠른",
              "푸근한", "깐깐한", "활발한", "차분한", "호기심많은", "든든한", "새벽의", "주말의", "퇴근길", "점심시간"]  # fmt: skip
NOUNS = ["사자", "고양이", "여우", "곰", "토끼", "펭귄", "다람쥐", "수달", "고래", "참새",
         "미식가", "탐험가", "요리사", "나그네", "산책자", "여행자", "맛객", "대식가", "소식가", "단골"]  # fmt: skip

# ---------------------------------------------------------------------------
# 데이터 모델
# ---------------------------------------------------------------------------


@dataclass(frozen=True)
class Store:
    id: int
    region_id: int
    sido_id: int
    category_id: int
    specialty_category_id: Optional[int] = None  # 특화 카테고리. 없으면 None
    name: str = ""  # 메뉴판을 정하는 가게 이름
    awarded: bool = False  # 미쉐린·블루리본 수상 가게
    cuisine: str = ""  # 수상 가게의 요리 종류. 메뉴판을 정할 때 이름보다 먼저 본다


@dataclass
class Member:
    id: int
    tag: str
    email: str
    nickname: str
    status: str  # ACTIVE | WITHDRAWN
    created_at: datetime
    withdrawn_at: Optional[datetime]
    home_sido: int = 0
    category_focus: int = 0
    bias: float = 0.0


@dataclass
class Review:
    id: int
    member_id: int
    store_id: int
    rating: float
    content: str
    status: str  # VISIBLE | HIDDEN
    created_at: datetime
    menus: List[str] = field(default_factory=list)
    subject: str = ""  # 본문에서 말한 메뉴. 사진을 고를 때 쓴다


@dataclass
class Follow:
    follower_id: int
    following_id: int
    created_at: datetime


@dataclass
class Photo:
    review_id: int
    member_id: int
    store_id: int
    image_key: str
    sort_order: int  # 1~7
    taken_at: datetime
    created_at: datetime


@dataclass
class Dataset:
    members: List[Member]
    reviews: List[Review]
    follows: List[Follow]
    photos: List[Photo] = field(default_factory=list)


# ---------------------------------------------------------------------------
# 지역 쿼터 (가게 선정)
# ---------------------------------------------------------------------------


@dataclass(frozen=True)
class RegionStat:
    region_id: int
    sido_id: int
    sido_name: str
    store_count: int  # OPEN + 좌표 OK 가게 수


def compute_quotas(regions: Sequence[RegionStat], hot_total: int, min_per_region: int = 0) -> Dict[int, int]:
    """리뷰가 몰리는 가게를 지역별로 몇 곳 뽑을지 정한다. 서울·경기·부산 등 큰 도시에 몰리고, 시도 안에서는 가게 수의 제곱근에 비례한다."""
    sidos: Dict[int, List[RegionStat]] = {}
    for r in regions:
        sidos.setdefault(r.sido_id, []).append(r)

    fixed: Dict[int, float] = {}
    others: List[int] = []
    for sido_id, rs in sidos.items():
        name = rs[0].sido_name
        weight = next((w for prefix, w in SIDO_WEIGHT_BY_PREFIX if name.startswith(prefix)), None)
        if weight is None:
            others.append(sido_id)
        else:
            fixed[sido_id] = weight
    for sido_id in others:
        fixed[sido_id] = OTHER_SIDO_TOTAL / max(1, len(others))
    total_weight = sum(fixed.values()) or 1.0

    quotas: Dict[int, int] = {}
    for sido_id, rs in sidos.items():
        sido_quota = hot_total * fixed[sido_id] / total_weight
        shares = {r.region_id: math.sqrt(r.store_count) for r in rs}
        share_sum = sum(shares.values()) or 1.0
        for r in rs:
            q = max(1, min_per_region, round(sido_quota * shares[r.region_id] / share_sum))
            quotas[r.region_id] = min(q, r.store_count)
    return quotas


def add_specialty_stores(hot: Sequence[Store], candidates: Sequence[Store], per_specialty: int) -> List[Store]:
    """리뷰가 몰리는 가게에 특화 카테고리마다 최소 `per_specialty` 곳이 들어가도록 후보를 앞에서부터 더한다.
    이미 뽑힌 특화 가게도 센다. 후보가 모자라면 있는 만큼만 더한다."""
    result = list(hot)
    picked = {s.id for s in hot}
    counts: Dict[int, int] = {}
    for s in hot:
        if s.specialty_category_id is not None:
            counts[s.specialty_category_id] = counts.get(s.specialty_category_id, 0) + 1
    for s in candidates:
        specialty = s.specialty_category_id
        if specialty is None or s.id in picked or counts.get(specialty, 0) >= per_specialty:
            continue
        result.append(s)
        picked.add(s.id)
        counts[specialty] = counts.get(specialty, 0) + 1
    return result


# ---------------------------------------------------------------------------
# 데이터 생성 (순수 함수: DB 를 쓰지 않는다)
# ---------------------------------------------------------------------------


class _WeightedPool:
    """가중치 누적합으로 가게를 뽑는 풀."""

    def __init__(self, stores: List[Store], weights: List[float]) -> None:
        self.stores = stores
        self.cum = list(itertools.accumulate(weights))
        self.total = self.cum[-1] if self.cum else 0.0

    def pick(self, rng: random.Random) -> Store:
        return self.stores[min(bisect.bisect_left(self.cum, rng.random() * self.total), len(self.stores) - 1)]

    def __len__(self) -> int:
        return len(self.stores)


def _clamp_rating(x: float) -> float:
    return round(min(5.0, max(1.0, x)) * 10) / 10


def _pick_archetype(rng: random.Random) -> str:
    r = rng.random()
    acc = 0.0
    for tag, share in ARCHETYPES:
        acc += share
        if r < acc:
            return tag
    return ARCHETYPES[-1][0]


def _nickname(index: int) -> str:
    return f"{ADJECTIVES[index % len(ADJECTIVES)]}{NOUNS[(index // len(ADJECTIVES)) % len(NOUNS)]}{index:05d}"


def _email(index: int, tag: str) -> str:
    return f"seed{index:05d}.{tag}@{EMAIL_DOMAIN}"


def josa(word: str, with_final: str, without_final: str) -> str:
    """마지막 글자에 받침이 있으면 앞의 조사, 없으면 뒤의 조사. 한글이 아니면 받침이 없는 것으로 본다."""
    last = word[-1:]
    has_final = "가" <= last <= "힣" and (ord(last) - ord("가")) % 28 != 0
    return with_final if has_final else without_final


def _content(rng: random.Random, rating: float, board: List[str], menus: List[str]) -> str:
    if rating >= 4.3:
        templates, suffixes = POSITIVE, POSITIVE_SUFFIX
    elif rating >= 3.0:
        templates, suffixes = NEUTRAL, NEUTRAL_SUFFIX
    else:
        templates, suffixes = NEGATIVE, NEGATIVE_SUFFIX
    menu = menus[0] if menus else rng.choice(board)
    text = rng.choice(templates).format(m=menu, i=josa(menu, "이", "가"), n=josa(menu, "은", "는"))
    return (text + rng.choice(suffixes))[:1000]


def _random_time(rng: random.Random, lo: datetime, hi: datetime) -> datetime:
    """[lo, hi] 사이의 시각. 최근 7일에 8%, 8~30일에 17%가 몰리게 한다(트렌드·최근 리뷰용)."""
    if hi <= lo:
        return hi
    r = rng.random()
    if r < 0.08:
        lo = max(lo, hi - timedelta(days=7))
    elif r < 0.25:
        lo = max(lo, hi - timedelta(days=30))
    seconds = int((hi - lo).total_seconds())
    return lo + timedelta(seconds=rng.randint(0, max(0, seconds)))


def build_dataset(scale: Scale, stores: Sequence[Store], seed: int, anchor: datetime, id_base: Dict[str, int]) -> Dataset:
    """가게 목록과 규모·시드로 회원·리뷰·팔로우를 만든다. 같은 입력이면 항상 같은 결과다."""
    if not stores:
        raise ValueError("리뷰를 달 가게가 없습니다")
    rng = random.Random(seed)
    stores = sorted(stores, key=lambda s: s.id)

    # 가게 잠재 품질과 인기도(롱테일)
    quality: Dict[int, float] = {s.id: min(4.8, max(2.0, rng.gauss(3.7, 0.55))) for s in stores}
    order = list(stores)
    rng.shuffle(order)
    popularity = {s.id: (rank + 1) ** -POPULARITY_EXPONENT for rank, s in enumerate(order)}
    # 특화 가게는 수가 적어 운에 맡기면 랭킹 후보(리뷰 10건)가 모자란다. 인기도에 하한을 둔다(난수는 더 쓰지 않는다)
    specialty_floor = max(1.0, scale.hot_stores * SPECIALTY_POPULARITY_RANK) ** -POPULARITY_EXPONENT
    for s in stores:
        if s.specialty_category_id is not None:
            popularity[s.id] = max(popularity[s.id], specialty_floor)
    award_floor = max(1.0, scale.hot_stores * AWARD_POPULARITY_RANK) ** -POPULARITY_EXPONENT
    for s in stores:
        if s.awarded:
            popularity[s.id] = max(popularity[s.id], award_floor)

    by_sido: Dict[int, List[Store]] = {}
    for s in stores:
        by_sido.setdefault(s.sido_id, []).append(s)
    sido_ids = sorted(by_sido)
    sido_weights = [len(by_sido[i]) for i in sido_ids]
    sido_categories = {i: sorted({s.category_id for s in by_sido[i]}) for i in sido_ids}
    all_pool = _WeightedPool(list(stores), [popularity[s.id] for s in stores])
    pools: Dict[Tuple[int, int], _WeightedPool] = {}

    def pool_for(sido_id: int, category_id: int) -> _WeightedPool:
        """(시도, 카테고리) 풀. 카테고리 0 은 시도 전체. 가게가 너무 적으면 시도 전체로 넓힌다."""
        key = (sido_id, category_id)
        if key not in pools:
            candidates = [s for s in by_sido[sido_id] if category_id == 0 or s.category_id == category_id]
            if len(candidates) < 5:
                candidates = by_sido[sido_id]
            pools[key] = _WeightedPool(candidates, [popularity[s.id] for s in candidates])
        return pools[key]

    members: List[Member] = []
    next_member = id_base["member"]
    next_index = 1

    def add_member(tag: str, created_at: datetime, status: str = "ACTIVE") -> Member:
        nonlocal next_member, next_index
        withdrawn = anchor - timedelta(days=rng.randint(1, 30)) if status == "WITHDRAWN" else None
        m = Member(next_member, tag, _email(next_index, tag), _nickname(next_index), status, created_at, withdrawn)
        next_member += 1
        next_index += 1
        members.append(m)
        return m

    # 일반 회원
    for _ in range(scale.members):
        tag = _pick_archetype(rng)
        days = rng.randint(300, 540) if tag == "inf" else rng.randint(30, 540)
        joined = anchor - timedelta(days=days, seconds=rng.randint(0, 86399))
        withdrawn = tag != "lur" and rng.random() < WITHDRAWN_RATE
        m = add_member(tag, joined, "WITHDRAWN" if withdrawn else "ACTIVE")
        m.home_sido = rng.choices(sido_ids, weights=sido_weights)[0]
        m.category_focus = rng.choice(sido_categories[m.home_sido])
        m.bias = BIAS.get(tag, 0.0) + (rng.gauss(0, 0.15) if tag in ("nor", "new") else 0.0)

    reviews: List[Review] = []
    next_review = id_base["review"]
    taken: set = set()

    def add_review(member: Member, store: Store, rating: float, at: datetime, status: str = "VISIBLE") -> None:
        nonlocal next_review
        board = menu_board(store.name, store.category_id, store.specialty_category_id, store.cuisine)
        menus: List[str] = []
        if rng.random() < MENU_RATE:
            menus = rng.sample(board, rng.randint(1, min(2, len(board))))
        subject = menus[0] if menus else rng.choice(board)
        reviews.append(Review(next_review, member.id, store.id, rating, _content(rng, rating, board, [subject]),
                              status, at, menus, subject))
        next_review += 1
        taken.add((member.id, store.id))

    def add_organic_review(member: Member, store: Store) -> None:
        if member.tag == "fiv":
            rating = 5.0
        else:
            rating = _clamp_rating(quality[store.id] + member.bias + rng.gauss(0, NOISE[member.tag]))
        at = _random_time(rng, member.created_at + timedelta(hours=1), member.withdrawn_at or anchor)
        status = "HIDDEN" if rng.random() < HIDDEN_REVIEW_RATE else "VISIBLE"
        add_review(member, store, rating, at, status)

    organic = list(members)
    for m in organic:
        lo_n, hi_n = REVIEW_COUNT_RANGE[m.tag]
        want = rng.randint(lo_n, hi_n) if hi_n else 0
        attempts = 0
        made = 0
        while made < want and attempts < want * 6 + 10:
            attempts += 1
            if m.tag == "exp" and rng.random() < 0.8:
                pool = pool_for(m.home_sido, m.category_focus)
            elif rng.random() < LOCAL_SHARE:
                pool = pool_for(m.home_sido, 0)
            else:
                pool = all_pool
            store = pool.pick(rng)
            if (m.id, store.id) in taken:
                continue
            add_organic_review(m, store)
            made += 1

    # 최소 리뷰 수: 인기도에서 밀려 비는 가게를 같은 시도 회원의 리뷰로 채운다
    if scale.min_store_reviews:
        counts: Dict[int, int] = {}
        for r in reviews:
            counts[r.store_id] = counts.get(r.store_id, 0) + 1
        writers = [m for m in organic if m.tag not in ("lur", "new") and m.status == "ACTIVE"]
        local: Dict[int, List[Member]] = {}
        for m in writers:
            local.setdefault(m.home_sido, []).append(m)
        for store in stores:
            missing = scale.min_store_reviews - counts.get(store.id, 0)
            if missing <= 0:
                continue
            candidates = [m for m in local.get(store.sido_id, []) if (m.id, store.id) not in taken]
            if len(candidates) < missing:
                candidates = [m for m in writers if (m.id, store.id) not in taken]
            for m in rng.sample(candidates, min(missing, len(candidates))):
                add_organic_review(m, store)

    # 이벤트성 몰림: 신규 계정이 한 가게에 3일 안에 고득점 리뷰를 단다
    event_targets = rng.sample(order, min(scale.event_stores, len(order)))
    for store in event_targets:
        start = anchor - timedelta(days=rng.randint(5, 25), hours=rng.randint(0, 23))
        for _ in range(EVENT_ACCOUNTS_PER_STORE):
            at = start + timedelta(seconds=rng.randint(0, int(2.5 * 86400)))
            joined = at - timedelta(days=rng.randint(0, 2), hours=rng.randint(1, 12))
            acct = add_member("evt", joined)
            acct.home_sido = store.sido_id
            add_review(acct, store, rng.choice([4.8, 4.9, 5.0]), at)

    # 팔로우: 영향력·전문가에게 몰린다. 눈팅 회원은 팔로우만 한다
    follows: List[Follow] = []
    targets = [m for m in organic if m.status == "ACTIVE" and m.tag != "lur"]
    t_weights: List[float] = []
    inf_rank = 0
    for m in targets:
        if m.tag == "inf":
            inf_rank += 1
            t_weights.append(40.0 * inf_rank**-0.5)
        elif m.tag == "exp":
            t_weights.append(8.0)
        else:
            t_weights.append(1.0)
    t_cum = list(itertools.accumulate(t_weights))
    for m in organic:
        want = rng.randint(3, 30) if m.tag == "lur" else rng.randint(0, 25)
        chosen: set = set()
        for _ in range(want * 3):
            if len(chosen) >= want or not t_cum:
                break
            target = targets[min(bisect.bisect_left(t_cum, rng.random() * t_cum[-1]), len(targets) - 1)]
            if target.id == m.id or target.id in chosen:
                continue
            chosen.add(target.id)
            lo = max(m.created_at, target.created_at)
            follows.append(Follow(m.id, target.id, _random_time(rng, lo, anchor)))

    return Dataset(members, reviews, follows)


def photo_key(category_id: int, number: int) -> str:
    """시드 사진의 S3 key. 분야에 사진이 없으면 기타(9) 사진을 쓴다."""
    if category_id not in CATEGORY_MENUS:
        category_id = PHOTO_FALLBACK_CATEGORY
    return f"dummy/{category_id}/{number:02d}.jpg"


def menu_photo_keys(path: Path = PHOTO_MANIFEST_PATH) -> Dict[str, List[str]]:
    """메뉴 → 그 음식 사진의 key. 분야 사진 중 고른 것(PHOTO_GROUPS)과 메뉴용으로 받은 것(dummy/menu/<slug>/)이다."""
    downloaded: Dict[str, List[str]] = {}
    for item in json.loads(path.read_text(encoding="utf-8"))["images"]:
        parts = item["key"].split("/")
        if parts[1] == "menu":
            downloaded.setdefault(parts[2], []).append(item["key"])
    result: Dict[str, List[str]] = {}
    for slug, (menus, existing) in PHOTO_GROUPS.items():
        keys = [photo_key(int(c), int(n)) for c, n in (e.split("/") for e in existing)] + downloaded.get(slug, [])
        for menu in menus:
            result[menu] = keys
    return result


def build_photos(data: Dataset, stores: Sequence[Store], seed: int) -> List[Photo]:
    """리뷰마다 사진을 붙인다(FUNC-REVIEW-002 의 review_photo 흉내). 같은 입력이면 항상 같은 결과다.
    리뷰·점수 생성(build_dataset)의 난수열과 분리해 사진을 넣어도 기존 리뷰 데이터가 바뀌지 않는다."""
    rng = random.Random(seed ^ PHOTO_SEED_SALT)
    store_of = {s.id: s for s in stores}
    by_menu = menu_photo_keys()

    def pool_of(menus: Iterable[str]) -> List[str]:
        return list(dict.fromkeys(key for menu in menus for key in by_menu.get(menu, [])))

    counts = [c for c, _ in PHOTO_COUNT_WEIGHTS]
    weights = [w for _, w in PHOTO_COUNT_WEIGHTS]
    photos: List[Photo] = []
    for review in data.reviews:
        if rng.random() >= PHOTO_REVIEW_RATE:
            continue
        n = rng.choices(counts, weights)[0]
        store = store_of.get(review.store_id)
        category_id = store.category_id if store else PHOTO_FALLBACK_CATEGORY
        # 리뷰에 적은 메뉴의 사진, 없으면 그 가게 메뉴판의 사진, 그것도 없으면 분야 사진
        pool = pool_of(review.menus or [review.subject])
        if not pool and store:
            pool = pool_of(menu_board(store.name, store.category_id, store.specialty_category_id, store.cuisine))
        if not pool:
            pool = [photo_key(category_id, n) for n in range(1, PHOTOS_PER_CATEGORY + 1)]
        # 사진은 리뷰 직전에 찍어 올린다: 촬영 10~180분 전, 업로드는 리뷰 작성 몇 분 전
        taken_at = review.created_at - timedelta(minutes=rng.randint(10, 180))
        for order, key in enumerate(rng.sample(pool, min(n, len(pool))), start=1):
            photos.append(Photo(review.id, review.member_id, review.store_id, key, order, taken_at,
                                review.created_at))
    return photos


# ---------------------------------------------------------------------------
# SQL 생성
# ---------------------------------------------------------------------------


# ---------------------------------------------------------------------------
# 더미 점수 (배치를 돌리지 않고 개발용으로 채우는 단순한 값)
# ---------------------------------------------------------------------------

PRIOR_MEAN = 3.7  # 전체 평균으로 가정하는 별점
SHRINK_K = 5  # 리뷰 수가 적은 회원 평균을 전체 평균 쪽으로 당기는 강도
STORE_PRIOR_WEIGHT = 3.0  # 가게 가중 평점에서 전체 평균에 주는 가중치
MIN_REVIEWS_FOR_WEIGHTED = 5  # 반영 리뷰가 이 수 미만이면 단순 평균
BURST_FACTOR = 0.3  # 이벤트성 몰림 계정 리뷰의 감쇠
DIST_BUCKETS = ["1.0-1.4", "1.5-1.9", "2.0-2.4", "2.5-2.9", "3.0-3.4", "3.5-3.9", "4.0-4.4", "4.5-5.0"]


def _clamp(x: float, lo: float, hi: float) -> float:
    return max(lo, min(hi, x))


def _num(x: float) -> str:
    return f"{x:.3f}"


def build_scores(data: Dataset, stores: Sequence[Store], anchor: datetime) -> Dict[str, List[str]]:
    """점수 행(SQL VALUES 문자열)만 돌려준다. 가게별 점수 값이 함께 필요하면 `build_scores_with_stats`."""
    return build_scores_with_stats(data, stores, anchor)[0]


def build_scores_with_stats(data: Dataset, stores: Sequence[Store], anchor: datetime
                            ) -> Tuple[Dict[str, List[str]], Dict[int, Tuple[float, int, int]]]:
    """실제 배치 없이 개발 화면이 돌아가도록 채우는 단순한 점수 행(SQL VALUES 문자열)을 만든다.
    반영 대상은 ACTIVE 회원이 쓴 VISIBLE 리뷰. 실제 계산식과는 다르다(회원 평균 보정, 유형별 가중, 몰림 감쇠만 흉내).
    둘째 값은 랭킹 계산에 쓰는 가게별 (가중 평점, 반영 리뷰 수, 리뷰어 수)."""
    category = {s.id: s.category_id for s in stores}
    members = {m.id: m for m in data.members}
    counted = [r for r in data.reviews if r.status == "VISIBLE" and members[r.member_id].status == "ACTIVE"]
    now = _dt(anchor)

    by_member: Dict[int, List[Review]] = {}
    for r in counted:
        by_member.setdefault(r.member_id, []).append(r)
    followers: Dict[int, int] = {}
    for f in data.follows:
        if f.following_id in by_member and f.follower_id in members and members[f.follower_id].status == "ACTIVE":
            followers[f.following_id] = followers.get(f.following_id, 0) + 1

    stat_rows: List[str] = []
    exp_rows: List[str] = []
    stat: Dict[int, Tuple[float, float, float, float]] = {}  # member → (bias, discrimination, follower_factor, count)
    exp_weight: Dict[Tuple[int, int], float] = {}
    for mid in sorted(by_member):
        rs = by_member[mid]
        n = len(rs)
        ratings = [r.rating for r in rs]
        avg = sum(ratings) / n
        shrunk = (n * avg + SHRINK_K * PRIOR_MEAN) / (n + SHRINK_K)
        bias = _clamp(shrunk - PRIOR_MEAN, -1.0, 1.0)
        std = math.sqrt(sum((x - avg) ** 2 for x in ratings) / n)
        discrimination = _clamp(0.2 + 0.8 * min(1.0, std / 0.8), 0.2, 1.0)
        fcount = followers.get(mid, 0)
        ffactor = 1.0 + 0.2 * min(1.0, fcount / 50)
        dist = {b: 0 for b in DIST_BUCKETS}
        for x in ratings:
            dist[DIST_BUCKETS[int(_clamp((x - 1.0) // 0.5, 0, 7))]] += 1
        dist_json = "{" + ",".join(f'"{k}":{v}' for k, v in dist.items()) + "}"
        stat[mid] = (bias, discrimination, ffactor, n)
        stat_rows.append(f"({mid}, {n}, {_num(avg)}, {_num(shrunk)}, {_num(bias)}, {fcount}, "
                         f"{_num(ffactor)}, {_num(discrimination)}, 1.000, 0, '{dist_json}', {now})")
        per_cat: Dict[int, int] = {}
        for r in rs:
            per_cat[category[r.store_id]] = per_cat.get(category[r.store_id], 0) + 1
        for cat in sorted(per_cat):
            w = _clamp(0.8 + 0.07 * per_cat[cat], 0.5, 3.0)
            exp_weight[(mid, cat)] = w
            exp_rows.append(f"({mid}, {cat}, {per_cat[cat]}, {_num(w)}, {now})")

    weight_rows: List[str] = []
    per_store: Dict[int, List[Tuple[float, float, float, int]]] = {}  # store → (rating, adjusted, weight, member)
    for r in sorted(counted, key=lambda x: x.id):
        bias, disc, ffactor, _ = stat[r.member_id]
        expertise = exp_weight[(r.member_id, category[r.store_id])]
        burst = BURST_FACTOR if members[r.member_id].tag == "evt" else 1.0
        adjusted = _clamp(r.rating - bias, 0.5, 5.0)
        weight = min(4.0, expertise * disc * ffactor * burst)
        weight_rows.append(f"({r.id}, {_num(adjusted)}, {_num(weight)}, {_num(burst)}, {now})")
        per_store.setdefault(r.store_id, []).append((r.rating, adjusted, weight, r.member_id))

    score_rows: List[str] = []
    store_stats: Dict[int, Tuple[float, int, int]] = {}
    for sid in sorted(per_store):
        items = per_store[sid]
        n = len(items)
        wsum = sum(i[2] for i in items)
        if n < MIN_REVIEWS_FOR_WEIGHTED:
            score = sum(i[0] for i in items) / n
        else:
            score = (sum(i[1] * i[2] for i in items) + STORE_PRIOR_WEIGHT * PRIOR_MEAN) / (wsum + STORE_PRIOR_WEIGHT)
        reviewers = len({i[3] for i in items})
        weighted = _num(_clamp(score, 1.0, 5.0))
        store_stats[sid] = (float(weighted), n, reviewers)
        score_rows.append(f"({sid}, {weighted}, {n}, {reviewers}, {_num(wsum)}, {now})")
    return ({"reviewer_stat": stat_rows, "reviewer_expertise": exp_rows, "review_weight": weight_rows,
             "store_score": score_rows}, store_stats)


# ---------------------------------------------------------------------------
# 랭킹 (FUNC-RANKING-001·002 의 규칙을 흉내 낸다. 배치를 돌리지 않고 개발 화면용 행을 직접 만든다)
# ---------------------------------------------------------------------------

NATIONAL_REGION_ID = 1  # region 의 전국
ALL_CATEGORY_ID = 0
MIN_REVIEW_COUNT = 10  # 설정 bite-backend.ranking.min-review-count 의 기본값
MIN_REVIEWER_COUNT = 8  # 설정 bite-backend.ranking.min-reviewer-count 의 기본값
REALTIME_LIMIT = 100
TREND_LIMIT = 10
KEYWORD_LIMIT = 10
KEYWORD_MIN_REVIEWS = 3
TREND_DAYS = 7
PREVIOUS_EXCLUDED_ONE_IN = 8  # 전날 후보에서 빠지는 가게 비율(오늘 NEW 로 보인다)
PREVIOUS_SCORE_SWING = 0.15  # 전날 점수를 흔드는 폭(±)
PREVIOUS_REVIEW_DROP = 3  # 전날 리뷰 수는 오늘보다 0~(이 값-1)건 적다


def ranking_dates(anchor: datetime) -> List[date]:
    """랭킹 기준일: 전날, 오늘(기준 시각의 날짜) 순서."""
    today = anchor.date()
    return [today - timedelta(days=1), today]


def _scopes(store: Store) -> List[int]:
    """가게가 속한 지역 범위: 전국, 시도, 시군구(중복 없이)."""
    return list(dict.fromkeys([NATIONAL_REGION_ID, store.sido_id, store.region_id]))


def _ranking_categories(store: Store) -> List[int]:
    """가게가 속한 랭킹 카테고리: 전체, 기본, 특화(있으면)."""
    categories = [ALL_CATEGORY_ID, store.category_id]
    if store.specialty_category_id is not None:
        categories.append(store.specialty_category_id)
    return categories


def _realtime_rows(day: date, candidates: Dict[int, Tuple[float, int]], store_by_id: Dict[int, Store]) -> List[str]:
    """후보(가게 → (가중 평점, 리뷰 수))로 지역 × 카테고리 조합마다 Top100 행을 만든다."""
    groups: Dict[Tuple[int, int], List[Tuple[float, int, int]]] = {}
    for sid, (score, n) in candidates.items():
        store = store_by_id[sid]
        for region in _scopes(store):
            for category in _ranking_categories(store):
                groups.setdefault((region, category), []).append((score, n, sid))
    rows: List[str] = []
    for (region, category) in sorted(groups):
        ranked = sorted(groups[(region, category)], key=lambda x: (-x[0], -x[1], -x[2]))[:REALTIME_LIMIT]
        for rank, (score, n, sid) in enumerate(ranked, start=1):
            rows.append(f"('REALTIME', '{day}', {region}, {category}, {rank}, {sid}, {_num(score)}, {n})")
    return rows


def _previous_candidates(candidates: Dict[int, Tuple[float, int]]) -> Dict[int, Tuple[float, int]]:
    """전날 후보를 오늘 값에서 결정적으로 흔들어 만든다. 순위 변동·신규 표시를 화면에서 보려는 것이다.
    가게 id 만으로 정해져서 같은 입력이면 항상 같다. 점수는 ±PREVIOUS_SCORE_SWING, 리뷰 수는 조금 적게,
    일부 가게는 전날 후보에서 빠진다(오늘 신규). 기준 미달이 된 가게도 빠진다."""
    previous: Dict[int, Tuple[float, int]] = {}
    for sid, (score, n) in candidates.items():
        h = zlib.crc32(f"prev-{sid}".encode())
        if h % PREVIOUS_EXCLUDED_ONE_IN == 0:
            continue
        swing = ((h // 7) % 2001 - 1000) / 1000 * PREVIOUS_SCORE_SWING
        prev_n = n - (h // 11) % PREVIOUS_REVIEW_DROP
        if prev_n < MIN_REVIEW_COUNT:
            continue
        previous[sid] = (round(_clamp(score + swing, 1.0, 5.0), 3), prev_n)
    return previous


def _normalize_menu(name: str) -> str:
    return "".join(name.split()).lower()


def build_rankings(data: Dataset, stores: Sequence[Store], store_stats: Dict[int, Tuple[float, int, int]],
                   anchor: datetime) -> Dict[str, List[str]]:
    """랭킹 행(SQL VALUES 문자열)을 만든다.
    - ranking REALTIME: 오늘과 전날(전날은 오늘 값을 흔든 것). 후보는 리뷰 10건·리뷰어 8명 이상, 카테고리는 전체·기본·특화.
    - ranking TREND: 오늘 기준 최근 7일(기준일 0시 전까지) 새 리뷰 수 Top10, 지역 범위만(카테고리 0).
    - trend_keyword: 같은 기간 메뉴 키워드(리뷰 3건 이상) 지역별 상위 10개. 테마는 만들지 않는다."""
    yesterday, today = ranking_dates(anchor)
    store_by_id = {s.id: s for s in stores}
    candidates = {sid: (score, n) for sid, (score, n, reviewers) in store_stats.items()
                  if sid in store_by_id and n >= MIN_REVIEW_COUNT and reviewers >= MIN_REVIEWER_COUNT}
    ranking_rows = _realtime_rows(yesterday, _previous_candidates(candidates), store_by_id)
    ranking_rows += _realtime_rows(today, candidates, store_by_id)

    members = {m.id: m for m in data.members}
    window_end = datetime.combine(today, time(0, 0))
    window_start = window_end - timedelta(days=TREND_DAYS)
    recent = [r for r in data.reviews if r.status == "VISIBLE" and members[r.member_id].status == "ACTIVE"
              and window_start <= r.created_at < window_end and r.store_id in store_by_id]

    new_count: Dict[int, int] = {}
    for r in recent:
        new_count[r.store_id] = new_count.get(r.store_id, 0) + 1
    trend_groups: Dict[int, List[Tuple[int, float, int]]] = {}
    for sid, count in new_count.items():
        weighted = store_stats[sid][0] if sid in store_stats else 0.0
        for region in _scopes(store_by_id[sid]):
            trend_groups.setdefault(region, []).append((count, weighted, sid))
    for region in sorted(trend_groups):
        ranked = sorted(trend_groups[region], key=lambda x: (-x[0], -x[1], -x[2]))[:TREND_LIMIT]
        for rank, (count, _, sid) in enumerate(ranked, start=1):
            weighted = f"{_num(store_stats[sid][0])}" if sid in store_stats else "NULL"
            ranking_rows.append(f"('TREND', '{today}', {region}, {ALL_CATEGORY_ID}, {rank}, {sid}, {weighted}, {count})")

    # 키워드: 리뷰 한 건은 같은 키워드를 한 번만 센다. 표시 문구는 정규화 전 표기 중 가장 많이 쓰인 것(같으면 사전순)
    counts: Dict[Tuple[int, str], int] = {}
    spellings: Dict[Tuple[int, str], Dict[str, int]] = {}
    for r in recent:
        seen = set()
        for menu in r.menus:
            key = _normalize_menu(menu)
            if not key or key in seen:
                continue
            seen.add(key)
            for region in _scopes(store_by_id[r.store_id]):
                counts[(region, key)] = counts.get((region, key), 0) + 1
                forms = spellings.setdefault((region, key), {})
                forms[menu] = forms.get(menu, 0) + 1
    by_region: Dict[int, List[Tuple[int, str]]] = {}
    for (region, key), count in counts.items():
        if count >= KEYWORD_MIN_REVIEWS:
            forms = spellings[(region, key)]
            shown = sorted(forms, key=lambda f: (-forms[f], f))[0]
            by_region.setdefault(region, []).append((count, shown))
    keyword_rows: List[str] = []
    for region in sorted(by_region):
        ranked = sorted(by_region[region], key=lambda x: (-x[0], x[1]))[:KEYWORD_LIMIT]
        for rank, (count, shown) in enumerate(ranked, start=1):
            keyword_rows.append(f"('{today}', {region}, {rank}, 'MENU', {sql_str(shown)}, NULL, {count})")
    return {"ranking": ranking_rows, "trend_keyword": keyword_rows}


def ranking_cleanup_sql(days: Iterable[date]) -> str:
    """넣기 전에 같은 기준일의 기존 랭킹·키워드 행을 지운다(배치를 먼저 돌린 DB 와 겹치지 않도록)."""
    listed = ", ".join(f"'{d}'" for d in sorted(set(days)))
    if not listed:
        return ""
    return (f"DELETE FROM trend_keyword WHERE trend_date IN ({listed});\n"
            f"DELETE FROM ranking WHERE ranking_date IN ({listed});\n")


def sql_str(value: str) -> str:
    """MySQL 문자열 리터럴. 따옴표와 역슬래시를 이스케이프한다."""
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def _dt(value: datetime) -> str:
    return "'" + value.strftime("%Y-%m-%d %H:%M:%S") + "'"


def _chunks(rows: List[str], size: int = INSERT_CHUNK) -> Iterable[List[str]]:
    for i in range(0, len(rows), size):
        yield rows[i : i + size]


def build_award_rows(rows: Sequence[Dict[str, str]], store_ids: Dict[Tuple[str, str], int],
                     created_by: int) -> List[str]:
    """수상 목록 행을 store_award 값 문자열로 바꾼다. 같은 가게·종류·연도는 한 번만 넣는다(UNIQUE)."""
    result: Dict[Tuple[int, str, str], str] = {}
    for row in rows:
        sid = store_ids.get((row["store_name"], row["address"]))
        if sid is None:
            continue
        key = (sid, row["award_type"], row["award_year"])
        result.setdefault(key, f"({sid}, {sql_str(row['award_type'])}, {sql_str(row['grade'])}, "
                               f"{int(row['award_year'])}, {created_by})")
    return [result[key] for key in sorted(result)]


def to_sql(data: Dataset, scores: Optional[Dict[str, List[str]]] = None,
           days: Optional[Iterable[date]] = None, awards: Sequence[str] = ()) -> str:
    """한 트랜잭션으로 member → review → review_menu → review_photo → member_follow → 점수·랭킹 테이블을 넣는 SQL.
    `days` 는 랭킹 기준일들이며, 주면 그날의 기존 랭킹 행을 먼저 지운다."""
    out: List[str] = ["SET NAMES utf8mb4;", "SET autocommit = 0;", "START TRANSACTION;"]

    rows = [
        f"({m.id}, {sql_str(m.email)}, NULL, {sql_str(m.nickname)}, 'USER', '{m.status}', {_dt(m.created_at)}, "
        f"{_dt(m.created_at)}, {_dt(m.withdrawn_at) if m.withdrawn_at else 'NULL'})"
        for m in data.members
    ]
    for chunk in _chunks(rows):
        out.append("INSERT INTO member (id, email, password_hash, nickname, role, status, created_at, updated_at, "
                   "withdrawn_at) VALUES\n" + ",\n".join(chunk) + ";")

    rows = [
        f"({r.id}, {r.member_id}, {r.store_id}, {r.rating:.1f}, {sql_str(r.content)}, 'GPS', '{r.status}', "
        f"{_dt(r.created_at)}, {_dt(r.created_at)})"
        for r in data.reviews
    ]
    for chunk in _chunks(rows):
        out.append("INSERT INTO review (id, member_id, store_id, rating, content, location_verified_by, status, "
                   "created_at, updated_at) VALUES\n" + ",\n".join(chunk) + ";")

    rows = [f"({r.id}, {sql_str(menu)})" for r in data.reviews for menu in r.menus]
    for chunk in _chunks(rows):
        out.append("INSERT INTO review_menu (review_id, menu_name) VALUES\n" + ",\n".join(chunk) + ";")

    rows = [f"({p.review_id}, {p.member_id}, {p.store_id}, {sql_str(p.image_key)}, {p.sort_order}, 1, "
            f"{_dt(p.taken_at)}, {_dt(p.created_at)})" for p in data.photos]
    for chunk in _chunks(rows):
        out.append("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order, geo_verified, "
                   "taken_at, created_at) VALUES\n" + ",\n".join(chunk) + ";")

    rows = [f"({f.follower_id}, {f.following_id}, {_dt(f.created_at)})" for f in data.follows]
    for chunk in _chunks(rows):
        out.append("INSERT INTO member_follow (follower_id, following_id, created_at) VALUES\n"
                   + ",\n".join(chunk) + ";")

    if scores:
        columns = {
            "reviewer_stat": "member_id, review_count, avg_rating, shrunk_avg, bias_offset, follower_count, "
                             "follower_factor, discrimination, agreement, comparable_count, rating_dist, calculated_at",
            "reviewer_expertise": "member_id, category_id, review_count, weight, calculated_at",
            "review_weight": "review_id, adjusted_rating, weight, burst_factor, calculated_at",
            "store_score": "store_id, weighted_score, review_count, reviewer_count, weight_sum, calculated_at",
            "ranking": "ranking_type, ranking_date, region_id, category_id, rank_no, store_id, weighted_score, "
                       "review_count",
            "trend_keyword": "trend_date, region_id, rank_no, keyword_type, keyword, theme_id, review_count",
        }
        if days and (scores.get("ranking") or scores.get("trend_keyword")):
            out.append(ranking_cleanup_sql(days).rstrip("\n"))
        for table, cols in columns.items():
            for chunk in _chunks(scores.get(table, [])):
                out.append(f"INSERT INTO {table} ({cols}) VALUES\n" + ",\n".join(chunk) + ";")

    # 관리자가 먼저 등록한 같은 수상이 있으면 그대로 둔다
    for chunk in _chunks(list(awards)):
        out.append("INSERT IGNORE INTO store_award (store_id, award_type, grade, award_year, created_by) VALUES\n"
                   + ",\n".join(chunk) + ";")

    out.append("COMMIT;")
    return "\n".join(out) + "\n"


def reset_sql() -> str:
    """시드 회원과 그 하위 행만 FK 순서대로 지운다. 실제 가입자 행은 건드리지 않는다."""
    ids = f"(SELECT id FROM member WHERE email LIKE '{EMAIL_PATTERN}')"
    stmts = ["SET autocommit = 0;", "START TRANSACTION;"]
    # 가게 점수는 시드 리뷰가 달린 가게 것을 지운다(리뷰를 지우면 대상을 알 수 없으므로 먼저)
    seed_stores = ("(SELECT r.store_id FROM review r JOIN member m ON m.id = r.member_id "
                   f"WHERE m.email LIKE '{EMAIL_PATTERN}')")
    # 랭킹도 시드 리뷰가 달린 가게 것을 지운다. 키워드 행은 가게 정보가 없어 그 랭킹의 기준일로 찾는다(랭킹보다 먼저 지운다)
    stmts.append("DELETE FROM trend_keyword WHERE trend_date IN (SELECT ranking_date FROM ranking "
                 f"WHERE store_id IN {seed_stores});")
    stmts.append(f"DELETE FROM ranking WHERE store_id IN {seed_stores};")
    stmts.append(f"DELETE FROM bite100_award WHERE award_year = {BITE100_YEAR} AND store_id IN {seed_stores};")
    stmts.append(f"DELETE FROM store_score WHERE store_id IN {seed_stores};")
    for table, column in [
        ("store_award", "created_by"),  # 더미 회원이 등록한 수상만. 관리자가 등록한 것은 남는다
        ("reviewer_stat", "member_id"), ("reviewer_expertise", "member_id"), ("review_bookmark", "member_id"),
        ("review_like", "member_id"), ("review_photo", "member_id"), ("review_report", "reporter_id"),
        ("member_pin_color", "member_id"), ("menu_favorite", "member_id"), ("recent_view", "member_id"),
        ("search_history", "member_id"), ("wish", "member_id"), ("refresh_token", "member_id"),
        ("social_account", "member_id"), ("member_sanction", "member_id"), ("store_report", "member_id"),
        ("member_follow", "follower_id"), ("member_follow", "following_id"),
        ("review", "member_id"),  # review_menu·review_weight 등은 ON DELETE CASCADE
    ]:  # fmt: skip
        stmts.append(f"DELETE FROM {table} WHERE {column} IN {ids};")
    stmts.append(f"DELETE FROM member WHERE email LIKE '{EMAIL_PATTERN}';")
    stmts.append("COMMIT;")
    return "\n".join(stmts) + "\n"


# ---------------------------------------------------------------------------
# DB 접근 (docker exec mysql)
# ---------------------------------------------------------------------------


class Db:
    def __init__(self, container: str) -> None:
        self.container = container

    def _cmd(self, batch: bool) -> List[str]:
        flags = "-N -B --raw" if batch else "-t"
        script = f'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" --default-character-set=utf8mb4 {flags} bite'
        return ["docker", "exec", "-i", self.container, "sh", "-c", script]

    def _run(self, sql: str, batch: bool, stdin_path: Optional[Path] = None) -> str:
        try:
            if stdin_path is not None:
                with open(stdin_path, "rb") as fh:
                    proc = subprocess.run(self._cmd(batch), stdin=fh, capture_output=True)
            else:
                proc = subprocess.run(self._cmd(batch), input=sql.encode("utf-8"), capture_output=True)
        except FileNotFoundError:
            sys.exit("[오류] docker 명령을 찾을 수 없습니다. docker 가 설치·실행 중인지 확인하세요.")
        err = "\n".join(
            line for line in proc.stderr.decode("utf-8", "replace").splitlines() if "Using a password" not in line
        )
        if proc.returncode != 0:
            sys.exit(f"[오류] MySQL 실행 실패 (컨테이너 {self.container}가 떠 있는지 확인):\n{err}")
        return proc.stdout.decode("utf-8", "replace")

    def rows(self, sql: str) -> List[List[str]]:
        """결과를 탭으로 나눈 행 목록(헤더 없음)."""
        text = self._run(sql, batch=True)
        return [line.split("\t") for line in text.splitlines() if line.strip()]

    def scalar(self, sql: str) -> str:
        result = self.rows(sql)
        return result[0][0] if result else ""

    def execute_file(self, path: Path) -> None:
        self._run("", batch=True, stdin_path=path)

    def execute(self, sql: str) -> None:
        self._run(sql, batch=True)

    def table(self, sql: str) -> str:
        return self._run(sql, batch=False)


def load_regions(db: Db) -> List[RegionStat]:
    rows = db.rows(
        "SELECT r.id, r.parent_id, p.name, COUNT(*) FROM store s JOIN region r ON r.id = s.region_id "
        "JOIN region p ON p.id = r.parent_id WHERE s.status = 'OPEN' AND s.geocode_status = 'OK' "
        "AND r.level = 'SIGUNGU' GROUP BY r.id, r.parent_id, p.name"
    )
    return [RegionStat(int(r[0]), int(r[1]), r[2], int(r[3])) for r in rows]


def _to_store(row: Sequence[str]) -> Store:
    """(id, region_id, sido_id, category_id, specialty_category_id[, name]) 행을 가게로 바꾼다.
    mysql 은 NULL 을 글자로 출력한다."""
    return Store(int(row[0]), int(row[1]), int(row[2]), int(row[3]), None if row[4] == "NULL" else int(row[4]),
                 row[5] if len(row) > 5 else "")


def read_tourapi_store_ids(path: Path) -> List[int]:
    """match_tourapi.py 결과에서 store id 목록. 파일이 없으면 빈 목록."""
    if not path.exists():
        return []
    with open(path, encoding="utf-8") as fh:
        next(fh, None)
        return [int(line.split("\t", 1)[0]) for line in fh if line.strip()]


def read_award_csv(path: Path) -> List[Dict[str, str]]:
    with open(path, encoding="utf-8", newline="") as fh:
        return list(csv.DictReader(fh))


def read_award_rows(path: Path) -> List[Dict[str, str]]:
    """수상 목록에서 가게와 연결해 둔(store_name·address 가 있는) 행."""
    return [row for row in read_award_csv(path) if row["store_name"] and row["address"]]


def resolve_award_stores(db: Db, rows: Sequence[Dict[str, str]]) -> Dict[Tuple[str, str], int]:
    """(가게 이름, 도로명주소) → 이 DB 의 store id. 가게 id 는 DB 마다 다를 수 있어 이름과 주소로 찾는다."""
    if not rows:
        return {}
    names = ", ".join(sorted({sql_str(r["store_name"]) for r in rows}))
    wanted = {(r["store_name"], r["address"]) for r in rows}
    found: Dict[Tuple[str, str], int] = {}
    for sid, name, address in db.rows("SELECT id, name, road_address FROM store WHERE status IN ('OPEN', 'SUSPENDED') "
                                      f"AND geocode_status = 'OK' AND name IN ({names}) ORDER BY id"):
        if (name, address) in wanted:
            found.setdefault((name, address), int(sid))
    return found


def load_hot_stores(db: Db, quotas: Dict[int, int], seed: int, preferred: Sequence[int] = ()) -> List[Store]:
    """지역마다 쿼터만큼 뽑는다. `preferred`(관광공사 등록 가게 등)를 먼저 뽑고 모자라면 나머지에서 채운다."""
    case = " ".join(f"WHEN {rid} THEN {q}" for rid, q in sorted(quotas.items()))
    first = f"s.id IN ({', '.join(str(int(i)) for i in preferred)}) DESC, " if preferred else ""
    rows = db.rows(
        "SELECT id, region_id, sido_id, category_id, specialty_category_id, name FROM ("
        "SELECT s.id, s.region_id, r.parent_id AS sido_id, s.category_id, s.specialty_category_id, s.name, "
        f"ROW_NUMBER() OVER (PARTITION BY s.region_id ORDER BY {first}CRC32(CONCAT(s.id, '-', {int(seed)}))) AS rn "
        "FROM store s JOIN region r ON r.id = s.region_id "
        "WHERE s.status = 'OPEN' AND s.geocode_status = 'OK' AND r.level = 'SIGUNGU') t "
        f"WHERE rn <= CASE region_id {case} ELSE 0 END"
    )
    return [_to_store(r) for r in rows]


def load_specialty_stores(db: Db, per_specialty: int, seed: int) -> List[Store]:
    """특화 카테고리마다 가게를 최대 `per_specialty` 곳 읽는다. 조건과 뽑는 순서는 `load_hot_stores` 와 같다."""
    if per_specialty <= 0:
        return []
    rows = db.rows(
        "SELECT id, region_id, sido_id, category_id, specialty_category_id, name FROM ("
        "SELECT s.id, s.region_id, r.parent_id AS sido_id, s.category_id, s.specialty_category_id, s.name, "
        "ROW_NUMBER() OVER (PARTITION BY s.specialty_category_id "
        f"ORDER BY CRC32(CONCAT(s.id, '-', {int(seed)})), s.id) AS rn "
        "FROM store s JOIN region r ON r.id = s.region_id "
        "WHERE s.specialty_category_id IS NOT NULL AND s.status = 'OPEN' AND s.geocode_status = 'OK' "
        f"AND r.level = 'SIGUNGU') t WHERE rn <= {int(per_specialty)} ORDER BY specialty_category_id, rn"
    )
    return [_to_store(r) for r in rows]


def load_stores_by_ids(db: Db, ids: Sequence[int]) -> List[Store]:
    """주어진 id 의 가게를 (시도, 기본·특화 카테고리 포함) 읽는다. DB 에 없는 id 는 결과에서 빠진다."""
    if not ids:
        return []
    rows = db.rows(
        "SELECT s.id, s.region_id, r.parent_id, s.category_id, s.specialty_category_id, s.name "
        "FROM store s JOIN region r ON r.id = s.region_id "
        f"WHERE s.id IN ({', '.join(str(int(i)) for i in ids)})"
    )
    return [_to_store(r) for r in rows]


def format_hot_stores_line(ids: Iterable[int]) -> str:
    """리뷰가 몰리는 가게 id 목록을 한 줄 주석으로 만든다(id 오름차순)."""
    return HOT_STORES_PREFIX + ",".join(str(i) for i in sorted(ids))


def parse_hot_stores_line(line: str) -> Optional[List[int]]:
    """`format_hot_stores_line` 의 역. 형식이 아니거나 비어 있거나 숫자가 아닌 값이 있으면 None."""
    line = line.strip()
    if not line.startswith(HOT_STORES_PREFIX):
        return None
    body = line[len(HOT_STORES_PREFIX):]
    try:
        ids = [int(x) for x in body.split(",")] if body else []
    except ValueError:
        return None
    return ids or None


def read_hot_stores(path: Path, max_lines: int = 5) -> Optional[List[int]]:
    """파일 앞쪽 몇 줄에서 hot_stores 주석을 찾는다(큰 SQL 파일을 통째로 읽지 않는다). 파일이 없거나 줄이 없으면 None."""
    if not path.exists():
        return None
    with open(path, encoding="utf-8") as fh:
        for _, line in zip(range(max_lines), fh):
            ids = parse_hot_stores_line(line)
            if ids:
                return ids
    return None


def format_ranking_dates_line(days: Iterable[date]) -> str:
    return RANKING_DATES_PREFIX + ",".join(str(d) for d in sorted(set(days)))


def parse_ranking_dates_line(line: str) -> Optional[List[date]]:
    """`format_ranking_dates_line` 의 역. 형식이 아니거나 날짜가 아닌 값이 있으면 None."""
    line = line.strip()
    if not line.startswith(RANKING_DATES_PREFIX):
        return None
    body = line[len(RANKING_DATES_PREFIX):]
    try:
        return [date.fromisoformat(x) for x in body.split(",")] if body else []
    except ValueError:
        return None


def read_ranking_dates(path: Path, max_lines: int = 5) -> List[date]:
    """스냅샷 앞쪽 몇 줄에서 랭킹 기준일 주석을 찾는다. 없으면 빈 목록."""
    if not path.exists():
        return []
    with open(path, encoding="utf-8") as fh:
        for _, line in zip(range(max_lines), fh):
            days = parse_ranking_dates_line(line)
            if days is not None:
                return days
    return []


# ---------------------------------------------------------------------------
# 명령
# ---------------------------------------------------------------------------


def seed_count(db: Db) -> int:
    return int(db.scalar(f"SELECT COUNT(*) FROM member WHERE email LIKE '{EMAIL_PATTERN}'") or 0)


def parse_anchor(value: Optional[str]) -> datetime:
    """기준 시각. 날짜를 주면 그날 23:59:59(오늘이면 지금까지), 안 주면 지금. 미래 시각의 리뷰는 만들지 않는다."""
    now = datetime.now().replace(microsecond=0)
    if not value:
        return now
    day = date.fromisoformat(value)
    return min(datetime.combine(day, time(23, 59, 59)), now)


def run_hint(command: str) -> str:
    """안내용 실행 명령. 윈도우는 `py -3`, 그 밖(맥·리눅스)은 `python3`."""
    launcher = "py -3" if sys.platform == "win32" else "python3"
    return f"{launcher} scripts/dummy_data.py {command}"


def snapshot_path(scale: str, seed: int) -> Path:
    return SNAPSHOT_DIR / f"scores_{scale}_{seed}.sql"


def snapshot_select(table: str, columns: Sequence[str], id_kinds: Dict[str, str], bases: Dict[str, int],
                    where: str, order_by: str) -> str:
    """테이블 한 줄을 `(@mb+3, '1.5', NULL, ...)` 형태 INSERT 값 문자열로 뽑는 SELECT. 회원·리뷰 id 는 상대값으로 쓴다."""
    parts = []
    for col in columns:
        kind = id_kinds.get(col)
        if kind:
            parts.append(f"CONCAT('@{kind}b+', {col} - {int(bases[kind])})")
        else:
            parts.append(f"QUOTE({col})")  # NULL 은 따옴표 없는 NULL 로 나온다
    return f"SELECT CONCAT('(', CONCAT_WS(',', {', '.join(parts)}), ')') FROM {table} WHERE {where} ORDER BY {order_by}"


def _seed_scope(db: Db) -> Dict[str, str]:
    """시드 회원·리뷰·가게에 해당하는 행만 고르는 조건."""
    members = f"(SELECT id FROM member WHERE email LIKE '{EMAIL_PATTERN}')"
    return {
        "id": f"id IN {members}",
        "member_id": f"member_id IN {members}",
        "follower_id": f"follower_id IN {members}",
        "created_by": f"created_by IN {members}",
        "review_id": f"review_id IN (SELECT id FROM review WHERE member_id IN {members})",
        "store_id": f"store_id IN (SELECT DISTINCT store_id FROM review WHERE member_id IN {members})",
        "trend_date": "trend_date IN (SELECT ranking_date FROM ranking WHERE store_id IN "
                      f"(SELECT DISTINCT store_id FROM review WHERE member_id IN {members}))",
    }


def cmd_snapshot(args: argparse.Namespace) -> None:
    db = Db(args.container)
    members = seed_count(db)
    if not members:
        sys.exit("[중단] 시드 회원이 없습니다. 먼저 `seed` 를 실행하세요.")
    if not int(db.scalar("SELECT COUNT(*) FROM review_weight WHERE review_id IN (SELECT r.id FROM review r "
                         f"JOIN member m ON m.id = r.member_id WHERE m.email LIKE '{EMAIL_PATTERN}')") or 0):
        sys.exit("[중단] 저장할 점수가 없습니다. `reset` 후 `seed` 로 더미를 다시 넣은 뒤 하세요.")
    scope = _seed_scope(db)
    if not int(db.scalar(f"SELECT COUNT(*) FROM ranking WHERE {scope['store_id']}") or 0):
        sys.exit("[중단] 저장할 랭킹이 없습니다. `reset` 후 `seed` 로 더미를 다시 넣은 뒤 하세요.")
    seed_member = f"m.email LIKE '{EMAIL_PATTERN}'"
    bases = {
        "m": int(db.scalar(f"SELECT MIN(m.id) FROM member m WHERE {seed_member}")),
        "r": int(db.scalar(f"SELECT MIN(r.id) FROM review r JOIN member m ON m.id = r.member_id WHERE {seed_member}")),
    }
    hot_ids = [int(r[0]) for r in db.rows(
        "SELECT DISTINCT r.store_id FROM review r JOIN member m ON m.id = r.member_id "
        f"WHERE {seed_member} ORDER BY r.store_id")]
    days = [date.fromisoformat(r[0]) for r in db.rows(
        f"SELECT DISTINCT ranking_date FROM ranking WHERE {scope['store_id']} ORDER BY ranking_date")]
    body = ["SET NAMES utf8mb4;", "START TRANSACTION;"]
    counts: Dict[str, int] = {}
    for table, columns, id_kinds, scope_kind in SNAPSHOT_TABLES:
        cols = columns or [r[0] for r in db.rows(
            "SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
            f"AND TABLE_NAME = '{table}' ORDER BY ORDINAL_POSITION")]
        rows = [r[0] for r in db.rows(
            snapshot_select(table, cols, id_kinds, bases, scope[scope_kind],
                            SNAPSHOT_ORDER_BY.get(table, ", ".join(cols[:2]))))]
        counts[table] = len(rows)
        for chunk in _chunks(rows, 1000):
            insert = "INSERT IGNORE" if table == "store_award" else "INSERT"
            body.append(f"{insert} INTO {table} ({', '.join(cols)}) VALUES\n" + ",\n".join(chunk) + ";")
    if not counts["review_photo"]:
        sys.exit("[중단] 저장할 리뷰 사진이 없습니다. `reset` 후 `seed` 로 더미를 다시 넣은 뒤 하세요.")
    body.append("COMMIT;")
    lines = [f"{SNAPSHOT_HEADER} members={counts['member']} reviews={counts['review']}", format_hot_stores_line(hot_ids),
             format_ranking_dates_line(days)]
    SNAPSHOT_DIR.mkdir(parents=True, exist_ok=True)
    path = snapshot_path(args.scale, args.seed)
    path.write_text("\n".join(lines + body) + "\n", encoding="utf-8")
    print(f"저장: {path} ({path.stat().st_size // 1024:,} KB) " + ", ".join(f"{t} {n}" for t, n in counts.items()))


def read_snapshot_header(path: Path) -> Optional[Tuple[int, int]]:
    """스냅샷 첫 줄에서 (회원 수, 리뷰 수). 파일이 없거나 현재 형식(v3)이 아니면 None."""
    if not path.exists():
        return None
    with open(path, encoding="utf-8") as fh:
        first = fh.readline().strip()
    m = re.fullmatch(re.escape(SNAPSHOT_HEADER) + r" members=(\d+) reviews=(\d+)", first)
    return (int(m.group(1)), int(m.group(2))) if m else None


def load_snapshot(db: Db, path: Path) -> None:
    """스냅샷(회원·리뷰·메뉴·팔로우·점수·랭킹)을 그대로 적재한다. 생성도 점수·랭킹 배치도 필요 없다.
    같은 기준일의 기존 랭킹 행(배치를 먼저 돌린 DB)은 먼저 지운다."""
    mbase = int(db.scalar("SELECT COALESCE(MAX(id), 0) + 1 FROM member"))
    rbase = int(db.scalar("SELECT COALESCE(MAX(id), 0) + 1 FROM review"))
    cleanup = ranking_cleanup_sql(read_ranking_dates(path))
    db.execute(f"SET @mb = {mbase}, @rb = {rbase};\n" + cleanup + path.read_text(encoding="utf-8"))


def load_bite100(db: Db) -> None:
    """방금 넣은 랭킹으로 BITE 100 선정 더미를 넣는다. 그 연도 선정이 이미 있으면 SQL 이 아무것도 넣지 않는다."""
    db.execute_file(BITE100_SQL)
    count = db.scalar(f"SELECT COUNT(*) FROM bite100_award WHERE award_year = {BITE100_YEAR}")
    print(f"BITE 100 선정 더미: {BITE100_YEAR}년 {count}행")


def cmd_seed(args: argparse.Namespace) -> None:
    db = Db(args.container)
    scale = SCALES[args.scale]
    print(f"대상 컨테이너: {args.container} / DB: {db.scalar('SELECT DATABASE()')}")
    existing = seed_count(db)
    if existing:
        sys.exit(f"[중단] 이미 시드 회원이 {existing}명 있습니다. 먼저 `reset` 을 실행하세요.")

    snap = snapshot_path(args.scale, args.seed)
    header = read_snapshot_header(snap)
    if header:
        fixed_ids = read_hot_stores(snap) or []
        found = len(load_stores_by_ids(db, fixed_ids))
        if found == len(fixed_ids):
            print(f"스냅샷({snap.name}): 회원 {header[0]}, 리뷰 {header[1]} 을 그대로 적재합니다(생성·점수·랭킹 배치 없음)")
            if args.dry_run:
                print("--dry-run 이라 DB 에는 넣지 않았습니다.")
                return
            load_snapshot(db, snap)
            loaded = seed_count(db)
            if loaded != header[0]:
                sys.exit(f"[오류] 적재 뒤 시드 회원이 {loaded}명입니다(스냅샷 {header[0]}명). `reset` 후 다시 시도하세요.")
            load_bite100(db)
            print("적재 완료.")
            print(f"확인: {run_hint('verify')}")
            return
        print(f"[경고] 스냅샷의 가게 {len(fixed_ids)}곳 중 {len(fixed_ids) - found}곳이 DB 에 없어 스냅샷을 쓰지 않고 "
              "새로 생성합니다.")
    elif snap.exists():
        print(f"[경고] 스냅샷({snap.name})이 현재 형식({SNAPSHOT_HEADER})이 아니라 쓰지 않고 새로 생성합니다. "
              "`snapshot` 으로 다시 저장하세요.")

    regions = load_regions(db)
    quotas = compute_quotas(regions, scale.hot_stores, scale.min_region_stores)
    tourapi_ids = read_tourapi_store_ids(TOURAPI_MATCH_PATH)
    if not tourapi_ids:
        print(f"[경고] {TOURAPI_MATCH_PATH} 가 없어 관광공사 등록 가게를 먼저 뽑지 않습니다. "
              "`match_tourapi.py` 를 먼저 실행하세요.")
    award_rows = read_award_rows(AWARD_CSV_PATH)
    award_stores = resolve_award_stores(db, award_rows)
    missing = sorted({(r["store_name"], r["address"]) for r in award_rows} - set(award_stores))
    for name, address in missing:
        print(f"[경고] 수상 가게를 DB 에서 찾지 못했습니다: {name} / {address}")
    award_ids: Set[int] = set(award_stores.values())
    stores = load_hot_stores(db, quotas, args.seed, sorted(award_ids | set(tourapi_ids)))
    picked = {s.id for s in stores}
    stores += load_stores_by_ids(db, sorted(award_ids - picked))
    cuisines = {award_stores[key]: row["cuisine"] for row in award_rows
                if (key := (row["store_name"], row["address"])) in award_stores and row["cuisine"]}
    stores = [replace(s, awarded=True, cuisine=cuisines.get(s.id, "")) if s.id in award_ids else s for s in stores]
    regional = len(stores)
    stores = add_specialty_stores(stores, load_specialty_stores(db, scale.specialty_stores, args.seed),
                                  scale.specialty_stores)
    print(f"리뷰가 몰릴 가게 {len(stores)}곳 선정 (목표 {scale.hot_stores}, 지역 {len(quotas)}곳, "
          f"특화 보충 {len(stores) - regional}곳, 관광공사 {len({s.id for s in stores} & set(tourapi_ids))}곳, "
          f"수상 {len(award_ids)}곳)")
    if not any(s.specialty_category_id for s in stores):
        print("[경고] 특화 카테고리가 분류된 가게가 없어 특화 랭킹이 비게 됩니다. 가게 특화 분류(#102)를 먼저 적용하세요.")

    id_base = {
        "member": int(db.scalar("SELECT COALESCE(MAX(id), 0) + 1 FROM member")),
        "review": int(db.scalar("SELECT COALESCE(MAX(id), 0) + 1 FROM review")),
    }
    anchor = parse_anchor(args.anchor_date)
    data = build_dataset(scale, stores, args.seed, anchor, id_base)
    data.photos = build_photos(data, stores, args.seed)
    with_photo = len({p.review_id for p in data.photos})
    print(f"생성: 회원 {len(data.members)}, 리뷰 {len(data.reviews)}, 메뉴 "
          f"{sum(len(r.menus) for r in data.reviews)}, 사진 {len(data.photos)}장(사진 있는 리뷰 {with_photo}건), "
          f"팔로우 {len(data.follows)} (기준 시각 {anchor})")
    if data.reviews and with_photo * 100 < len(data.reviews) * 95:
        print(f"[경고] 사진 있는 리뷰가 {with_photo * 100 / len(data.reviews):.1f}% 로 목표(95%)보다 적습니다.")

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    path = OUT_DIR / f"dummy_{args.scale}_{args.seed}.sql"
    scores, store_stats = build_scores_with_stats(data, stores, anchor)
    scores.update(build_rankings(data, stores, store_stats, anchor))
    print(f"랭킹 {len(scores['ranking'])}행, 트렌드 키워드 {len(scores['trend_keyword'])}행 "
          f"(기준일 {', '.join(str(d) for d in ranking_dates(anchor))})")
    creator = next(m.id for m in data.members if m.status == "ACTIVE")
    awards = build_award_rows(award_rows, award_stores, creator)
    unlinked = list(dict.fromkeys(f"{r['sido']} {r['name']}" for r in read_award_csv(AWARD_CSV_PATH)
                                  if (r["store_name"], r["address"]) not in award_stores))
    print(f"수상 이력 {len(awards)}건. store 에 연결하지 못한 수상 가게 {len(unlinked)}개: {', '.join(unlinked)}")
    path.write_text(to_sql(data, scores, ranking_dates(anchor), awards), encoding="utf-8")
    print(f"SQL 파일: {path} ({path.stat().st_size // 1024:,} KB)")
    if args.dry_run:
        print("--dry-run 이라 DB 에는 넣지 않았습니다.")
        return
    db.execute_file(path)
    load_bite100(db)
    print("적재 완료(점수·랭킹 포함, 배치 불필요). 팀원과 같은 값을 쓰려면 `snapshot` 으로 저장해 올리세요.")
    print(f"확인: {run_hint('verify')}")


def cmd_reset(args: argparse.Namespace) -> None:
    db = Db(args.container)
    existing = seed_count(db)
    print(f"대상 컨테이너: {args.container} / 시드 회원 {existing}명 삭제")
    if existing:
        db.execute(reset_sql())
    print("삭제 완료.")


def cmd_verify(args: argparse.Namespace) -> None:
    db = Db(args.container)
    seed = f"m.email LIKE '{EMAIL_PATTERN}'"
    tag = "SUBSTRING_INDEX(SUBSTRING_INDEX(m.email, '@', 1), '.', -1)"
    print(f"== 시드 규모 (컨테이너 {args.container})")
    print(db.table(
        f"SELECT (SELECT COUNT(*) FROM member m WHERE {seed}) AS members, "
        f"(SELECT COUNT(*) FROM member m WHERE {seed} AND m.status = 'WITHDRAWN') AS withdrawn, "
        f"(SELECT COUNT(*) FROM review r JOIN member m ON m.id = r.member_id WHERE {seed}) AS reviews, "
        f"(SELECT COUNT(*) FROM review r JOIN member m ON m.id = r.member_id WHERE {seed} AND r.status = 'HIDDEN') "
        f"AS hidden, (SELECT COUNT(*) FROM member_follow f JOIN member m ON m.id = f.follower_id WHERE {seed}) "
        "AS follows"))
    print("== 더미 회원이 등록한 수상 이력")
    print(db.table(
        "SELECT a.award_type, a.grade, COUNT(*) AS n FROM store_award a JOIN member m ON m.id = a.created_by "
        f"WHERE {seed} GROUP BY a.award_type, a.grade ORDER BY a.award_type, a.grade"))
    print("== 리뷰 사진 (사진 있는 리뷰 비율 목표 95% 이상, 리뷰당 1~7장)")
    print(db.table(
        f"SELECT COUNT(DISTINCT r.id) AS reviews, COUNT(DISTINCT p.review_id) AS with_photo, "
        f"ROUND(100 * COUNT(DISTINCT p.review_id) / COUNT(DISTINCT r.id), 1) AS pct, COUNT(p.id) AS photos "
        f"FROM review r JOIN member m ON m.id = r.member_id LEFT JOIN review_photo p ON p.review_id = r.id "
        f"WHERE {seed}"))
    print(db.table(
        "SELECT c.n AS photos_per_review, COUNT(*) AS reviews FROM (SELECT p.review_id, COUNT(*) AS n "
        "FROM review_photo p JOIN review r ON r.id = p.review_id JOIN member m ON m.id = r.member_id "
        f"WHERE {seed} GROUP BY p.review_id) c GROUP BY c.n ORDER BY c.n"))
    print("== 유형별 회원·리뷰·평균 별점")
    print(db.table(
        f"SELECT {tag} AS tag, COUNT(DISTINCT m.id) AS members, COUNT(r.id) AS reviews, "
        "ROUND(AVG(r.rating), 2) AS avg_rating FROM member m LEFT JOIN review r ON r.member_id = m.id "
        f"AND r.status = 'VISIBLE' WHERE {seed} GROUP BY tag ORDER BY members DESC"))
    print("== 별점 분포(반영 리뷰, 0.5점 단위)")
    print(db.table(
        "SELECT FLOOR(r.rating * 2) / 2 AS bucket, COUNT(*) AS n FROM review r JOIN member m ON m.id = r.member_id "
        f"WHERE {seed} AND r.status = 'VISIBLE' AND m.status = 'ACTIVE' GROUP BY bucket ORDER BY bucket"))
    print("== 랭킹 후보 가게(반영 리뷰 10건 이상, 리뷰어 8명 이상) - 시도별")
    print(db.table(
        "SELECT p.name AS sido, COUNT(*) AS candidates FROM (SELECT r.store_id, COUNT(*) AS n FROM review r "
        "JOIN member m ON m.id = r.member_id WHERE r.status = 'VISIBLE' AND m.status = 'ACTIVE' GROUP BY r.store_id "
        "HAVING n >= 10) c JOIN store s ON s.id = c.store_id JOIN region g ON g.id = s.region_id "
        "JOIN region p ON p.id = g.parent_id GROUP BY p.name ORDER BY candidates DESC"))
    print(f"== 특화 카테고리별 가게 수와 전국 랭킹 후보 수(반영 리뷰 {MIN_REVIEW_COUNT}건 이상, "
          f"리뷰어 {MIN_REVIEWER_COUNT}명 이상)")
    print(db.table(
        "SELECT c.id, c.name, COUNT(s.id) AS reviewed_stores, "
        f"COALESCE(SUM(ss.review_count >= {MIN_REVIEW_COUNT} AND ss.reviewer_count >= {MIN_REVIEWER_COUNT}), 0) "
        "AS candidates FROM category c LEFT JOIN (store s JOIN store_score ss ON ss.store_id = s.id) "
        "ON s.specialty_category_id = c.id AND s.status IN ('OPEN', 'SUSPENDED') "
        "WHERE c.kind = 'SPECIALTY' GROUP BY c.id, c.name, c.sort_order ORDER BY c.sort_order"))
    print("== 랭킹 적재 현황 (시드 가게, 종류·기준일별 행 수)")
    print(db.table(
        "SELECT ranking_type, ranking_date, COUNT(*) AS n FROM ranking WHERE store_id IN (SELECT DISTINCT r.store_id "
        f"FROM review r JOIN member m ON m.id = r.member_id WHERE {seed}) GROUP BY ranking_type, ranking_date "
        "ORDER BY ranking_date, ranking_type"))
    scored = int(db.scalar(
        "SELECT COUNT(*) FROM review_weight w JOIN review r ON r.id = w.review_id JOIN member m ON m.id = r.member_id "
        f"WHERE {seed}") or 0)
    if not scored:
        print("== 배치 결과: 아직 없음 (review_weight 가 비어 있음)")
        return
    print("== 배치 결과: 유형별 평균 반영 가중치·보정폭 (보정 별점 - 원래 별점)")
    print(db.table(
        f"SELECT {tag} AS tag, COUNT(*) AS reviews, ROUND(AVG(w.weight), 3) AS avg_weight, "
        "ROUND(AVG(w.adjusted_rating - r.rating), 3) AS avg_adjust, ROUND(AVG(w.burst_factor), 3) AS avg_burst "
        "FROM review_weight w JOIN review r ON r.id = w.review_id JOIN member m ON m.id = r.member_id "
        f"WHERE {seed} GROUP BY tag ORDER BY avg_weight DESC"))
    print("== 배치 결과: 이벤트 몰림 가게의 가중 평점 vs 단순 평균")
    print(db.table(
        "SELECT s.id AS store_id, ss.review_count, ROUND(AVG(r.rating), 3) AS raw_avg, ss.weighted_score "
        "FROM store_score ss JOIN store s ON s.id = ss.store_id JOIN review r ON r.store_id = s.id "
        "AND r.status = 'VISIBLE' WHERE s.id IN (SELECT r2.store_id FROM review r2 JOIN member m ON m.id = r2.member_id "
        f"WHERE {seed} AND {tag} = 'evt') GROUP BY s.id, ss.review_count, ss.weighted_score "
        "ORDER BY ss.review_count DESC LIMIT 10"))


# ---------------------------------------------------------------------------


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="로컬 개발용 더미 리뷰 데이터 적재 도구 (docker bite-mysql 전용)")
    parser.add_argument("--container", default="bite-mysql", help="MySQL docker 컨테이너 이름")
    sub = parser.add_subparsers(dest="command")

    p = sub.add_parser("seed", help="더미 데이터를 만들어 적재(기본 명령)")
    p.add_argument("--scale", choices=sorted(SCALES), default="medium")
    p.add_argument("--seed", type=int, default=DEFAULT_SEED, help="난수 시드(같으면 같은 결과)")
    p.add_argument("--anchor-date", help="기준 날짜(YYYY-MM-DD). 기본은 지금")
    p.add_argument("--dry-run", action="store_true", help="SQL 파일만 만들고 DB 에는 넣지 않음")
    p.set_defaults(func=cmd_seed)

    sub.add_parser("reset", help="시드 회원과 하위 데이터 삭제").set_defaults(func=cmd_reset)
    sub.add_parser("verify", help="분포·랭킹 후보·배치 결과 요약").set_defaults(func=cmd_verify)
    p = sub.add_parser("snapshot", help="지금 DB 의 시드 계산 결과를 파일로 저장(seed 때 자동 적재)")
    p.add_argument("--scale", choices=sorted(SCALES), default="medium")
    p.add_argument("--seed", type=int, default=DEFAULT_SEED)
    p.set_defaults(func=cmd_snapshot)
    return parser


def main(argv: Optional[Sequence[str]] = None) -> None:
    parser = build_parser()
    args = parser.parse_args(argv)
    if not getattr(args, "func", None):
        args = parser.parse_args(["seed", *(argv if argv is not None else sys.argv[1:])])
    args.func(args)


if __name__ == "__main__":
    main()
