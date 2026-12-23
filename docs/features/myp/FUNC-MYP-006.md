# FUNC-MYP-006 내 리뷰 지도 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내가 리뷰한 가게를 지도에 보여 준다. 진입 직후(축소 배율)에는 지역별(서울은 구, 그 외는 광역) 묶음 원([FUNC-MYP-010](FUNC-MYP-010.md))을 보여 주고, 지역을 고르거나 확대하면 이 기능이 가게별 핀(핀 안에 내 별점)을 내려준다. 핀을 hover(모바일은 탭)하면 가게명·리뷰 작성일·내 별점·첫 사진·리뷰 미리보기 말풍선을 보여 준다. |
| 연결 API | [API-MYP-010](../../apis/myp/API-MYP-010.md) |

## 실행 조건
- 시작 조건: 회원이 내 리뷰 지도(S13)에서 지역 묶음을 누르거나, 지도를 확대·이동해 핀 배율이 된다.
- 업무 입력: regionId 또는 화면 영역(swLat, swLng, neLat, neLng) 중 하나(필수), year·categoryId(선택)
- 선행 조건: 로그인 상태
- 종료 조건: 핀 목록(items, 최대 500개)과 잘림 여부(truncated)를 반환한다.

## 기본 처리 흐름
1. 인증된 회원 ID를 받는다.
2. regionId와 화면 영역 중 정확히 하나가 왔는지, 좌표 범위·대소 관계, year·categoryId를 검증한다.
3. review ⋈ store를 조회한다. 조건: review.member_id = 로그인 회원, review.status = VISIBLE, store.geocode_status = OK, 지역(하위 포함) 또는 화면 영역 안, 필터.
4. 가게당 리뷰는 1개이므로 리뷰 1건 = 핀 1개다. 핀마다 storeId, reviewId, name, lat, lng, categoryId, status, myRating, createdAt, thumbnailUrl(첫 사진), contentPreview(50자)를 만든다.
5. 리뷰 작성 시각 내림차순(같으면 reviewId 내림차순)으로 최대 500개를 담고, 넘으면 truncated=true.
6. 프론트는 핀 안에 myRating을 표시하고 말풍선을 그린다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 리뷰가 없음 | items:[], truncated:false. 빈 지도 안내 | - |
| 좌표 없는 가게 | 핀에서 제외 | - |
| 폐업 가게 | 핀에 포함, status=CLOSED로 흐린 핀 | - |
| 500개 초과 | 앞 500개만, truncated:true. "지도를 더 확대해 주세요" 안내 | - |
| regionId·화면 영역 둘 다 또는 둘 다 없음, 좌표 오류, 잘못된 regionId(COUNTRY 포함)·categoryId·year | 조회하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- 조회: review(id, store_id, rating, content, created_at, status), review_photo(image_key, sort_order), store(name, lat, lng, category_id, status, region_id, geocode_status), region(상하위 관계)
- 상태 변경 없음.
- year는 review.created_at을 KST로 바꾼 연도다.

## 권한 및 UI 처리
- 본인만 조회한다. 타인의 리뷰 지도는 없다.
- 묶음 원과 핀 전환: 지역 묶음을 누르거나 지도를 일정 레벨 이상 확대하면 핀으로 전환한다(전환 레벨 값은 프론트 상수).
- 말풍선을 누르면 내 리뷰 상세로, 가게명을 누르면 가게 상세(S04)로 이동한다.
- 상단 요약(평균 별점·리뷰 수)은 [FUNC-MYP-008](FUNC-MYP-008.md)가 같은 필터로 함께 갱신한다.

## 연관 기능
- 선행: [FUNC-MYP-010](FUNC-MYP-010.md) 지역별 묶음 집계(지역 묶음 선택)
- 후행: 리뷰 상세·가게 상세 이동, [FUNC-MYP-009](FUNC-MYP-009.md) 목록 ↔ 지도 연동(목록→지도 강조)
- 결합 API: [API-MYP-010](../../apis/myp/API-MYP-010.md) (GET /api/me/review-map/pins). 필터 해석은 클러스터([API-MYP-009](../../apis/myp/API-MYP-009.md))·요약([API-MYP-011](../../apis/myp/API-MYP-011.md))과 같다.
- 다른 기능의 책임:
  - 리뷰 작성·숨김은 REVIEW·ADMIN 도메인이 맡는다.
  - 좌표 확보는 STORE 도메인 가게 동기화가 맡는다.

## 수용 기준
- AC-MYP-006-01: 본인의 VISIBLE 리뷰가 있는 가게만 핀으로 나온다.
- AC-MYP-006-02: regionId를 주면 그 지역(하위 포함), 화면 영역을 주면 그 영역 안 가게만 나온다.
- AC-MYP-006-03: regionId와 화면 영역을 둘 다 주거나 둘 다 안 주면 INVALID_INPUT이다.
- AC-MYP-006-04: 좌표 없는 가게는 빠지고 폐업 가게는 status=CLOSED로 나온다.
- AC-MYP-006-05: 500개를 넘으면 500개와 truncated:true가 반환된다.
- AC-MYP-006-06: year·categoryId 필터가 클러스터·요약과 같은 결과 집합을 만든다.

## 제외 범위
- 타인의 리뷰 지도
- 저장(가고 싶은 곳) 핀과 한 지도에 함께 표시
- 서버 측 화면 영역 클러스터링(축소 배율은 지역 클러스터만)

## 비고
- 축소 배율은 서버 집계 클러스터, 확대 배율은 개별 핀으로 API를 나눈다.
- 한 번에 최대 500개로 제한하고 잘림 여부를 알린다.
- 숨김 처리된 내 리뷰는 지도에 나오지 않는다.
- 묶음 원 → 핀 전환 확대 레벨 값은 디자인 확정 후 프론트 상수로 정한다.
