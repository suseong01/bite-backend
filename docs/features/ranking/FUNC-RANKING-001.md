# FUNC-RANKING-001 랭킹 후보 선정

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System |
| 기능 목적 | 랭킹 산출([FUNC-RANKING-002](FUNC-RANKING-002.md)) 직전에, 순위를 매길 만큼 리뷰가 쌓인 영업 중(휴업 포함) 가게만 후보로 고른다. 리뷰가 몇 개뿐인 가게가 높은 점수 몇 개로 상위에 오르는 것을 막는 것이 목적이다. 후보에서 빠져도 가게의 평점(가중 평점·단순 평균)은 그대로 계산·표시되며, 랭킹과 랭킹 배지에만 나오지 않는다. |

## 실행 조건
- 시작 조건: 일일 배치의 5단계(랭킹) 시작 시. 관리자 수동 실행([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md))으로 RANKING 작업을 돌릴 때도 같다.
- 업무 입력: `store.status`, `store_score.review_count`, `store_score.reviewer_count`, 설정값 `bite.ranking.min-review-count`(기본 10), `bite.ranking.min-reviewer-count`(기본 8)
- 선행 조건: 같은 실행에서 가게 평점 계산([FUNC-RANKING-007](FUNC-RANKING-007.md)·[FUNC-RANKING-008](FUNC-RANKING-008.md))이 성공해 `store_score`가 오늘 값으로 갱신되어 있다.
- 종료 조건: 후보 가게 집합이 메모리(또는 임시 결과)로 확정되어 랭킹 산출에 넘어간다.

## 기본 처리 흐름
1. `store`와 `store_score`를 `store_id`로 조인한다.
2. `store.status IN ('OPEN','SUSPENDED')`인 가게만 남긴다(휴업 가게는 후보에 남고 폐업 가게만 뺀다).
3. `store_score.weighted_score IS NOT NULL`이고 `review_count >= min-review-count`, `reviewer_count >= min-reviewer-count`인 가게만 남긴다.
4. 남은 가게의 `store_id`, `category_id`, `specialty_category_id`, `region_id`, `weighted_score`, `review_count`를 후보 목록으로 랭킹 산출에 넘긴다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 기준 미달 가게 | 후보에서 뺀다. 평점은 계속 표시된다 | 없음 |
| 폐업(`CLOSED`) 가게 | 기준을 넘어도 후보에서 뺀다 | 없음 |
| `store_score` 행이 없는 가게(반영 리뷰 0건) | 조인에서 빠진다 | 없음 |
| 후보가 하나도 없음 | 빈 목록을 넘긴다. 랭킹 산출은 행을 넣지 않고 성공으로 끝난다 | 없음 |
| `store_score` 계산 단계가 실패함 | 이 단계는 시작하지 않는다. 배치 순서상 랭킹 작업 전체를 건너뛰고 FAILED로 남는다 | 없음(배치 이력 기록) |

## 데이터 및 상태 처리
- 읽기: `store`(status, category_id, specialty_category_id, region_id), `store_score`(weighted_score, review_count, reviewer_count)
- 쓰기: 없음. 후보 여부는 테이블에 저장하지 않고 랭킹 산출의 입력으로만 쓴다.
- `store_score.review_count`는 이미 숨김(HIDDEN) 리뷰와 탈퇴 회원 리뷰를 뺀 반영 리뷰 수다([FUNC-RANKING-008](FUNC-RANKING-008.md)). 이 단계에서 다시 세지 않는다.

## 권한 및 UI 처리
- 사용자 화면 없음. 시스템 배치만 실행한다.
- 후보에서 빠진 가게는 랭킹 목록(S01·S05)과 storeCard의 `badges.ranking`에 나오지 않는다. 가게 상세·목록의 평점 표시는 영향을 받지 않는다.

## 연관 기능
- 선행: [FUNC-RANKING-007](FUNC-RANKING-007.md) 가게 가중 평점 계산, [FUNC-RANKING-008](FUNC-RANKING-008.md) 단순 평균·별점 분포 계산
- 후행: [FUNC-RANKING-002](FUNC-RANKING-002.md) 랭킹 산출
- 결합 계약: 랭킹 산출에 넘기는 후보 항목: `storeId`, `categoryId`, `specialtyCategoryId`, `regionId`, `weightedScore`(소수 3자리), `reviewCount`.
- 다른 기능의 책임:
  - 반영 리뷰를 세는 규칙(숨김·탈퇴 제외)은 [FUNC-RANKING-008](FUNC-RANKING-008.md)의 책임이다.
  - 순위 정렬과 저장은 [FUNC-RANKING-002](FUNC-RANKING-002.md)의 책임이다.
  - 폐업 여부 갱신은 가게 동기화 배치(STORE)의 책임이다.

## 수용 기준
- AC-RANKING-001-01: `status`가 `OPEN` 또는 `SUSPENDED`이고 반영 리뷰 10개·리뷰어 8명 이상인 가게만 후보가 된다.
- AC-RANKING-001-02: 기준을 넘어도 폐업 가게는 후보가 되지 않는다.
- AC-RANKING-001-03: 리뷰 9개인 가게는 후보가 아니지만 가게 상세·목록에는 가중 평점이 표시된다.
- AC-RANKING-001-04: 설정값을 바꾸면 다음 배치부터 바뀐 기준이 적용된다.
- AC-RANKING-001-05: 후보가 0개여도 배치가 실패하지 않는다.

## 제외 범위
- 관리자의 수동 후보 지정·제외
- 가게별 예외 기준(신규 가게 가산 등)

## 비고
- 기준값은 코드 상수가 아니라 설정값으로 둔다(DB 변경 없이 조정).
- 후보 기준은 랭킹에만 적용하고 평점 표시에는 적용하지 않는다. storeCard의 `weightedScore`는 리뷰가 1건 이상이면 값이 있다(공통 문서 2.3).
- 1인 1가게 1리뷰(`uk_review_member_store`)이므로 현재는 `reviewer_count = review_count`다. 리뷰어 수 조건은 리뷰 정책이 바뀔 때를 대비해 그대로 둔다.
- 기준값 10개·8명은 기획 값이다. 출시 초기 리뷰가 적을 때 랭킹이 비어 보일 수 있어, 시드 데이터 규모를 보고 설정값을 조정할지 팀 확인이 필요하다.
