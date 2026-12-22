#!/usr/bin/env python3
"""
공공데이터 CSV(일반음식점 + 휴게음식점 선별 + 제과점영업)를 전처리하여
MySQL `store` 테이블에 LOAD DATA로 바로 적재할 수 있는 TSV 파일을 생성한다.

필요 패키지:
    pip install pyproj

실행 예시 (항상 프로젝트 루트에서 실행한다. .env, db/seed_common.sql 을 상대경로로 읽는다):
    # .env 에 STORE_CSV_DIR=./data/store_csv 를 설정해 둔 경우 (팀 공통 값, /data/store_csv/ 는 .gitignore 대상)
    python3 scripts/preprocess_stores.py

    # 경로를 직접 지정하는 경우
    python3 scripts/preprocess_stores.py --input-dir "./data/store_csv"

    # 빠른 테스트(상위 1,000건만)
    python3 scripts/preprocess_stores.py --limit 1000
"""

from __future__ import annotations

import argparse
import csv
import os
import re
import sys
from collections import Counter
from datetime import datetime
from pathlib import Path
from typing import Dict, List, Optional, Tuple

try:
    from pyproj import CRS, Transformer
except ImportError:
    print(
        "[오류] pyproj 패키지가 필요합니다. 먼저 아래 명령으로 설치해 주세요:\n"
        "  pip install pyproj",
        file=sys.stderr,
    )
    sys.exit(1)


# ---------------------------------------------------------------------------
# 1. 입력 파일 및 필터 설정
# ---------------------------------------------------------------------------

ENV_CSV_DIR_KEY = "STORE_CSV_DIR"
DEFAULT_SEED_SQL = "db/seed_common.sql"


def read_env_var(key: str, env_file: Path = Path(".env")) -> Optional[str]:
    """환경변수 또는 루트 .env 파일에서 지정한 키만 읽어온다."""
    val = os.environ.get(key)
    if val:
        return val.strip()
    if not env_file.exists():
        return None
    for raw_line in env_file.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        if k.strip() == key:
            return v.strip().strip('"').strip("'")
    return None

# 휴게음식점 동기화 대상 업태 (FUNC-STORE-001 비고 기준)
BASE_REST_ALLOWED_UPTAE = {
    "커피숍",
    "다방",
    "전통찻집",
    "떡카페",
    "아이스크림",
    "과자점",
    "패스트푸드",
}

# ---------------------------------------------------------------------------
# 2. 업태구분명 -> 기본 카테고리 이름 (FUNC-COMMON-001 확정 기준)
#    외국음식전문점(인도,태국등), 뷔페식 등 매핑 표에 없는 업태는 '기타'로 처리한다.
#    ※ 특화 카테고리(FUNC-COMMON-002)는 여기서 NULL로 저장하고, 적재 후 서버의 일괄 분류로 지정한다.
#      (--bite-backend.specialty-backfill.mode=dry-run → 확인 → apply. 분류 규칙은 서버 코드 한 곳에만 둔다)
# ---------------------------------------------------------------------------

UPTAE_TO_BASE_CATEGORY: Dict[str, str] = {
    # 한식
    "한식": "한식",
    "식육(숯불구이)": "한식",
    "탕류(보신용)": "한식",
    "냉면집": "한식",
    "복어취급": "한식",
    "횟집": "한식",
    # 중식
    "중국식": "중식",
    # 일식
    "일식": "일식",
    # 양식
    "경양식": "양식",
    "패밀리레스트랑": "양식",
    # 분식
    "분식": "분식",
    "김밥(도시락)": "분식",
    # 카페
    "까페": "카페",
    "전통찻집": "카페",
    "커피숍": "카페",
    "다방": "카페",
    "떡카페": "카페",
    "아이스크림": "카페",
    "과자점": "카페",
    "제과점영업": "카페",
    # 패스트푸드
    "패스트푸드": "패스트푸드",
    "통닭(치킨)": "패스트푸드",
    # 주점
    "호프/통닭": "주점",
    "정종/대포집/소주방": "주점",
    "감성주점": "주점",
    "라이브카페": "주점",
}


