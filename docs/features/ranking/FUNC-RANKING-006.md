# FUNC-RANKING-006 리뷰어 가중치 산정

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System |
| 기능 목적 | 하루 한 번 리뷰어마다 별점 성향(후하게·짜게 주는 정도), 별점 변별력, 다른 사람과의 합의 일치도, 팔로워 보정, 분야(기본 카테고리)별 전문도를 계산하고, 같은 가게에 단기간 몰린 고득점 신규 리뷰는 감쇠해서 저장한다. 이를 리뷰 한 건 한 건의 보정 별점과 반영 가중치(`review_weight`)로 바꾼다. 비정상적으로 높은 별점만 주는 계정과 리뷰 이벤트의 영향을 줄이는 것이 목적이다. 같은 단계에서 리뷰어의 평균·별점 분포와 MY 화면의 BITE 평균도 함께 계산한다. 결과는 가게 가중 평점([FUNC-RANKING-007](FUNC-RANKING-007.md))의 입력이다. |

## 실행 조건
- 시작 조건: 일일 배치 2단계(리뷰어 가중치·통계)와 3단계(리뷰 반영도). 가게 동기화(1단계) 뒤에 실행한다. 관리자 수동 실행([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md), job_name=REVIEWER_WEIGHT)도 같다.
- 업무 입력: 반영 리뷰(`review.status=VISIBLE`, 작성자 `member.status=ACTIVE`), `store.category_id`, `member_follow`, 리뷰 작성 시각(`review.created_at`), 설정 계수(아래 "설정 키" 절의 `bite-backend.score.*`: `k`(리뷰 수 보정 강도), 변별력·합의 일치·팔로워 보정·몰림 감쇠 계수, 경험(전문도) 곡선 계수, 가게 임시 평균의 사전 가중치 `C`(FUNC-RANKING-007과 같은 설정), 가중치 상한 4.0)
- 선행 조건: 같은 작업이 RUNNING이 아니다.
- 종료 조건: `reviewer_stat`, `reviewer_expertise`, `review_weight`가 오늘 `calculated_at`으로 갱신되고 오래된 행이 정리된다.

## 기본 처리 흐름
**3-1. 전체 평균**
1. 모든 반영 리뷰의 별점 평균 `μg`와 표준편차 `σg`를 구한다.

**3-2. 리뷰어 통계(reviewer_stat)**
1. 반영 리뷰가 1건 이상인 회원마다 리뷰 수 `n`, 평균 `avg`를 구한다.
2. 리뷰 수 보정 평균 `shrunk_avg = (n × avg + k × μg) / (n + k)`. 리뷰가 적을수록 전체 평균 쪽으로 당겨진다.
3. 전역 성향 `b_global = shrunk_avg − μg` (후하면 +, 짜면 −). 최종 성향 `b_u`는 3-4에서 같은 가게 다른 사람 평균과 비교해 구하고 `bias_offset`에 저장한다.
4. 팔로워 수 `f` = `member_follow`에서 `following_id`가 이 회원이고 팔로워가 ACTIVE이고 반영 리뷰를 1건 이상 쓴 행 수. 리뷰가 없는 계정의 팔로우는 세지 않는다. `follower_factor = 1 + 0.2 × S_f × S_n`, `S_f = min(1, log10(1+f)/2)`, `S_n = n/(n+8)`이다. 리뷰가 적으면 팔로워가 많아도 1.0에 가깝고 리뷰와 팔로워가 모두 많을 때 최대 1.2에 가까워진다.
5. 변별력 `D`: 리뷰어 별점의 표본분산 `var`로 `s² = ((n−1) × var + 2 × σg²) / (n+1)`, `D = clamp(s / σg, 0.2, 1.0)`. `n=1`이거나 `σg=0`(전체 별점이 모두 같음)이면 `D=1.0`이다. 늘 같은 점수만 주는 계정일수록 `D`가 낮다.
6. 별점 통계: 별점 분포 `rating_dist`(0.5점 단위 8구간 `1.0-1.4`~`4.5-5.0`, 5.0은 마지막 구간), 평균 `avg_rating`, `review_count`.
7. `reviewer_stat`에 UPSERT한다(`calculated_at` = 이번 실행 시각).

**3-3. 분야 전문도(reviewer_expertise)**
1. 회원 × 기본 카테고리(`store.category_id`)별 반영 리뷰 수를 센다.
2. `n_eff = 분야별 반영 리뷰 수 × D`로 `weight = 0.5 + 2.5 × (1 − e^(−(n_eff−1)/10))`를 구한다(`n_eff ≤ 1`이면 0.5). 변별력이 낮은 리뷰는 경험으로 덜 센다. 범위는 0.5~3.0이다. 리뷰 수가 많을수록 크다.
3. `reviewer_expertise`에 UPSERT한다.

