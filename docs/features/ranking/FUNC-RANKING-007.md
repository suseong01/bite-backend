# FUNC-RANKING-007 가게 가중 평점 계산

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 배치·예약 처리, 반영 리뷰 5건 미만 가게는 실시간 갱신 |
| 실행 주체 | System |
| 기능 목적 | 하루 한 번 가게마다 리뷰의 보정 별점과 반영 가중치(`review_weight`)로 베이지안 가중 평점을 계산해 `store_score.weighted_score`에 저장한다. 반영 리뷰가 5건 이상인 가게는 리뷰가 적을수록 전체 평균 쪽으로 당겨져 리뷰 몇 개로 점수가 튀지 않고, 분야 전문가·영향력 있는 리뷰어의 리뷰가 더 크게 반영되고, 별점 5점만 주는 계정이나 단기간에 몰린 이벤트성 리뷰는 가중치가 낮아져 영향이 줄어든다. 반영 리뷰가 5건 미만인 가게는 가중하지 않고 손님이 준 별점의 평균을 그대로 점수로 저장한다(1건 4.5점이면 4.5). 이 단순 평균은 배치를 기다리지 않고 리뷰를 쓰거나 고치거나 지울 때 바로 갱신한다. 가게의 단순 평균·별점 분포는 따로 저장하지 않는다. |

## 실행 조건
- 시작 조건: 일일 배치 4단계(가게 평점). 리뷰어 가중치·리뷰 반영도(2·3단계)가 성공한 뒤 실행한다. 관리자 수동 실행([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md), job_name=STORE_SCORE)도 같다.
- 업무 입력: `review_weight`(adjusted_rating, weight), 반영 리뷰, 전체 평균 `μg`(이번 실행에서 다시 계산), 설정값 `bite-backend.score.prior-weight`(`C`, 사전 가중치), `bite-backend.score.min-weighted-review-count`(기본 5)
- 선행 조건: 같은 날 2·3단계가 SUCCESS다. 같은 작업이 RUNNING이 아니다.
- 종료 조건: 반영 리뷰가 있는 모든 가게의 `store_score`가 이번 `calculated_at`으로 갱신되고, 반영 리뷰가 없어진 가게의 행이 정리되고, 랭킹 작업(5단계)으로 넘어간다.

## 기본 처리 흐름
1. 배치 이력에 STORE_SCORE RUNNING을 기록한다.
2. 반영 리뷰(`VISIBLE`, 작성자 `ACTIVE`)에 `review_weight`를 LEFT JOIN해 가게별로 묶는다.
3. 가게마다 계산한다.
   - `review_count` = 반영 리뷰 수(숨김(HIDDEN)·탈퇴 회원 리뷰 제외), `reviewer_count` = 서로 다른 작성자 수
   - `weight_sum = Σ weight`
   - `review_count`가 `bite-backend.score.min-weighted-review-count`(기본 5) 이상이면 `weighted_score = (C × μg + Σ(weight × adjusted_rating)) / (C + weight_sum)`
   - 5건 미만이면 `weighted_score = AVG(review.rating)`(사용자가 준 원래 별점의 산술 평균, 보정·가중 없음)
4. 가게의 단순 평균·별점 분포는 계산하지 않는다(단순 평균은 MY 화면의 내 별점에만 쓴다).
5. `store_score`에 UPSERT한다(소수 3자리, `calculated_at` = 이번 실행 시각).
6. 이번 실행에서 갱신되지 않은 `store_score` 행을 지운다(반영 리뷰가 모두 사라진 가게).
7. 배치 이력을 SUCCESS로 바꾸고 랭킹 작업([FUNC-RANKING-001](FUNC-RANKING-001.md)·[FUNC-RANKING-002](FUNC-RANKING-002.md))을 이어서 시작한다.

### 실시간 갱신 (반영 리뷰 5건 미만)
1. 리뷰 작성·수정·삭제 트랜잭션에서 먼저 가게 행을 잠가 같은 가게의 동시 요청을 순서대로 처리한다.
2. 저장이 끝나면 그 가게의 반영 리뷰를 다시 집계한다.
   - 0건: `store_score` 행을 지운다.
   - 1건 이상, `min-weighted-review-count` 미만: `AVG(review.rating)`과 리뷰 수를 UPSERT한다(`calculated_at` = 갱신 시각).
   - 그 이상: 바꾸지 않는다. 가중 평점과 리뷰 수는 다음 배치에서 바뀐다.
3. 랭킹은 바꾸지 않는다(다음 배치).

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 반영 리뷰가 없는 가게 | 행을 만들지 않는다. 조회 시 `weightedScore=null`, `reviewCount=0` | 없음 |
| 반영 리뷰가 모두 사라짐 | 삭제면 바로, 숨김·탈퇴면 6단계에서 행이 지워져 위와 같아진다 | 없음 |
| `review_weight` 행이 없는 반영 리뷰(배치 사이에 새로 쓴 리뷰) | 건수와 단순 평균에는 들어가고 가중 합에서는 빠진다. 가중치는 다음 2·3단계 실행에서 생긴다 | 없음 |
| 폐업 가게 | 계산은 계속한다(상세에서 기존 평점을 보여 줌). 랭킹 후보에서만 빠진다 | 없음 |
| 앞 단계 실패 | 시작하지 않는다. 어제 `store_score`가 그대로 남는다 | 없음 |
| 처리 중 예외 | 롤백, FAILED 기록, 랭킹 단계는 실행하지 않는다 | 없음(배치 이력 기록) |
| 이미 RUNNING | 시작하지 않는다 | `BATCH_RUNNING`(관리자 API에서만) |

