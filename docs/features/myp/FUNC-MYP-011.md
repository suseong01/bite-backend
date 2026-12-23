# FUNC-MYP-011 내 평균 평점·별점 분포

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | MY(S09) 평균 평점 카드에 내 평균 별점(소수 둘째 자리, 예 3.54), BITE 평균(전체 공개 리뷰 단순 평균)과의 차이, 0.5점 단위 8칸 별점 분포를 보여 준다. 막대를 누르면 그 구간의 내 리뷰 목록으로 이동한다. 내가 다른 사람보다 후한지 박한지 알 수 있게 하는 것이 목적이다. |
| 연결 API | [API-MYP-012](../../apis/myp/API-MYP-012.md) |

## 실행 조건
- 시작 조건: 회원이 MY(S09)를 열어 평균 평점 카드가 보인다. 막대를 누르면 구간 리뷰 목록으로 이동한다.
- 업무 입력: 인증된 회원 ID(파라미터 없음)
- 선행 조건: 로그인 상태
- 종료 조건: {myAvg, biteAvg, diff, reviewCount, distribution[8], calculatedAt}을 반환한다.

## 기본 처리 흐름
1. 로그인 회원의 VISIBLE 리뷰를 조회 시점에 바로 집계한다(숨김 리뷰 제외). 별점의 단순 평균을 소수 2자리로 반올림해 myAvg, 건수를 reviewCount로 쓴다.
2. 같은 집계를 8구간(1.0–1.4 … 4.5–5.0, 5.0은 마지막 구간)으로 나눠 from 오름차순 배열로 만든다. calculatedAt은 집계 시각이다. 리뷰가 없으면 모두 0, calculatedAt null.
3. biteAvg는 매일 새벽 리뷰어 가중치 배치가 끝날 때 전체 VISIBLE 리뷰(작성자 ACTIVE)의 단순 평균으로 계산해 서버 캐시에 둔 값을 쓴다.
4. diff = myAvg − biteAvg(소수 2자리). 둘 중 하나가 null이면 null.
5. 결과를 반환한다. 차이 문장("BITE 평균보다 0.30점 박하게 주는 편이에요")은 프론트가 diff로 만든다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 내 리뷰 0건 | myAvg·diff null, 분포 8칸 모두 0. 화면은 "리뷰를 남기면 평균이 보여요" 안내, BITE 평균 비교 숨김 | - |
| 전체 리뷰 0건(서비스 초기) | biteAvg·diff null | - |
| 숨김 처리된 내 리뷰 | 평균·분포에서 제외 | - |

이 기능만의 에러 코드는 없다.

## 데이터 및 상태 처리
- 조회: review(member_id, status, rating)
- 캐시: biteAvg(배치 완료 시 계산, 다음 배치까지 유지). DB 저장 없음.
- 내 리뷰를 쓰거나 고치거나 지우면 다음 조회부터 바로 반영된다. biteAvg에는 다음 배치 후 반영된다.
- 상태 변경 없음.

## 권한 및 UI 처리
- 본인만 조회한다.
- 분포 막대 위에 내 평균과 BITE 평균 위치를 세로선으로 표시한다(위치는 프론트가 myAvg·biteAvg로 계산).
- 막대를 누르면 REVIEW 도메인 내 리뷰 목록을 ratingMin·ratingMax(예: 3.5·3.9, 마지막 구간은 4.5·5.0)로 연다.

## 연관 기능
- 선행: REVIEW 도메인 리뷰 작성, [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md) (biteAvg 계산)
- 후행: REVIEW 도메인 내 리뷰 목록(구간 필터)
- 결합 API:
  - [API-MYP-012](../../apis/myp/API-MYP-012.md) (GET /api/me/rating-stats)
  - 구간 리뷰 목록: [API-REVIEW-009](../../apis/review/API-REVIEW-009.md)의 ratingMin·ratingMax
- 다른 기능의 책임:
  - 리뷰 숨김은 ADMIN 도메인 신고 처리가 맡는다.
  - 가게별 가중 평점과 분포는 RANKING 도메인 배치가 맡는다.

## 수용 기준
- AC-MYP-011-01: biteAvg는 가중치 없는 전체 VISIBLE 리뷰(작성자 ACTIVE) 단순 평균이다.
- AC-MYP-011-02: distribution 8칸의 count 합이 reviewCount와 같다(같은 집계 기준).
- AC-MYP-011-03: 평점 5.0은 4.5–5.0 구간, 1.5는 1.5–1.9 구간에 들어간다.
- AC-MYP-011-04: 내 리뷰 0건이면 myAvg·diff가 null이고 8칸이 모두 0이다.
- AC-MYP-011-05: 리뷰를 쓰거나 고치거나 지우면 배치를 기다리지 않고 다음 조회의 myAvg·reviewCount·분포에 반영된다. biteAvg는 배치가 끝나면 바뀐다. 리뷰가 없으면 calculatedAt이 null이다.

## 제외 범위
- 타인 평균과 비교, 팔로우한 사람 평균
- 카테고리별·기간별 평균

## 비고
- BITE 평균은 가중치를 적용하지 않은 단순 평균이다(내 평균과 같은 기준으로 비교).
- 내 통계는 조회 시 review에서 계산한다. BITE 평균은 전체 리뷰를 훑어야 해서 일 1회 배치 값을 쓰므로 두 값의 기준 시각이 다를 수 있다.
- 분포 구간은 FUNC-RANKING-006의 8칸 규칙(0.5점 단위, 5.0은 마지막 구간)을 쓴다.
