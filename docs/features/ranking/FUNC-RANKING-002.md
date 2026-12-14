# FUNC-RANKING-002 랭킹 산출

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System |
| 기능 목적 | 하루 한 번, 지역 × 카테고리 조합마다 실시간 랭킹 Top100(REALTIME)을 계산해 `ranking`에 기준일별로 저장한다. 같은 단계에서 현재 트렌드 Top10(TREND)과 트렌드 키워드(`trend_keyword`)도 계산한다. 조회 API는 저장된 결과만 읽으므로 요청 시점 계산 없이 PK 범위 스캔 한 번으로 응답한다. |

## 실행 조건
- 시작 조건: 일일 배치 5단계(랭킹). 가게 평점(4단계)이 성공한 뒤 이어서 실행한다. 관리자 수동 실행([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md), job_name=RANKING)도 같은 흐름이다.
- 업무 입력: 후보 목록([FUNC-RANKING-001](FUNC-RANKING-001.md)), `region` 계층, `category`(BASE·SPECIALTY), 최근 7일 `review`·`review_menu`·`theme_store`
- 선행 조건: `batch_job_history`에 RANKING 작업이 RUNNING으로 없다(있으면 시작하지 않음).
- 종료 조건: 기준일(실행일, KST)의 REALTIME·TREND 행과 트렌드 키워드가 모두 저장되고, 7일 지난 행이 정리되고, 배치 이력이 SUCCESS가 된다.

## 기본 처리 흐름
**3-1. 준비**
1. `batch_job_history`에 (job_name=RANKING, status=RUNNING)을 기록한다.
2. 기준일 `D` = 실행일(KST)로 정한다. 같은 날 다시 실행하면 먼저 `ranking_date = D`인 REALTIME·TREND 행과 `trend_date = D`인 키워드 행을 지운다(재실행해도 결과가 겹치지 않음).

**3-2. 실시간 랭킹(REALTIME)**
1. 지역 범위를 만든다: 전국(id=1)은 모든 후보, 시도는 `store.region_id`가 그 시도이거나 그 시도의 하위 구인 후보, 서울 구는 `store.region_id`가 그 구인 후보.
2. 카테고리 범위를 만든다: `0`(전체)은 모든 후보, BASE는 `store.category_id`가 같은 후보, SPECIALTY는 `store.specialty_category_id`가 같은 후보.
3. 각 (지역, 카테고리) 조합에서 후보를 `weighted_score DESC`, `review_count DESC`, `store_id DESC`로 정렬한다.
4. 상위 100개에 `rank_no` 1~100을 매기고 `ranking(REALTIME, D, region_id, category_id, rank_no, store_id, weighted_score, review_count)`로 넣는다.

**3-3. 트렌드(TREND)**
1. 집계 기간 = `D-7일 00:00` 이상 `D 00:00` 미만(KST).
2. 기간 안에 작성된 반영 리뷰(`status=VISIBLE`, 작성자 `ACTIVE`)를 영업 중(휴업 포함) 가게별로 센다.
3. 3-2와 같은 지역 범위별로 새 리뷰 수 `DESC`, `store_score.weighted_score DESC`(없으면 맨 뒤), `store_id DESC`로 정렬한다.
4. 상위 10개를 `ranking(TREND, D, region_id, category_id=0, rank_no, store_id, weighted_score, review_count=새 리뷰 수)`로 넣는다.

**3-4. 트렌드 키워드(배치 5-1)**
1. 같은 기간·지역 범위의 반영 리뷰에서 `review_menu.menu_name`을 공백 제거·영문 소문자화로 정규화해 메뉴별 리뷰 수를 센다(MENU).
2. 같은 리뷰 중 가게가 활성 테마(`theme.is_active=1`)의 `theme_store`에 속하면 테마별 리뷰 수를 센다(THEME).
3. 리뷰 수 3 이상만 후보로 하고, 두 유형을 합쳐 리뷰 수 `DESC`, 같으면 THEME 먼저, 같으면 문구 오름차순으로 상위 10개를 `trend_keyword(D, region_id, rank_no, keyword_type, keyword, theme_id, review_count)`로 넣는다. MENU 문구는 정규화 전 표기 중 가장 많이 쓰인 것을 쓴다.

**3-5. 마무리**
1. `ranking_date < D-7일`인 ranking 행과 `trend_date < D-7일`인 trend_keyword 행을 지운다(7일치 보관).
2. 배치 이력을 SUCCESS로 바꾸고 `finished_at`, `processed_cnt`(넣은 행 수)를 기록한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 이미 RANKING이 RUNNING | 이번 실행을 시작하지 않는다(스케줄러는 건너뜀, 관리자 실행은 [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)가 거절) | `BATCH_RUNNING`(관리자 API에서만) |
| 조합에 후보가 없음 | 그 조합은 행을 넣지 않는다. 조회는 빈 목록 | 없음 |
| 후보가 100개 미만 | 있는 만큼만 넣는다 | 없음 |
| 기간 안 새 리뷰가 없는 지역 | TREND 행·키워드 행을 넣지 않는다 | 없음 |
| 처리 중 예외 | 기준일 `D`의 ranking·trend_keyword 행을 지우고 배치 이력을 FAILED(`message`에 원인)로 바꾼다. 조회는 직전 기준일을 계속 쓴다 | 없음(배치 이력 기록) |
| 앞 단계(store_score) 실패 | 이 작업을 시작하지 않는다 | 없음 |