# ---------------------------------------------------------------------------
# 4. 행정구역 명칭 정규화 사전 (FUNC-COMMON-003)
# ---------------------------------------------------------------------------

SIDO_ALIASES: Dict[str, str] = {
    "서울": "서울특별시",
    "서울시": "서울특별시",
    "부산": "부산광역시",
    "부산시": "부산광역시",
    "대구": "대구광역시",
    "대구시": "대구광역시",
    "인천": "인천광역시",
    "인천시": "인천광역시",
    "광주": "광주광역시",
    "광주시": "광주광역시",
    "대전": "대전광역시",
    "대전시": "대전광역시",
    "울산": "울산광역시",
    "울산시": "울산광역시",
    "세종": "세종특별자치시",
    "세종시": "세종특별자치시",
    "경기": "경기도",
    "강원": "강원특별자치도",
    "강원도": "강원특별자치도",
    "충북": "충청북도",
    "충남": "충청남도",
    "전북": "전북특별자치도",
    "전라북도": "전북특별자치도",
    "전남": "전라남도",
    "경북": "경상북도",
    "경남": "경상남도",
    "제주": "제주특별자치도",
    "제주도": "제주특별자치도",
}

GWANGJU_GU_SET = {"광산구", "남구", "동구", "북구", "서구"}

# 과거 행정구역 / 통폐합 / 개편 보정: (정규화 시도, 원 시군구) -> (정식 시도, 정식 시군구)
SIGUNGU_ALIASES: Dict[Tuple[str, str], Tuple[str, str]] = {
    ("경상북도", "군위군"): ("대구광역시", "군위군"),
    ("인천광역시", "남구"): ("인천광역시", "미추홀구"),
    # 2026.07 개편 이전 옛 인천 구 표기가 지번 등에 남아 있을 경우 폴백
    ("인천광역시", "서구"): ("인천광역시", "서해구"),
    ("인천광역시", "동구"): ("인천광역시", "제물포구"),
    ("인천광역시", "중구"): ("인천광역시", "제물포구"),
    ("경기도", "여주군"): ("경기도", "여주시"),
    ("경기도", "양주군"): ("경기도", "양주시"),
    ("경기도", "포천군"): ("경기도", "포천시"),
    ("경기도", "광주군"): ("경기도", "광주시"),
    ("경기도", "화성군"): ("경기도", "화성시"),
    ("경기도", "김포군"): ("경기도", "김포시"),
    ("경기도", "용인군"): ("경기도", "용인시"),
    ("경기도", "파주군"): ("경기도", "파주시"),
    ("경기도", "이천군"): ("경기도", "이천시"),
    ("경기도", "안성군"): ("경기도", "안성시"),
    ("충청남도", "당진군"): ("충청남도", "당진시"),
    ("충청남도", "연기군"): ("세종특별자치시", "세종특별자치시"),
    ("충청북도", "청원군"): ("충청북도", "청주시"),
    ("경상남도", "마산시"): ("경상남도", "창원시"),
    ("경상남도", "진해시"): ("경상남도", "창원시"),
    ("경상남도", "창원군"): ("경상남도", "창원시"),
    ("경상남도", "양산군"): ("경상남도", "양산시"),
    ("경상남도", "김해군"): ("경상남도", "김해시"),
    ("경상남도", "거제군"): ("경상남도", "거제시"),
    ("경상남도", "사천군"): ("경상남도", "사천시"),
    ("경상남도", "통영군"): ("경상남도", "통영시"),
    ("경상남도", "밀양군"): ("경상남도", "밀양시"),
    ("제주특별자치도", "북제주군"): ("제주특별자치도", "제주시"),
    ("제주특별자치도", "남제주군"): ("제주특별자치도", "서귀포시"),
    ("울산광역시", "울산군"): ("울산광역시", "울주군"),
}


# ---------------------------------------------------------------------------
# 5. 좌표 변환기 (EPSG:5174 Bessel 중부원점 -> WGS84 EPSG:4326)
#    국토지리정보원 7-parameter 보정 적용 (카카오맵/네이버지도 오차 최소화)
# ---------------------------------------------------------------------------