**3-4. 리뷰 반영도(review_weight)**
1. 몰림 감쇠 `B`: 별점 4.8 이상이고 작성자의 반영 리뷰가 3건 이하인 리뷰를 "고득점 신규 리뷰"라 한다. 같은 가게에서 ±3일 안에 다른 고득점 신규 리뷰가 `m`건이면 `B = 1 / (1 + 0.25 × max(0, m−2))`이고, 그 외는 `B = 1.0`이다.
2. 1바퀴(임시): `w0 = min(4.0, 전문도 weight × B)`로 임시 가중치를 만들고, 리뷰마다 자기 리뷰를 뺀 가게 임시 평균 `μs = (C × μg + Σ(w0 × rating)) / (C + Σ w0)`를 구한다. 자기 리뷰를 뺀 `w0` 합이 2.0 이상인 가게의 리뷰만 비교에 쓴다. 임시 값은 저장하지 않는다.
3. 성향·합의 일치: 비교 가능한 리뷰(몰림 감쇠가 걸린 `B < 1.0` 리뷰는 제외, 개수 `m_u`, `comparable_count`로 저장)의 차이 `e = rating − μs`로 `b_resid = Σe / (m_u+3)`, `λ = m_u / (m_u+3)`, `b_u = λ × b_resid + (1−λ) × b_global`을 구한다(비교 리뷰가 없으면 `b_global`). 비교 리뷰가 5건 이상이면 `A = clamp(√(τ² / v), 0.8, 1.1)`, 아니면 `A = 1.0`이다. `v = (Σ(e − b_resid)² + 3τ²) / (m_u+3)`, `τ²`는 전체 `e²`의 평균이다.
4. 2바퀴(최종): 반영 리뷰마다 `adjusted_rating = rating − b_u`를 계산하고 1.0~5.0으로 자른다(소수 3자리 보존).
5. `weight = min(4.0, 해당 가게 기본 카테고리의 전문도 weight × D × A × follower_factor × B)`.
6. `review_weight`에 UPSERT하고 `reviewer_stat`의 `bias_offset`, `discrimination`, `agreement`, `comparable_count`를 갱신한다.

**3-5. 정리**
1. 이번 실행에서 갱신되지 않은 행(`calculated_at`이 이번 실행보다 이전)을 세 테이블에서 지운다. 리뷰가 모두 없어진 회원, 숨김 처리된 리뷰 등이 여기서 빠진다.
2. MY 화면의 BITE 평균(전체 반영 리뷰 평균 = `μg`)을 캐시에 갱신한다(다음 배치까지 유지).
3. 배치 이력을 SUCCESS로 바꾼다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 반영 리뷰가 0건(서비스 초기) | `μg`를 계산하지 않고 세 테이블을 비운 뒤 성공 처리. BITE 평균 캐시는 `null` | 없음 |
| 탈퇴 회원 | 그 회원의 리뷰는 반영 리뷰가 아니므로 통계·가중치에서 빠지고 3-5에서 행이 지워진다 | 없음 |
| 탈퇴 회원의 팔로우 | 팔로워 수에서 뺀다 | 없음 |
| HIDDEN 리뷰 | 반영하지 않는다(MVP에는 숨김 경로가 없지만 규칙은 둔다) | 없음 |
| 비교 가능한 리뷰가 없거나 5건 미만인 리뷰어 | 성향은 `b_global`, 합의 일치 `A=1.0`으로 계산한다 | 없음 |
| 이미 RUNNING | 시작하지 않는다 | `BATCH_RUNNING`(관리자 API에서만) |
| 처리 중 예외 | 2·3단계의 쓰기(3-2~3-5)를 하나의 트랜잭션으로 묶어 전체 롤백하고 FAILED 기록. 이전 계산 결과가 그대로 남아 화면은 어제 값을 보여 준다. 이후 단계(가게 평점·랭킹)는 실행하지 않는다 | 없음(배치 이력 기록) |

## 데이터 및 상태 처리
- 쓰기: `reviewer_stat`(PK member_id), `reviewer_expertise`(PK member_id, category_id), `review_weight`(PK review_id), `batch_job_history`
- 읽기: `review`, `member`, `store`(category_id), `member_follow`
- 원본 리뷰는 바꾸지 않는다. 리뷰를 사용자가 지우면 `review_weight`는 FK CASCADE로 함께 지워진다.
- 계산값은 소수 3자리(DECIMAL(4,3))로 저장한다.
- 판단 근거를 남기기 위해 `reviewer_stat`에 `discrimination`, `agreement`, `comparable_count`, `review_weight`에 `burst_factor` 컬럼을 추가한다. 1바퀴 임시 값은 어느 테이블에도 남기지 않는다.

