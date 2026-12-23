# FUNC-RANKING-004 랭킹 배지

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | UI 표시·상호작용 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 가게가 현재 실시간 랭킹 Top100 안에 있으면 가게 카드와 가게 상세에 대표 순위 배지 하나(예: "마포구 일식 2위")를 보여 준다. 배지는 storeCard의 `badges.ranking`과 가게 상세의 `badges.ranking`으로 내려가며, 가게 목록·지도·검색·랭킹·테마·내 맛집 등 storeCard를 쓰는 모든 곳에 같은 규칙으로 붙는다. |

## 실행 조건
- 시작 조건: storeCard 또는 가게 상세 응답을 만들 때
- 업무 입력: 가게 ID 목록
- 선행 조건: 없음. REALTIME 랭킹이 없으면 배지는 `null`이다.
- 종료 조건: 가게마다 `badges.ranking`이 객체 또는 `null`로 채워진다.

## 기본 처리 흐름
1. REALTIME의 가장 최근 `ranking_date`를 구한다(요청당 한 번).
2. 응답에 들어갈 가게 ID들로 그 기준일의 `ranking` 행을 한 번에 읽는다(`idx_ranking_store`).
3. 가게마다 대표 행 하나를 고른다: `rank_no`가 가장 작은 행. 같으면 넓은 지역(전국 → 시도 → 구), 그다음 넓은 카테고리(전체 → 기본 → 특화) 순으로 고른다.
4. `{ regionName, categoryName, rank }`로 만든다. `region_id=1`은 "전국", `category_id=0`은 "전체"로 표기한다.
5. 행이 없는 가게는 `badges.ranking = null`이다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 가게가 어느 Top100에도 없음 | `badges.ranking: null`. 화면은 배지를 그리지 않는다 | 없음 |
| 첫 랭킹 배치 전 | 모든 가게 `null` | 없음 |
| 기준일 이후 폐업 | 다음 배치 전까지 배지가 남을 수 있다. 화면은 폐업 표시를 우선한다 | 없음 |
| ranking 조회 실패(DB 장애) | 배지는 storeCard 필수 필드라 생략하거나 null로 대신하지 않는다. 응답 전체가 공통 예외 처리(DB 장애)를 따른다 | 공통 제외 코드 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `ranking`(REALTIME, 최신 기준일), `region.name`, `category.name`
- 배지는 저장하지 않고 응답할 때마다 계산한다. 목록 한 페이지(최대 50개)당 ranking 조회는 한 번(IN 조건)으로 끝낸다.

## 권한 및 UI 처리
- 전체 공개. 로그인 여부와 무관하다.
- 화면 표기: "{regionName} {categoryName} {rank}위". 전국·전체면 "전국 {rank}위"로 줄여 쓸 수 있다. Top10이면 강조 색을 쓴다(디자인 결정).
- BITE 100(`badges.bite100`)과 수상(`badges.awards`) 배지는 AWARD·ADMIN 도메인이 채운다.

## 연관 기능
- 선행: [FUNC-RANKING-002](FUNC-RANKING-002.md) 랭킹 산출
- 사용처: [FUNC-STORE-008](../store/FUNC-STORE-008.md), [FUNC-RANKING-003](FUNC-RANKING-003.md) 랭킹 조회, 가게 목록·지도·검색(STORE), 내 맛집(MYP)
- 결합 계약: 가게 상세 API [API-STORE-005](../../apis/store/API-STORE-005.md)의 `badges.ranking`과 storeCard `badges.ranking`은 같은 구조 `{ regionName: String, categoryName: String, rank: Number }` 또는 `null`이다.
- 다른 기능의 책임:
  - BITE 100 배지는 AWARD 도메인, 수상 태그는 ADMIN 도메인(store_award)의 책임이다.

## 수용 기준
- AC-RANKING-004-01: 최신 기준일 Top100에 있는 가게에만 `badges.ranking`이 채워진다.
- AC-RANKING-004-02: 마포구 일식 2위이면서 전국 전체 40위인 가게는 "마포구 일식 2위"가 대표 배지다.
- AC-RANKING-004-03: 서울특별시 일식 1위와 마포구 일식 1위를 동시에 가진 가게는 "서울특별시 일식 1위"가 대표 배지다.
- AC-RANKING-004-04: 랭킹 밖 가게는 `badges.ranking: null`이다.
- AC-RANKING-004-05: 같은 가게는 목록·상세·랭킹 화면에서 같은 배지를 보여 준다.

## 제외 범위
- 배지 이미지 디자인
- 여러 순위 배지 동시 표시

## 비고
- "순위권" = 최신 기준일 REALTIME Top100 안.
- 가게당 배지는 하나만 보여 준다. 가장 좋은 순위를 고르고, 같으면 더 넓은 범위가 더 의미 있는 성과이므로 넓은 범위를 고른다.
