# FUNC-RANKING-003 랭킹 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 사용자가 지역과 카테고리(전체·기본·특화)를 골라 실시간 랭킹 Top10 또는 Top100을 본다. 각 항목은 순위, 순위 변동(▲▼·NEW), 가게 카드(이름·카테고리·지역·대표 사진·가중 평점·리뷰 수·배지)를 보여 주고, 항목을 누르면 가게 상세로 간다. 홈은 Top10 카드, 랭킹 화면은 Top100 목록을 쓴다. |
| 연결 API | [API-RANKING-001](../../apis/ranking/API-RANKING-001.md), [API-RANKING-003](../../apis/ranking/API-RANKING-003.md) |

## 실행 조건
- 시작 조건: 홈(S01) 진입, 랭킹 화면(S05) 진입, 지역·카테고리 탭 변경
- 업무 입력: `regionId`(기본 1 전국), `categoryId`(기본 0 전체), `limit`(10 또는 100, 기본 10)
- 선행 조건: 없음. 랭킹 배치가 한 번도 성공하지 않았으면 빈 결과를 돌려준다.
- 종료 조건: 기준일, 계산 시각, 순위 목록이 반환된다.

## 기본 처리 흐름
1. 입력을 검증한다. `limit`은 10·100만, `regionId`는 `region`에 있어야 하고, `categoryId`는 0이거나 `category`에 있어야 한다.
2. `ranking_type='REALTIME'`의 가장 최근 `ranking_date`를 구한다.
3. 기준일·지역·카테고리의 `rank_no <= limit` 행을 순위 오름차순으로 읽는다.
4. 직전 기준일(기준일보다 작은 가장 최근 `ranking_date`)의 같은 조건 행을 읽어 가게별 직전 순위를 구한다.
5. 항목마다 `rankChange = 직전 순위 − 오늘 순위`를 계산한다. 직전 목록에 없으면 `rankChange=null`, `isNew=true`. 직전 기준일 자체가 없으면 모든 항목이 `rankChange=null`, `isNew=false`.
6. 가게별 storeCard(store, store_score, 대표 사진, badges)를 채우고, 최신 공개 리뷰 사진을 최대 5장(`thumbnailUrls`) 담는다. 동네 랭킹도 같다.
7. 기준일의 RANKING 배치 완료 시각(`batch_job_history.finished_at`)을 `calculatedAt`으로 담아 반환한다.

## 동네 랭킹 흐름
동네(`areaName`, [FUNC-COMMON-004](../common/FUNC-COMMON-004.md))는 저장하지 않으므로 배치 순위를 읽지 않고 요청 시점에 계산한다. "배치 결과만 읽기" 원칙의 예외다. 서울·부산·대구·대전만 제공한다.

1. 동네 목록: 시도 ID를 받아 랭킹 후보 가게를 시군구·동네별로 세고, 가게 많은 순(같으면 동네 이름, 시군구 ID 순)으로 돌려준다. 동네 이름을 뽑지 못한 가게는 뺀다.
2. 동네 랭킹: 시군구 ID와 동네 이름을 받아 그 동네 후보를 가중 평점 → 리뷰 수 → 가게 ID 내림차순으로 `limit`개까지 순위를 매긴다. 시군구로 나누는 것은 여러 구에 있는 같은 동네 이름(예: 신사)이 섞이지 않게 하기 위해서다.
3. 후보 조건(영업·휴업, 점수 있음, 반영 리뷰 10개·리뷰어 8명 이상)은 [FUNC-RANKING-001](FUNC-RANKING-001.md)과 같고, 점수는 `store_score`의 현재 값이다.
4. 순위 변동은 주지 않는다(`rankChange=null`, `isNew=false`). 기준일·계산 시각은 최신 배치 값이고, 첫 랭킹 배치 전이면 동네 랭킹은 빈 결과다(동네 목록은 `store_score`만 있으면 나온다).

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| `limit`이 10·100이 아님 | 400 응답 | `INVALID_INPUT` |
| 없는 `regionId`·`categoryId`, 숫자가 아님 | 400 응답 | `INVALID_INPUT` |
| 조합에 순위가 없음 | `items: []`로 성공 응답. 화면은 "아직 이 조건의 랭킹이 없어요" | 없음 |
| `areaName`이 공백이거나 `regionId`가 대상 4개 시도의 시군구가 아님 | 400 응답 | `INVALID_INPUT` |
| 동네 목록의 `regionId`가 없거나 대상 4개 시도가 아님 | 400 응답 | `INVALID_INPUT` |
| 첫 랭킹 배치 전 | `rankingDate=null`, `calculatedAt=null`, `items: []` | 없음 |
| 기준일 이후 폐업한 가게 | 목록에 그대로 두고 `store.status=CLOSED`로 내려 보낸다. 다음 배치에서 빠진다 | 없음 |
| 오늘 배치가 실패함 | 직전 기준일 결과를 보여 준다(`rankingDate`가 어제) | 없음 |