CRS_EPSG_5174 = CRS.from_proj4(
    "+proj=tmerc +lat_0=38 +lon_0=127.0028902777778 +k=1 "
    "+x_0=200000 +y_0=500000 +ellps=bessel +units=m +no_defs "
    "+towgs84=-115.80,474.99,674.11,1.16,-2.31,-1.63,6.43"
)
CRS_WGS84 = CRS.from_epsg(4326)
TRANSFORMER = Transformer.from_crs(CRS_EPSG_5174, CRS_WGS84, always_xy=True)


def convert_xy(raw_x: str, raw_y: str) -> Tuple[Optional[float], Optional[float], Optional[float], Optional[float], str]:
    """원본 X, Y를 (src_x, src_y, lat, lng, geocode_status)로 변환한다."""
    if not raw_x or not raw_y:
        return None, None, None, None, "MISSING"
    try:
        src_x = float(raw_x)
        src_y = float(raw_y)
    except ValueError:
        return None, None, None, None, "FAILED"

    if src_x == 0.0 and src_y == 0.0:
        return src_x, src_y, None, None, "MISSING"

    try:
        lng, lat = TRANSFORMER.transform(src_x, src_y)
    except Exception:
        return src_x, src_y, None, None, "FAILED"

    # FUNC-STORE-010: 국내 범위(위도 33~39, 경도 124~132) 검증
    if 33.0 <= lat <= 39.0 and 124.0 <= lng <= 132.0:
        return src_x, src_y, round(lat, 7), round(lng, 7), "OK"
    return src_x, src_y, None, None, "FAILED"


# ---------------------------------------------------------------------------
# 6. seed_common.sql 파서 (단일 진실 원천)
# ---------------------------------------------------------------------------

CATEGORY_TUPLE_RE = re.compile(
    r"\(\s*(\d+)\s*,\s*'([^']+)'\s*,\s*'(BASE|SPECIALTY)'\s*,\s*(NULL|\d+)\s*,\s*\d+\s*\)"
)
REGION_TUPLE_RE = re.compile(
    r"\(\s*(\d+)\s*,\s*'([^']+)'\s*,\s*'(COUNTRY|SIDO|SIGUNGU)'\s*,\s*(NULL|\d+)\s*,\s*\d+\s*\)"
)


def load_seed_maps(seed_sql_path: Path):
    """seed_common.sql에서 category/region ID 매핑을 읽어온다."""
    sql_text = seed_sql_path.read_text(encoding="utf-8")

    base_cat_id: Dict[str, int] = {}
    # (parent_base_name, specialty_name) -> specialty_id
    specialty_cat_id: Dict[Tuple[str, str], int] = {}
    id_to_base_name: Dict[int, str] = {}

    cat_rows = CATEGORY_TUPLE_RE.findall(sql_text)
    for cid_s, name, kind, parent_s in cat_rows:
        cid = int(cid_s)
        if kind == "BASE":
            base_cat_id[name] = cid
            id_to_base_name[cid] = name

    for cid_s, name, kind, parent_s in cat_rows:
        cid = int(cid_s)
        if kind == "SPECIALTY" and parent_s != "NULL":
            parent_name = id_to_base_name.get(int(parent_s))
            if parent_name:
                specialty_cat_id[(parent_name, name)] = cid

    sido_id_to_name: Dict[int, str] = {}
    # (sido_name, sigungu_name) -> region_id
    sigungu_map: Dict[Tuple[str, str], int] = {}

    reg_rows = REGION_TUPLE_RE.findall(sql_text)
    for rid_s, name, level, parent_s in reg_rows:
        rid = int(rid_s)
        if level == "SIDO":
            sido_id_to_name[rid] = name

    for rid_s, name, level, parent_s in reg_rows:
        rid = int(rid_s)
        if level == "SIGUNGU" and parent_s != "NULL":
            sido_name = sido_id_to_name.get(int(parent_s))
            if sido_name:
                sigungu_map[(sido_name, name)] = rid

    if len(base_cat_id) != 9:
        raise RuntimeError(f"기본 카테고리가 9개가 아닙니다: {base_cat_id}")
    if not sigungu_map:
        raise RuntimeError("seed_common.sql에서 SIGUNGU 행을 읽지 못했습니다.")

    return base_cat_id, sigungu_map


