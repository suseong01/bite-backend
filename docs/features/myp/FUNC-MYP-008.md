# FUNC-MYP-008 평균 별점 요약

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내 리뷰 지도(S13) 상단에 내가 쓴 리뷰의 평균 별점과 리뷰 수를 보여 준다. 연도·음식 종류 필터와 선택한 지역이 바뀌면 지도와 같은 조건으로 다시 계산해, 지도 위 핀 수와 요약 숫자가 항상 일치하게 한다. |
| 연결 API | [API-MYP-011](../../apis/myp/API-MYP-011.md) |

## 실행 조건
- 시작 조건: 내 리뷰 지도(S13)에 들어오거나 필터·선택 지역이 바뀐다.
- 업무 입력: year(선택), categoryId(선택, BASE), regionId(선택, SIDO 또는 SIGUNGU)
- 선행 조건: 로그인 상태
- 종료 조건: {avgRating, reviewCount}를 반환한다.

## 기본 처리 흐름
1. 인증된 회원 ID를 받고 입력 값을 검증한다.
2. 지도 조회와 같은 조건(본인, review.status = VISIBLE, store.geocode_status = OK, 지역 하위 포함, 필터)으로 내 리뷰를 고른다.
3. reviewCount와 평점 평균을 계산한다. 평균은 소수 2자리로 반올림한다.
4. 리뷰가 0건이면 avgRating=null, reviewCount=0을 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 조건에 맞는 리뷰 0건 | avgRating:null. 화면은 평균 자리를 "-"로 표시 | - |
| year 범위 오류, 잘못된 categoryId, regionId가 없거나 COUNTRY | 조회하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- 조회: review(rating, created_at, status, member_id), store(category_id, region_id, geocode_status), region(상하위)
- 상태 변경 없음. 요청 시점 실시간 계산.

## 권한 및 UI 처리
- 본인만 조회한다.
- 평균은 별 아이콘과 소수 2자리 숫자로, 리뷰 수는 "리뷰 N개"로 표시한다.
- 지역 선택을 해제하면 regionId 없이 다시 호출해 전체 기준으로 돌아간다.

## 연관 기능
- 선행: [FUNC-MYP-010](FUNC-MYP-010.md) 지역별 묶음 집계, [FUNC-MYP-006](FUNC-MYP-006.md) 내 리뷰 지도 조회 (같은 필터 상태 공유)
- 후행: 없음
- 결합 API: [API-MYP-011](../../apis/myp/API-MYP-011.md) (GET /api/me/review-map/summary). 응답 {avgRating: Number|null, reviewCount: Integer}
- 다른 기능의 책임: 지도 필터 UI 상태 관리는 프론트가 맡는다.

## 수용 기준
- AC-MYP-008-01: 필터·지역을 바꾸면 평균과 리뷰 수가 다시 계산된다.
- AC-MYP-008-02: 같은 조건에서 reviewCount가 핀 조회 결과 핀 수(잘림 없을 때)와 같다.
- AC-MYP-008-03: 리뷰 0건이면 avgRating이 null이다.
- AC-MYP-008-04: 평균은 소수 2자리 반올림이다(예: 3.545 → 3.55).

## 제외 범위
- 가중 평점 표시
- BITE 평균과 비교(전체 비교는 [FUNC-MYP-011](FUNC-MYP-011.md))

## 비고
- 요약은 지도와 같은 대상 규칙을 쓴다(좌표 없는 가게 제외). 그래서 전체 평균([FUNC-MYP-011](FUNC-MYP-011.md))과 값이 다를 수 있다.
- 가중 평점을 쓰지 않고 내 별점 단순 평균만 보여 준다.
