# FUNC-AWARD-003 선정 뱃지

| 항목 | 내용 |
| --- | --- |
| 도메인 | AWARD |
| 기능 유형 | UI 표시·상호작용 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | BITE 100에 선정된 가게의 카드와 상세에 "BITE 100 · 서울특별시 일식 · 2026 · 2년 연속" 같은 선정 뱃지를 붙인다. 뱃지는 storeCard와 가게 상세의 `badges.bite100` 배열로 내려가며, storeCard를 쓰는 모든 화면(목록·지도·검색·랭킹·테마·내 맛집·명단)과 가게 상세에 같은 규칙으로 표시된다. |

## 실행 조건
- 시작 조건: storeCard 또는 가게 상세 응답을 만들 때
- 업무 입력: 응답에 들어갈 가게 ID 목록
- 선행 조건: 없음. 선정 이력이 없으면 빈 배열이다.
- 종료 조건: 가게마다 `badges.bite100`이 배열로 채워진다.

## 기본 처리 흐름
1. 가장 최근 선정 연도 `Y = MAX(bite100_award.award_year)`를 구한다(요청당 한 번).
2. 응답 가게 ID들로 `award_year = Y`인 행을 한 번에 읽는다(`idx_bite100_store`).
3. 가게마다 `{ year, regionName, categoryName, consecutiveYears }` 배열을 만든다. `region_id=1`은 "전국", `category_id=0`은 "전체"로 표기한다.
4. 배열 순서: 넓은 지역(전국 → 시도 → 구) → 넓은 분야(전체 → 기본 → 특화).
5. 행이 없으면 `[]`.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 선정 이력이 없는 가게 | `badges.bite100: []` | 없음 |
| 첫 선정 전 | 모든 가게 `[]` | 없음 |
| 지난 연도에만 선정된 가게 | 최신 선정 연도 기준이므로 `[]`. 지난 명단은 BITE 100 화면에서 연도를 골라 볼 수 있다 | 없음 |
| 선정 후 폐업 | 그해 동안 뱃지가 유지된다. 화면은 폐업 표시를 함께 한다 | 없음 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `bite100_award`(award_year, region_id, category_id, store_id, consecutive_years), `region.name`, `category.name`
- 뱃지는 저장하지 않고 응답할 때마다 만든다. 목록 한 페이지당 조회는 한 번(IN 조건)이다.

## 권한 및 UI 처리
- 전체 공개.
- 카드에는 첫 번째 항목만 작은 뱃지로, 가게 상세에는 전체 항목을 보여 준다(화면 결정).
- 랭킹 배지(`badges.ranking`)와 수상 태그(`badges.awards`)와 함께 표시된다.

## 연관 기능
- 선행: [FUNC-AWARD-001](FUNC-AWARD-001.md) BITE 100 선정 실행
- 사용처: [FUNC-STORE-008](../store/FUNC-STORE-008.md), [FUNC-RANKING-003](../ranking/FUNC-RANKING-003.md), [FUNC-AWARD-002](FUNC-AWARD-002.md) 연도별 선정 명단 조회, 가게 목록·지도·검색(STORE)
- 결합 계약: 가게 상세 API [API-STORE-005](../../apis/store/API-STORE-005.md)와 storeCard의 `badges.bite100`은 같은 구조다.
- 다른 기능의 책임:
  - 랭킹 배지는 RANKING 도메인([FUNC-RANKING-004](../ranking/FUNC-RANKING-004.md)), 수상 태그는 ADMIN 도메인(store_award)의 책임이다.

## 수용 기준
- AC-AWARD-003-01: 최신 선정 연도에 선정된 가게에만 `badges.bite100` 항목이 있다.
- AC-AWARD-003-02: 항목에 연도, 지역, 분야, 연속 선정 횟수가 있다.
- AC-AWARD-003-03: 전국·전체와 서울특별시·일식에 함께 선정된 가게는 전국·전체 항목이 먼저 온다.
- AC-AWARD-003-04: 지난 연도에만 선정된 가게는 `[]`이다.
- AC-AWARD-003-05: 같은 가게는 목록과 상세에서 같은 뱃지를 보여 준다.

## 제외 범위
- 뱃지 이미지 디자인
- 지난 연도 뱃지 누적 표시

## 비고
- 뱃지는 "현재 유효한" 선정, 즉 가장 최근 선정 연도만 보여 준다(1년 고정 원칙).
- 한 가게가 여러 조합에 선정되면 모두 배열에 담는다.