# ---------------------------------------------------------------------------
# 7. 지역/카테고리/포맷 유틸
# ---------------------------------------------------------------------------

def parse_region_id(
    road_addr: str,
    jibun_addr: str,
    sigungu_map: Dict[Tuple[str, str], int],
) -> Tuple[Optional[int], Optional[Tuple[str, str]]]:
    """도로명주소(없으면 지번주소)에서 (시도, 시군구)를 추출해 region_id를 찾는다."""
    for addr in (road_addr, jibun_addr):
        if not addr:
            continue
        tokens = addr.split()
        if not tokens:
            continue

        raw_sido = tokens[0]
        sido = SIDO_ALIASES.get(raw_sido, raw_sido)

        # 세종특별자치시는 두 번째 토큰이 읍·면·동·도로명이어도 바로 세종특별자치시로 매핑
        if sido == "세종특별자치시":
            rid = sigungu_map.get(("세종특별자치시", "세종특별자치시"))
            if rid is not None:
                return rid, ("세종특별자치시", "세종특별자치시")

        if len(tokens) < 2:
            continue

        raw_sigungu = tokens[1]

        # FUNC-COMMON-003: 전남광주통합특별시 -> 두 번째 토큰으로 광주광역시 / 전라남도 분기
        if sido == "전남광주통합특별시":
            sido = "광주광역시" if raw_sigungu in GWANGJU_GU_SET else "전라남도"

        pair = SIGUNGU_ALIASES.get((sido, raw_sigungu), (sido, raw_sigungu))
        rid = sigungu_map.get(pair)
        if rid is not None:
            return rid, pair

    # 실패 시 디버깅용 첫 2토큰 반환
    fallback_addr = road_addr or jibun_addr
    toks = fallback_addr.split()
    return None, (toks[0] if len(toks) > 0 else "", toks[1] if len(toks) > 1 else "")


def normalize_datetime(val: str) -> Optional[str]:
    """YYYY-MM-DD HH:MM:SS 또는 YYYYMMDDHHMMSS 문자열을 MySQL DATETIME 형식으로 정리."""
    v = val.strip()
    if not v:
        return None
    if len(v) == 19 and v[4] == "-" and v[10] == " ":
        return v
    digits = re.sub(r"\D", "", v)
    if len(digits) >= 14:
        return f"{digits[0:4]}-{digits[4:6]}-{digits[6:8]} {digits[8:10]}:{digits[10:12]}:{digits[12:14]}"
    if len(digits) == 8:
        return f"{digits[0:4]}-{digits[4:6]}-{digits[6:8]} 00:00:00"
    return None


def tsv_field(val: Optional[object]) -> str:
    """MySQL LOAD DATA (TAB 구분, ESCAPED BY '\\\\') 안전 포맷."""
    if val is None:
        return r"\N"
    s = str(val)
    if s == "":
        return r"\N"
    s = s.replace("\\", "\\\\").replace("\t", " ").replace("\r", " ").replace("\n", " ")
    return s


def detect_encoding(path: Path) -> str:
    with path.open("rb") as f:
        sample = f.read(65536)
    for enc in ("utf-8-sig", "utf-8", "cp949", "euc-kr"):
        try:
            sample.decode(enc)
            return enc
        except UnicodeDecodeError:
            continue
    return "cp949"


# ---------------------------------------------------------------------------
# 8. 메인 처리
# ---------------------------------------------------------------------------

