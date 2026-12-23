# FUNC-MYP-010 지역별 묶음 집계

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내 리뷰 지도(S13)에 처음 들어오면 리뷰를 쓴 가게를 지역(서울은 구, 그 외는 광역 시도)별로 묶어 묶음 원으로 보여 준다. 원에는 가게 수를 표시하고, hover(모바일은 탭) 시 지역의 가게 목록과 내 평균 별점을, 클릭 시 그 지역의 가게별 핀([FUNC-MYP-006](FUNC-MYP-006.md))으로 전환한다. 지역 전환은 지도 +/− 버튼과 핀치 줌으로 한다. |
| 연결 API | [API-MYP-009](../../apis/myp/API-MYP-009.md) |

## 실행 조건
- 시작 조건: 회원이 내 리뷰 지도(S13)를 열거나 연도·음식 종류 필터를 바꾼다(축소 배율일 때).
- 업무 입력: year(선택), categoryId(선택, BASE)
- 선행 조건: 로그인 상태. 가게에 지역(store.region_id)이 매핑되어 있다(COMMON 도메인 지역 매핑).
- 종료 조건: 지역 묶음 목록(items)을 반환한다.

## 기본 처리 흐름
1. 인증된 회원 ID를 받고 year·categoryId를 검증한다.
2. review ⋈ store ⋈ region을 조회한다. 조건: review.member_id = 로그인 회원, review.status = VISIBLE, store.geocode_status = OK, 필터.
3. store.region_id를 묶음 지역으로 환산해(서울은 그 구, 그 외는 상위 시도) 묶고, 지역마다 storeCount(가게 수), avgRating(내 평점 평균, 소수 2자리 반올림), lat·lng(묶인 가게 좌표 평균, 소수 7자리)을 계산한다.
4. 지역마다 stores[{storeId, name, myRating}]를 내 평점 높은 순(같으면 storeId 내림차순)으로 담는다.
5. storeCount 내림차순, 같으면 regionId 오름차순으로 정렬해 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 리뷰가 없음 | items:[]. 빈 지도와 "첫 리뷰를 남겨 보세요" 안내 | - |
| 리뷰 없는 지역 | 결과에 넣지 않음 | - |
| 좌표 없는 가게 | 집계에서 제외 | - |
| 폐업 가게 | 집계에 포함 | - |
| year 범위 오류, 잘못된 categoryId | 조회하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- 조회: review(rating, created_at, status), store(region_id, lat, lng, geocode_status, category_id), region(name, parent_id)
- 상태 변경 없음. 요청 시점 실시간 집계.
- 지역 기준은 store.region_id이며 storeCard의 regionName과 같은 규칙(서울은 구, 그 외 광역)이다. store.region_id는 항상 시군구이므로, 서울이 아니면 region.parent_id로 상위 시도로 올려 묶는다(예: 해운대구·수영구 가게는 부산광역시 한 묶음).

## 권한 및 UI 처리
- 본인만 조회한다.
- 지역 칩 목록이나 별도 지역 평균 상자는 두지 않는다. 지도 위 묶음 원만 보여 준다.
- 묶음 원 hover 말풍선: 지역명, 가게 수, 내 평균 별점, 가게 이름·내 별점 목록.
- 원을 클릭하면 해당 regionId로 핀 조회를 호출하고 지도를 그 지역으로 확대한다.

## 연관 기능
- 선행: COMMON 도메인 지역 매핑(가게의 region_id 확정)
- 후행: [FUNC-MYP-006](FUNC-MYP-006.md) 내 리뷰 지도 조회, [FUNC-MYP-008](FUNC-MYP-008.md) 평균 별점 요약
- 결합 API: [API-MYP-009](../../apis/myp/API-MYP-009.md) (GET /api/me/review-map/clusters). 응답 items[] = {regionId, regionName, lat, lng, storeCount, avgRating, stores[{storeId, name, myRating}]}
- 다른 기능의 책임:
  - 가게-지역 매핑과 좌표 확보는 COMMON·STORE 도메인이 맡는다.
  - 개별 핀과 말풍선 데이터는 [FUNC-MYP-006](FUNC-MYP-006.md)가 맡는다.

## 수용 기준
- AC-MYP-010-01: 지역별 storeCount가 그 지역 내 내 VISIBLE 리뷰 가게 수와 같다.
- AC-MYP-010-02: avgRating이 그 지역 내 내 평점 평균을 소수 2자리로 반올림한 값과 같다.
- AC-MYP-010-03: 리뷰 없는 지역과 좌표 없는 가게는 결과에 없다.
- AC-MYP-010-04: 서울 가게는 구 단위, 그 외는 광역 단위로 묶인다.
- AC-MYP-010-05: year·categoryId 필터를 바꾸면 집계가 다시 계산된다.

## 제외 범위
- 타인 리뷰 집계
- 지역 칩·지역 평균 상자
- 확대 레벨별 다단계 클러스터(시도 → 구 → 동)

## 비고
- 축소 배율 클러스터는 서버가 지역 단위로 집계한다(가게 좌표를 전부 내려보내지 않음).
- 원 중심은 지역 대표 좌표가 아니라 묶인 가게 좌표의 평균이다.
- 평균은 단순 평균이며 가중 평점과 무관하다.