## 데이터 및 상태 처리
- 쓰기: `store_score`(PK store_id): weighted_score, review_count, reviewer_count, weight_sum, calculated_at. `batch_job_history`.
- 읽기: `review`, `review_weight`, `member`(status)
- 원본 리뷰와 계산 결과를 분리한다. 원본은 바꾸지 않는다.
- `store_score_history`(일별 추이)는 확장 테이블이라 MVP에서는 쓰지 않는다.

## 권한 및 UI 처리
- 사용자 화면 없음.
- 결과 노출: storeCard `weightedScore`·`reviewCount`, 가게 상세 `score`([FUNC-RANKING-009](FUNC-RANKING-009.md)), 목록 정렬 `sort=weightedScore,desc`.

## 연관 기능
- 선행: [FUNC-RANKING-006](FUNC-RANKING-006.md) 리뷰어 가중치 산정
- 후행: [FUNC-RANKING-001](FUNC-RANKING-001.md) 랭킹 후보 선정, [FUNC-RANKING-009](FUNC-RANKING-009.md) 평점 조회·갱신 시각
- 수동 실행: [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)
- 결합 계약: 조회 측은 `store_score`를 `LEFT JOIN`한다. 행이 없으면 `weightedScore=null`, `reviewCount=0`, `calculatedAt=null`.
- 다른 기능의 책임:
  - 보정 별점·가중치 계산은 [FUNC-RANKING-006](FUNC-RANKING-006.md)의 책임이다.
  - 반영 리뷰를 세는 규칙(숨김·탈퇴 제외)은 이 기능의 책임이다.

## 수용 기준
- AC-RANKING-007-01: 반영 리뷰가 5건 이상이고 모두 별점 5.0인 가게의 가중 평점은 5.0보다 전체 평균 쪽에 있다.
- AC-RANKING-007-02: 같은 별점이라도 가중치가 큰 리뷰가 가게 점수에 더 크게 반영된다.
- AC-RANKING-007-03: HIDDEN 리뷰와 탈퇴 회원 리뷰는 계산에서 빠진다.
- AC-RANKING-007-04: 계산 후에도 `review` 원본 행은 바뀌지 않는다.
- AC-RANKING-007-05: 반영 리뷰가 모두 사라진 가게는(삭제면 바로, 숨김·탈퇴면 다음 배치 후) `weightedScore=null`, `reviewCount=0`으로 조회된다.
- AC-RANKING-007-06: 이 단계가 실패하면 어제 점수가 유지되고 랭킹 단계는 실행되지 않는다.
- AC-RANKING-007-07: 일반 리뷰 10건(별점 4.0, 가중치 1.0, 전체 평균 3.8 고정, `C=5`)인 가게에 3일 안에 신규 계정(작성 리뷰 1건)의 5.0 리뷰 20건이 들어오면, 가중 평점 상승폭(약 +0.12)은 보정 없는 별점 평균의 상승폭(+0.67)의 25% 이하다.
- AC-RANKING-007-08: 반영 리뷰 1건(별점 4.5)인 가게의 `weighted_score`는 4.5다.
- AC-RANKING-007-09: 반영 리뷰 4건인 가게의 `weighted_score`는 원래 별점의 평균이고, 5건째 리뷰가 반영되면 다음 배치부터 베이지안 가중 평점으로 바뀐다.
- AC-RANKING-007-10: `store_score`에 가게 단순 평균과 가게 별점 분포는 저장되지 않는다.
- AC-RANKING-007-11: 반영 리뷰가 5건 미만인 가게에 리뷰를 쓰거나 고치거나 지우면 배치 없이 `weighted_score`와 `review_count`가 바로 바뀐다.
- AC-RANKING-007-12: 작성·수정·삭제 후 반영 리뷰가 5건 이상이면 `store_score`는 다음 배치 전까지 그대로다.

## 제외 범위
- 반영 리뷰 5건 이상 가게의 즉시 반영
- 일별 점수 추이 저장·그래프(store_score_history, 확장)

## 비고
- 베이지안 평균: 사전값은 전체 평균 `μg`, 사전 가중치 `C`는 설정값 `bite-backend.score.prior-weight`(시작값 5, 평범한 리뷰 5건 분량).
- 입력 가중치 `weight`에는 변별력·합의 일치·팔로워·몰림 감쇠가 이미 반영되어 있다(FUNC-RANKING-006). 이 단계는 식을 그대로 쓴다.
- 결과는 UPSERT 후 오래된 행 정리 방식으로 바꾼다(조회 중 빈 화면 방지).
- 정밀도: 저장 3자리, 화면 1자리 반올림. 랭킹 동점은 리뷰 수로 가른다.
- 5건 이상은 즉시성 대신 일관성: 리뷰를 써도 점수는 다음 배치 후 바뀐다. 화면에 갱신 시각을 보여 준다.
- 상수 `C`의 시작값은 5이고 시드 데이터 분포로 조정한다.
- 반영 리뷰 5건 미만 가게는 가중하지 않은 평균이 점수가 되므로, 평점순 정렬(`weighted_score`)에서 위쪽에 올 수 있다. 목록의 최소 리뷰 수 필터([FUNC-STORE-004](../store/FUNC-STORE-004.md))로 거른다.
- 기준 건수 5는 설정값(`bite-backend.score.min-weighted-review-count`)이며 시드 데이터를 보고 조정한다. 가중 평점에 쓰는 계수의 키 이름은 [FUNC-RANKING-006](FUNC-RANKING-006.md)의 "설정 키" 절에 모아 둔다.
