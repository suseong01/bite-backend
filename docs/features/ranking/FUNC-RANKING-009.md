# FUNC-RANKING-009 평점 조회·갱신 시각

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 가게 목록·지도·상세에서 가게의 가중 평점, 리뷰 수와 함께 "언제 계산된 점수인지"(마지막 계산 시각)를 보여 준다. 반영 리뷰가 5건 이상인 가게는 점수가 하루 한 번만 바뀌므로, 방금 쓴 리뷰가 아직 반영되지 않은 이유를 사용자가 이해할 수 있게 하는 것이 목적이다. |

## 실행 조건
- 시작 조건: storeCard(목록·지도·검색·랭킹 등) 또는 가게 상세 응답을 만들 때
- 업무 입력: 가게 ID
- 선행 조건: 없음. 계산 결과가 없으면 빈 값으로 응답한다.
- 종료 조건: 평점 필드와 갱신 시각이 응답에 담긴다.

## 기본 처리 흐름
1. 가게를 `store_score`와 `LEFT JOIN`한다.
2. storeCard에는 `weightedScore`, `reviewCount`를 담는다.
3. 가게 상세에는 `score` 객체로 `weightedScore`, `reviewCount`, `reviewerCount`, `calculatedAt`을 담는다.
4. 점수는 소수 3자리 그대로 보내고 화면이 1자리로 반올림한다. `calculatedAt`은 `+09:00` ISO 8601이다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| `store_score` 행이 없음(리뷰 없음) | `weightedScore=null`, `reviewCount=0`, `reviewerCount=0`, `calculatedAt=null`. 화면은 "아직 평점이 없어요" | 없음 |
| 방금 리뷰를 써서 실제 리뷰 수와 `reviewCount`가 다름(반영 리뷰 5건 이상) | 배치 값 그대로 보여 준다. 화면은 "{calculatedAt} 기준" 문구로 안내 | 없음 |
| 오늘 배치 실패 | 어제 값과 어제 `calculatedAt`이 그대로 나간다 | 없음 |
| 없는 가게 | 가게 상세 API가 처리 | `STORE_NOT_FOUND`(가게 상세 API) |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `store_score`(weighted_score, review_count, reviewer_count, calculated_at)
- 랭킹 후보 기준(리뷰 10개)은 평점 표시에 적용하지 않는다. 리뷰가 1건이라도 반영되면 점수가 표시된다. 반영 리뷰 5건 미만이면 `weightedScore`는 가중하지 않은 별점 평균이다([FUNC-RANKING-007](FUNC-RANKING-007.md)).

## 권한 및 UI 처리
- 전체 공개.
- 표기: 가중 평점(★ 4.3), 리뷰 수, "{calculatedAt} 기준".
- 폐업 가게도 기존 점수를 보여 준다.

## 연관 기능
- 선행: [FUNC-RANKING-007](FUNC-RANKING-007.md) 가게 가중 평점 계산
- 사용처: [FUNC-STORE-008](../store/FUNC-STORE-008.md), 가게 목록·지도·검색(STORE)
- 결합 계약: 가게 상세 API [API-STORE-005](../../apis/store/API-STORE-005.md)의 `score` 객체, storeCard의 `weightedScore`·`reviewCount`.
- 다른 기능의 책임:
  - 점수 계산은 [FUNC-RANKING-007](FUNC-RANKING-007.md), 응답 조립·가게 존재 확인은 STORE 도메인의 책임이다.

## 수용 기준
- AC-RANKING-009-01: 가게 상세에 가중 평점, 리뷰 수, 리뷰어 수, 마지막 계산 시각이 함께 반환된다.
- AC-RANKING-009-02: 리뷰가 없는 가게는 점수 `null`, 리뷰 수 0, `calculatedAt=null`이다.
- AC-RANKING-009-03: 리뷰가 3건뿐인 가게도 점수가 표시된다(가중하지 않은 별점 평균).
- AC-RANKING-009-04: 리뷰를 새로 쓰면 반영 리뷰가 5건 미만인 가게는 점수와 `reviewCount`가 바로 바뀌고, 5건 이상이면 다음 배치 전까지 바뀌지 않는다.

## 제외 범위
- 평점 이력(일별 추이) 조회
- 반영 리뷰 5건 이상 가게의 실시간 점수 계산

## 비고
- 응답에는 가게의 단순 평균·별점 분포 필드가 없다(단순 평균은 MY 화면의 내 별점에만 쓴다).
- 갱신 시각은 가게 상세에만 넣는다. storeCard에는 넣지 않는다(공통 문서 2.3 구조 유지).
- `reviewCount`는 점수를 계산할 때의 반영 리뷰 수다. 반영 리뷰가 5건 이상이면 가게 리뷰 목록의 `totalCount`(실시간)와 잠시 다를 수 있다.