## 권한 및 UI 처리
- 사용자 화면 없음.
- 결과 노출: 리뷰 목록의 `weight`(반영도), reviewCard `reviewer.expertCategories`(전문도 높은 분야), MY 화면의 BITE 평균([FUNC-MYP-011](../myp/FUNC-MYP-011.md)).

## 연관 기능
- 후행: [FUNC-RANKING-007](FUNC-RANKING-007.md) 가게 가중 평점 계산, [FUNC-MYP-011](../myp/FUNC-MYP-011.md)
- 연계: [FUNC-FOLLOW-001](../follow/FUNC-FOLLOW-001.md) (팔로워 수 입력)
- 수동 실행: [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)
- 결합 계약:
  - 가게 평점 계산은 `review_weight.adjusted_rating`과 `weight`, 그리고 이번 실행의 `μg`를 쓴다.
  - MY 통계 API는 이 배치가 캐시에 둔 BITE 평균(소수 둘째 자리로 응답)만 쓴다. `reviewer_stat`은 읽지 않는다.
- 다른 기능의 책임:
  - 팔로우 관계 생성·삭제는 FOLLOW 도메인의 책임이다.
  - 리뷰 숨김 처리는 ADMIN 도메인(확장)의 책임이다.

## 설정 키
계수는 코드에 박지 않고 `application.yml`에서 읽는다. 공통 접두사는 `bite-backend.score.`이고 아래 표의 키는 그 뒤에 붙인다(예: `bite-backend.score.burst.decay`). 기본값은 이 문서의 현재 값이다. 값의 모양(로그·지수 곡선 등 공식 형태)은 코드가 정하고 설정은 숫자만 바꾼다.

| 키 | 기본값 | 쓰는 곳 |
| --- | --- | --- |
| `shrinkage-k` | 5 | 리뷰 수 보정 강도 `k`: `shrunk_avg = (n × avg + k × μg) / (n + k)` |
| `prior-weight` | 5 | 사전 가중치 `C`: 가게 임시 평균 `μs`(이 기능)와 가게 가중 평점([FUNC-RANKING-007](FUNC-RANKING-007.md)) 공용 |
| `min-weighted-review-count` | 5 | 반영 리뷰가 이 건수 미만이면 가중하지 않은 별점 평균 (FUNC-RANKING-007) |
| `weight-cap` | 4.0 | 반영 가중치 `weight` 상한 |
| `follower.max-bonus` | 0.2 | 팔로워 보정 최대 가산: `1 + 0.2 × S_f × S_n`의 0.2 |
| `follower.count-scale` | 2 | `S_f = min(1, log10(1+f)/2)`의 분모 2 |
| `follower.review-half-count` | 8 | `S_n = n/(n+8)`의 8 |
| `discrimination.prior-weight` | 2 | 변별력 `s²`에서 전체 분산 `σg²`에 주는 가중 2 |
| `discrimination.min` | 0.2 | 변별력 `D` 하한 |
| `discrimination.max` | 1.0 | 변별력 `D` 상한 |
| `agreement.min` | 0.8 | 합의 일치 `A` 하한 |
| `agreement.max` | 1.1 | 합의 일치 `A` 상한 |
| `agreement.min-comparable-count` | 5 | `A`를 계산하는 데 필요한 비교 리뷰 수(미만이면 `A=1.0`) |
| `bias.prior-weight` | 3 | 성향 `b_resid`, `λ`, `v` 식의 3 |
| `bias.min-reference-weight-sum` | 2.0 | 1바퀴에서 자기 리뷰를 뺀 `w0` 합의 최소값(미만이면 비교에서 제외) |
| `expertise.min-weight` | 0.5 | 전문도 `weight` 하한 |
| `expertise.max-weight` | 3.0 | 전문도 `weight` 상한 |
| `expertise.time-constant` | 10 | 경험 곡선 `e^(−(n_eff−1)/10)`의 10 |
| `burst.min-rating` | 4.8 | 고득점 신규 리뷰의 별점 기준(이상) |
| `burst.max-author-review-count` | 3 | 신규 리뷰로 보는 작성자 반영 리뷰 수(이하) |
| `burst.window-days` | 3 | 같은 가게에서 몰림을 보는 기간(±일) |
| `burst.free-count` | 2 | 감쇠가 시작되기 전 허용 건수: `max(0, m−2)`의 2 |
| `burst.decay` | 0.25 | 몰림 감쇠 계수: `B = 1 / (1 + 0.25 × max(0, m−2))`의 0.25 |

- 랭킹 후보 기준은 접두사가 다르다: `bite-backend.ranking.min-review-count`(10), `bite-backend.ranking.min-reviewer-count`(8) ([FUNC-RANKING-001](FUNC-RANKING-001.md)).
- 키는 kebab-case이고 `application.yml`에서는 `bite-backend.score` 아래 중첩 키로 쓴다.