def main() -> None:
    parser = argparse.ArgumentParser(description="BITE 공공데이터 CSV 전처리 스크립트")
    parser.add_argument(
        "--input-dir",
        default=None,
        help=f"다운받은 공공데이터 CSV 폴더 경로 (미지정 시 환경변수/.env의 {ENV_CSV_DIR_KEY} 사용)",
    )
    parser.add_argument(
        "--seed-sql",
        default=DEFAULT_SEED_SQL,
        help=f"category/region 시드 SQL 경로 (기본: {DEFAULT_SEED_SQL})",
    )
    parser.add_argument(
        "--output",
        default=None,
        help="출력 TSV 파일 경로 (기본: <input-dir>/store_load.tsv)",
    )
    parser.add_argument(
        "--include-general-cook",
        action="store_true",
        help="휴게음식점의 '일반조리판매' 업태도 포함",
    )
    parser.add_argument(
        "--sido",
        default=None,
        help="특정 시도만 추출하고 싶을 때 지정 (예: 서울특별시)",
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=None,
        help="테스트용 최대 출력 건수 제한",
    )
    args = parser.parse_args()

    raw_input_dir = args.input_dir or read_env_var(ENV_CSV_DIR_KEY)
    if not raw_input_dir:
        print(
            f"[오류] CSV 폴더 경로가 지정되지 않았습니다.\n"
            f"  1) .env 에 {ENV_CSV_DIR_KEY}=<CSV폴더경로> 를 추가하거나\n"
            f"  2) --input-dir <CSV폴더경로> 옵션을 넘겨 주세요.",
            file=sys.stderr,
        )
        sys.exit(1)

    input_dir = Path(raw_input_dir).expanduser()
    seed_sql = Path(args.seed_sql)
    output_path = Path(args.output).expanduser() if args.output else input_dir / "store_load.tsv"

    if not seed_sql.exists():
        print(f"[오류] 시드 SQL 파일을 찾을 수 없습니다: {seed_sql}", file=sys.stderr)
        sys.exit(1)

    base_cat_id, sigungu_map = load_seed_maps(seed_sql)
    print(f"[시드 로드 완료] 기본 카테고리 {len(base_cat_id)}개, 시군구 {len(sigungu_map)}개")

    rest_allowed = set(BASE_REST_ALLOWED_UPTAE)
    if args.include_general_cook:
        rest_allowed.add("일반조리판매")

    # (파일명, 허용 업태 집합 또는 None=영업중 전체, 강제 기본 카테고리 또는 None)
    targets = [
        ("식품_일반음식점.csv", None, None),
        ("식품_휴게음식점.csv", rest_allowed, None),
        ("식품_제과점영업.csv", None, "카페"),
    ]

    synced_at = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    seen_keys = set()

    stats = Counter()
    cat_stats = Counter()
    geo_stats = Counter()
    unknown_uptae = Counter()
    unmapped_regions = Counter()

    output_path.parent.mkdir(parents=True, exist_ok=True)

    with output_path.open("w", encoding="utf-8", newline="") as out_f:
        for fname, allowed_uptae, forced_base_cat in targets:
            csv_path = input_dir / fname
            if not csv_path.exists():
                print(f"[경고] 파일 없음, 건너뜀: {csv_path}", file=sys.stderr)
                continue

            enc = detect_encoding(csv_path)
            print(f"\n[처리 시작] {fname} (encoding={enc})")
            file_written = 0

            with csv_path.open("r", encoding=enc, errors="replace", newline="") as in_f:
                reader = csv.DictReader(in_f)
                for row in reader:
                    stats["total_read"] += 1

                    # 1) 영업중('01')만 적재
                    st_code = (row.get("영업상태코드") or "").strip()
                    if st_code != "01":
                        stats["skip_closed"] += 1
                        continue

                    # 2) 휴게음식점 선별 필터
                    uptae = (row.get("업태구분명") or "").strip()
                    if allowed_uptae is not None and uptae not in allowed_uptae:
                        stats["skip_excluded_uptae"] += 1
                        continue

                    # 3) 필수값(관리번호, 사업장명) 확인
                    source_key = (row.get("관리번호") or "").strip()
                    name = (row.get("사업장명") or "").strip()
                    if not source_key or not name:
                        stats["skip_missing_required"] += 1
                        continue
                    if source_key in seen_keys:
                        stats["skip_duplicate_key"] += 1
                        continue

                    # 4) 지역 매핑 (필수 FK)
                    road_addr = (row.get("도로명주소") or "").strip()
                    jibun_addr = (row.get("지번주소") or "").strip()
                    region_id, reg_pair = parse_region_id(road_addr, jibun_addr, sigungu_map)
                    if region_id is None:
                        stats["skip_region_unmapped"] += 1
                        unmapped_regions[reg_pair] += 1
                        continue

                    if args.sido and reg_pair and reg_pair[0] != args.sido:
                        stats["skip_sido_filter"] += 1
                        continue

                    # 5) 기본 카테고리 매핑 (특화 카테고리는 NULL, 적재 후 서버에서 일괄 분류)
                    if forced_base_cat is not None:
                        base_name = forced_base_cat
                    else:
                        base_name = UPTAE_TO_BASE_CATEGORY.get(uptae)
                        if base_name is None:
                            base_name = "기타"
                            if uptae:
                                unknown_uptae[uptae] += 1
                    category_id = base_cat_id[base_name]
                    specialty_id = None

                    # 6) 좌표 변환 (EPSG:5174 -> WGS84)
                    raw_x = (row.get("좌표정보(X)") or "").strip()
                    raw_y = (row.get("좌표정보(Y)") or "").strip()
                    src_x, src_y, lat, lng, geo_status = convert_xy(raw_x, raw_y)

                    phone = (row.get("전화번호") or "").strip() or None
                    source_modified_at = normalize_datetime(row.get("최종수정시점") or "")

                    seen_keys.add(source_key)

                    # store 테이블 적재 컬럼 순서 (db/load_stores.sql 과 동일)
                    cols = [
                        source_key,
                        name[:100],
                        category_id,
                        specialty_id,
                        region_id,
                        road_addr[:255] if road_addr else None,
                        jibun_addr[:255] if jibun_addr else None,
                        phone[:30] if phone else None,
                        "OPEN",
                        None,  # closed_at
                        f"{src_x:.6f}" if src_x is not None else None,
                        f"{src_y:.6f}" if src_y is not None else None,
                        f"{lat:.7f}" if lat is not None else None,
                        f"{lng:.7f}" if lng is not None else None,
                        geo_status,
                        "PENDING",  # kakao_match_status
                        source_modified_at,
                        synced_at,
                    ]
                    out_f.write("\t".join(tsv_field(c) for c in cols) + "\n")

                    file_written += 1
                    stats["written"] += 1
                    cat_stats[base_name] += 1
                    geo_stats[geo_status] += 1

                    if args.limit and stats["written"] >= args.limit:
                        break

            print(f"[처리 완료] {fname}: 적재 대상 {file_written:,}건")
            if args.limit and stats["written"] >= args.limit:
                print(f"[안내] --limit {args.limit} 도달로 조기 종료합니다.")
                break

    print("\n==================== 전처리 요약 ====================")
    print(f"출력 파일             : {output_path}")
    print(f"총 읽은 행            : {stats['total_read']:,}")
    print(f"적재 대상 (written)   : {stats['written']:,}")
    print(f"  - 폐업 제외         : {stats['skip_closed']:,}")
    print(f"  - 휴게 업태 제외    : {stats['skip_excluded_uptae']:,}")
    print(f"  - 필수값 누락 제외  : {stats['skip_missing_required']:,}")
    print(f"  - 중복 키 제외      : {stats['skip_duplicate_key']:,}")
    print(f"  - 지역 매핑 실패    : {stats['skip_region_unmapped']:,}")
    if args.sido:
        print(f"  - 시도 필터 제외    : {stats['skip_sido_filter']:,}")
    print(f"좌표 변환 상태        : {dict(geo_stats)}")
    print(f"기본 카테고리 분포    : {dict(cat_stats.most_common())}")

    if unknown_uptae:
        print(f"\n[참고] 매핑표에 없어 '기타' 처리된 업태: {unknown_uptae.most_common(20)}")
    if unmapped_regions:
        print(f"\n[경고] 지역 매핑 실패 상위 20개: {unmapped_regions.most_common(20)}")


if __name__ == "__main__":
    main()