## 데이터 및 상태 처리
- 조회 전용. 상태를 바꾸지 않는다.
- 읽기: `ranking`(REALTIME), `store`, `store_score`, `review_photo`(대표 사진), `bite100_award`, `store_award`, `batch_job_history`, `region`, `category`
- 대표 사진은 VISIBLE 리뷰에 연결된 가장 최근 사진이다(공통 문서 2.3 `thumbnailUrl`).

## 권한 및 UI 처리
- 비회원·회원 모두 같은 결과를 본다. 로그인 여부로 응답이 달라지지 않는다.
- 화면: 순위 숫자, 변동 표시(양수 ▲n, 음수 ▼n, 0은 "-", NEW), 가게 카드. 상단에 "{기준일} 기준, 매일 새벽 갱신"을 표시한다.
- 지역 탭은 공통 지역 목록([API-COMMON-002](../../apis/common/API-COMMON-002.md)), 카테고리 탭은 공통 카테고리 목록([API-COMMON-001](../../apis/common/API-COMMON-001.md))을 쓴다.

## 연관 기능
- 선행: [FUNC-RANKING-002](FUNC-RANKING-002.md) 랭킹 산출
- 연계: [FUNC-RANKING-004](FUNC-RANKING-004.md) 랭킹 배지, [FUNC-AWARD-003](../award/FUNC-AWARD-003.md)
- 후행: 가게 상세 [FUNC-STORE-008](../store/FUNC-STORE-008.md)
- 결합 API: [API-RANKING-001](../../apis/ranking/API-RANKING-001.md) (`GET /api/rankings`)
- 결합 계약: 응답 `items[].store`는 storeCard 구조를 그대로 쓴다. 가게 상세로 넘길 때 `storeId`를 그대로 넘긴다.
- 다른 기능의 책임:
  - 순위 계산·저장은 [FUNC-RANKING-002](FUNC-RANKING-002.md), 배지 구성은 [FUNC-RANKING-004](FUNC-RANKING-004.md)와 AWARD 도메인의 책임이다.
  - 지역·카테고리 선택지 제공은 COMMON 도메인의 책임이다.

## 수용 기준
- AC-RANKING-003-01: 조건별로 가장 최근 기준일의 순위가 1위부터 `limit`개까지 순서대로 반환된다.
- AC-RANKING-003-02: 어제 3위였던 가게가 오늘 1위면 `rankChange=2`, 어제 목록에 없던 가게는 `isNew=true`, `rankChange=null`이다.
- AC-RANKING-003-03: 결과가 없는 조합은 `items: []`로 성공 응답한다.
- AC-RANKING-003-04: `limit=50`이나 없는 지역 ID는 `INVALID_INPUT`이다.
- AC-RANKING-003-05: 비회원과 회원의 응답이 같다.
- AC-RANKING-003-06: 오늘 배치가 실패하면 어제 기준일 결과가 반환된다.
- AC-RANKING-003-07: 동네 랭킹은 그 시군구·동네의 후보만 평점 순으로 주고 `rankChange=null`, `isNew=false`다.
- AC-RANKING-003-08: 동네 목록은 후보가 있는 동네만 가게 많은 순으로 준다.
- AC-RANKING-003-09: 대상 4개 시도 밖의 `areaName` 조회는 `INVALID_INPUT`이다.

## 제외 범위
- 과거 기준일 지정 조회
- 내 리뷰 여부 표시(MVP 제외, [FUNC-RANKING-005](FUNC-RANKING-005.md))
- 랭킹 공유·저장

## 비고
- Top100은 페이지로 나누지 않고 한 번에 준다(최대 100개).
- 가게 점수는 `store_score` 값을 보여 준다. 같은 배치 실행에서 ranking 스냅샷과 함께 계산되므로 순위와 어긋나지 않는다.
- 내가 리뷰한 가게 표시([FUNC-RANKING-005](FUNC-RANKING-005.md))는 MVP 제외라 넣지 않는다.