## 수용 기준
- AC-RANKING-006-01: 리뷰 1건뿐인 회원의 `shrunk_avg`는 그 별점보다 전체 평균 쪽에 가깝다.
- AC-RANKING-006-02: `follower_factor`는 1.0 이상 1.2 이하, `A`는 0.8 이상 1.1 이하, `D`는 0.2 이상 1.0 이하, 전문도 `weight`는 0.5 이상 3.0 이하다.
- AC-RANKING-006-03: 모든 `review_weight.weight`는 4.0 이하이고 `adjusted_rating`은 1.0~5.0이다.
- AC-RANKING-006-04: 탈퇴 회원의 리뷰·팔로우는 다음 배치 후 계산에서 빠진다.
- AC-RANKING-006-05: `rating_dist` 8구간 합이 `review_count`와 같다.
- AC-RANKING-006-06: 처리 중 실패하면 이전 계산 결과가 유지되고 가게 평점·랭킹 단계는 실행되지 않는다.
- AC-RANKING-006-07: 별점 5.0만 20건 쓴 리뷰어의 `D`는 0.31 이하이고, 같은 경험의 일반 리뷰어보다 가중치가 낮다.
- AC-RANKING-006-08: 같은 가게에 3일 안에 고득점 신규 리뷰 20건이 들어와도 그 리뷰들의 가중치 합은 약 4건 분량을 넘지 않는다.
- AC-RANKING-006-09: 리뷰 0건 계정의 팔로우는 팔로워 수에 세지 않고, 리뷰가 적은 리뷰어는 팔로워가 많아도 `follower_factor`가 1.0에 가깝다.
- AC-RANKING-006-10: 비교 가능한 리뷰가 5건 미만인 리뷰어는 `A=1.0`이다.
- AC-RANKING-006-11: 1바퀴 임시 값은 어느 테이블에도 남지 않는다.

## 제외 범위
- 리뷰 작성 즉시 가중치 갱신
- 특화 카테고리 단위 전문도
- 리뷰 공감 수 반영(공감은 확장)
- 이벤트 의심 가게 관리자 알림, 리뷰 작성 시 "이벤트·협찬 참여" 체크 항목, 리뷰 시점에 따른 가중치 감쇠(확장 후보)

## 비고
- 전문도는 기본 카테고리 단위로 계산한다(특화 카테고리 전문도는 확장).
- 계수는 DB가 아니라 설정 파일(`application.yml`)에 두고, 키 이름과 기본값은 위 "설정 키" 절을 따른다.
- 반영 가중치 상한 4.0, 팔로워 보정 1.0~1.2, 전문도 0.5~3.0, 변별력 0.2~1.0, 합의 일치 0.8~1.1.
- 현재 계수의 가중치 최댓값은 3.0 × 1.0 × 1.1 × 1.2 × 1.0 = 3.96이라 상한 4.0은 계수를 조정할 때 작동하는 안전장치다.
- 보정 별점은 1.0~5.0 범위를 벗어나지 않게 자른다.
- 별점 5.0만 주는 계정은 변별력 D로, 단기간에 몰린 고득점 신규 리뷰는 몰림 감쇠 B로 가중치를 낮춘다. 한 가게에 몰린 신규 리뷰의 가중치 합은 약 4건 분량에서 멈춘다.
- 성향은 전체 평균 대비와 같은 가게 다른 사람 평균 대비를 섞어 구한다. 이를 위해 한 배치 안에서 임시(1바퀴)와 최종(2바퀴)으로 두 번 계산한다.
- 몰림 감쇠가 걸린 리뷰(`B < 1.0`)는 성향(`b_resid`, `m_u`)과 합의 일치(`A`) 계산에서 모두 제외한다. 몰린 리뷰끼리 서로 비교되어 성향이 0으로 희석되고 합의가 높게 나오는 것을 막기 위해서다.
- 팔로워 보정은 작성 리뷰가 1건 이상인 팔로워만 세고, 리뷰 수가 적으면 거의 반영하지 않는다(1.0~1.2).
- 합의 일치도 A는 0.8~1.1로 약하게 쓴다.
- MY 화면의 BITE 평균은 이 배치에서 하루 한 번 갱신한다. 내 평균·별점 분포는 배치 값을 쓰지 않고 조회할 때 `review`에서 계산한다([FUNC-MYP-011](../myp/FUNC-MYP-011.md)).
- 설정 키의 기본값은 시작값이다. 실제 값은 시드 데이터로 분포를 보고 조정하며, 코드가 아니라 `application.yml`에서 바꾼다.
- 합의 일치도 A의 효과는 가상 데이터 시뮬레이션에서 작았다. 시드 데이터로 다시 확인하고 효과가 작으면 범위를 줄이거나 뺀다.