## 데이터 및 상태 처리
- 쓰기: `ranking` (PK `ranking_type, ranking_date, region_id, category_id, rank_no`), `trend_keyword` (PK `trend_date, region_id, rank_no`), `batch_job_history`
- 읽기: `store`, `store_score`, `region`, `category`, `review`, `member`(status), `review_menu`, `theme`, `theme_store`
- `category_id=0`은 "전체"이며 FK가 없다. `region_id=1`은 전국이다.
- 원본 테이블(review, store 등)은 바꾸지 않는다.
- 규모: 지역 약 43 × 카테고리 약 22 × 100행 ≈ 하루 10만 행, 7일치만 보관.

## 권한 및 UI 처리
- 사용자 화면 없음. 스케줄러 또는 관리자 수동 실행만 시작할 수 있다.
- 결과는 랭킹 조회([FUNC-RANKING-003](FUNC-RANKING-003.md)), 랭킹 배지([FUNC-RANKING-004](FUNC-RANKING-004.md)), 트렌드 조회([FUNC-RANKING-010](FUNC-RANKING-010.md))가 읽는다.

## 연관 기능
- 선행: [FUNC-RANKING-001](FUNC-RANKING-001.md) 랭킹 후보 선정, [FUNC-RANKING-007](FUNC-RANKING-007.md) 가게 가중 평점 계산
- 후행: [FUNC-RANKING-003](FUNC-RANKING-003.md) 랭킹 조회, [FUNC-RANKING-004](FUNC-RANKING-004.md) 랭킹 배지, [FUNC-RANKING-010](FUNC-RANKING-010.md) 현재 트렌드 Top10
- 수동 실행: [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)
- 결합 계약:
  - 조회 측은 `ranking_type`별 `MAX(ranking_date)`를 기준일로 쓴다. 이 기능은 기준일 데이터를 모두 넣은 뒤에만 SUCCESS로 끝내고, 실패 시 그 기준일 행을 남기지 않는다.
  - 배치 이력 `job_name`은 `RANKING`이다. 키워드 계산(5-1)은 같은 작업 안에서 수행한다.
- 다른 기능의 책임:
  - 후보 선정은 [FUNC-RANKING-001](FUNC-RANKING-001.md), 가중 평점 계산은 [FUNC-RANKING-007](FUNC-RANKING-007.md)의 책임이다.
  - 미연결 사진 정리(배치 5-0)는 REVIEW 도메인의 책임이며 이 작업과 별개다.
  - 중복 실행 거절 응답(`BATCH_RUNNING`)은 [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)의 책임이다.

## 수용 기준
- AC-RANKING-002-01: 배치 후 (지역, 카테고리) 조합마다 최대 100개의 REALTIME 행이 기준일로 저장된다.
- AC-RANKING-002-02: 서울특별시 랭킹에는 서울 각 구의 후보가 합산되어 들어간다.
- AC-RANKING-002-03: 가중 평점이 같으면 리뷰 수가 많은 가게가, 그것도 같으면 가게 ID가 큰 가게가 앞선다.
- AC-RANKING-002-04: 지역별 TREND 행은 최대 10개이며 `review_count`에 최근 7일 새 리뷰 수가 들어간다.
- AC-RANKING-002-05: 키워드는 리뷰 수 3 이상만 저장되고 THEME 키워드에는 `theme_id`가 있다.
- AC-RANKING-002-06: 같은 날 두 번 실행해도 기준일 행이 중복되지 않는다.
- AC-RANKING-002-07: 처리 중 실패하면 기준일 행이 남지 않고 조회는 직전 기준일을 보여 준다.
- AC-RANKING-002-08: 7일보다 오래된 ranking·trend_keyword 행이 삭제된다.

## 제외 범위
- 요청 시점(실시간) 순위 계산
- 7일보다 오래된 과거 랭킹 조회
- 트렌드의 카테고리별 분리, 기간 선택

## 비고
- 상위 지역 랭킹은 하위 지역을 합산한다(서울특별시 = 서울 25개 구의 가게, 전국 = 전체).
- 동점 처리: 가중 평점(소수 3자리 저장) → 반영 리뷰 수 → 가게 ID 내림차순. 소수 3자리로 저장해 동점 자체를 줄인다.
- 순위 변동(▲·NEW)은 저장하지 않고 조회 시 직전 기준일 행과 비교한다.
- 결과는 기준일 단위로 새로 넣고, 실패 시 그 기준일만 지운다. "전체 삭제 후 삽입" 때문에 조회 중 빈 화면이 생기는 일을 막는다.
- 트렌드는 키워드가 아니라 가게 기준 순위가 본체이고, 키워드 칩은 `trend_keyword`로 따로 저장한다(ERD 12/06 결정).
- 키워드 정규화 규칙(공백 제거·소문자화) 외 동의어 묶기(예: "돈코츠라멘"과 "톤코츠라멘")는 하지 않는다. 품질이 부족하면 사전 테이블을 둘지 팀 확인이 필요하다.
