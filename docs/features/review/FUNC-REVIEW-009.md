# FUNC-REVIEW-009 내 리뷰 목록

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내가 쓴 리뷰를 카드(가게명·종류·지역·작성일·별점·글·사진)로 보여 주고, 연도·음식 종류·별점 구간 필터와 최신순·별점순 정렬, 수정·삭제 버튼을 제공한다. 가게명 옆 화살표는 가게 상세로, 핀 아이콘은 지도에서 보기([FUNC-MYP-009](../myp/FUNC-MYP-009.md))로 이동한다. 관리자가 숨긴 내 리뷰도 상태 표시와 함께 보여 준다. |
| 연결 API | [API-REVIEW-009](../../apis/review/API-REVIEW-009.md) |

## 실행 조건
- 시작 조건: 회원이 내 리뷰 화면(S13)을 열거나, MY(S09) 별점 분포 막대를 누르거나, 필터·정렬·페이지를 바꾼다.
- 업무 입력: year, categoryId, ratingMin, ratingMax, sort(createdAt·rating), page, size
- 선행 조건: 로그인 상태
- 종료 조건: 공통 페이지 응답(items = reviewCard + status, store 확장 필드)을 반환한다.

## 기본 처리 흐름
1. 회원 ID를 받고 입력을 검증한다(ratingMin ≤ ratingMax 포함).
2. review ⋈ store ⋈ category ⋈ region을 member_id = 로그인 회원으로 조회한다. 숨김 리뷰도 포함한다.
3. 필터: year(KST 작성 연도), store.category_id, rating 구간(양 끝 포함).
4. 정렬 후 같은 값은 reviewId 내림차순.
5. 카드마다 메뉴·사진, status, store{storeId, name, categoryName, regionName, areaName, status, lat, lng}를 담는다. areaName은 [FUNC-COMMON-004](../common/FUNC-COMMON-004.md) 규칙으로 주소에서 계산한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 리뷰 없음 | items:[]. "첫 리뷰를 남겨 보세요" | - |
| 필터 값 오류, ratingMin > ratingMax | 조회하지 않음 | INVALID_INPUT |
| 허용하지 않는 sort | 조회하지 않음 | INVALID_SORT |
| 숨김 처리된 내 리뷰 | 목록에 포함, status=HIDDEN | - |
| 좌표 없는 가게 | store.lat·lng null, 핀 아이콘 비활성 | - |

## 데이터 및 상태 처리
- 조회: review, review_menu, review_photo, store, category, region, member, reviewer_expertise
- 상태 변경 없음. 인덱스 idx_review_member_time.
- 목록은 실시간이라 배치 기반 MY 통계(reviewer_stat)와 숫자가 잠시 다를 수 있다.

## 권한 및 UI 처리
- 본인만 조회한다. 다른 회원 리뷰 모아 보기는 FOLLOW 도메인(타인 프로필)이 맡는다.
- 카드에서 수정([FUNC-REVIEW-003](FUNC-REVIEW-003.md))·삭제([FUNC-REVIEW-004](FUNC-REVIEW-004.md))로 이동한다.
- 숨김 리뷰 카드는 회색 처리와 "관리자에 의해 숨겨진 리뷰" 배지를 붙인다.
- 연도·음식 종류 필터는 내 리뷰 지도와 공유한다.

## 연관 기능
- 선행: [FUNC-REVIEW-001](FUNC-REVIEW-001.md) 리뷰 작성
- 후행: [FUNC-MYP-009](../myp/FUNC-MYP-009.md), [FUNC-REVIEW-003](FUNC-REVIEW-003.md) 리뷰 수정, [FUNC-REVIEW-004](FUNC-REVIEW-004.md) 리뷰 삭제
- 연관: [FUNC-MYP-011](../myp/FUNC-MYP-011.md)(분포 막대 → 별점 구간 필터)
- 결합 API: [API-REVIEW-009](../../apis/review/API-REVIEW-009.md) (GET /api/me/reviews)
- 다른 기능의 책임: 타인의 리뷰 목록은 FOLLOW 도메인 리뷰어 프로필([FUNC-FOLLOW-003](../follow/FUNC-FOLLOW-003.md), 확장)이 맡는다.

## 수용 기준
- AC-REVIEW-009-01: 본인 리뷰만 나오며 숨김 리뷰는 status=HIDDEN으로 포함된다.
- AC-REVIEW-009-02: ratingMin=3.5&ratingMax=3.9면 3.5 이상 3.9 이하 리뷰만 나온다.
- AC-REVIEW-009-03: year·categoryId 조건이 내 리뷰 지도와 같은 리뷰 집합(숨김 제외 시)을 만든다.
- AC-REVIEW-009-04: ratingMin > ratingMax는 INVALID_INPUT이다.
- AC-REVIEW-009-05: 좌표 없는 가게 카드는 store.lat·lng가 null이다.

## 제외 범위
- 타인 리뷰 모아 보기(FOLLOW 도메인)
- 리뷰 본문 검색

## 비고
- 숨김 리뷰를 목록에 남겨 작성자가 수정·삭제할 수 있게 한다. 지도·요약·통계에서는 뺀다.
- 지도 연동을 위해 store 객체에 좌표·카테고리·지역을 더한다(reviewCard 확장).
