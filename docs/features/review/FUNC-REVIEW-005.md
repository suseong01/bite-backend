# FUNC-REVIEW-005 가게별 리뷰 목록

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 가게 상세(S04) 리뷰 탭에 가게의 공개 리뷰를 리뷰 카드(별점·본문·메뉴·사진·리뷰어 프로필과 전문 분야)로 페이지 단위로 보여 준다. 최신순·별점순·반영도순으로 정렬할 수 있고, 로그인했으면 북마크 여부와 내 리뷰 여부를 함께 표시한다. |
| 연결 API | [API-REVIEW-003](../../apis/review/API-REVIEW-003.md) |

## 실행 조건
- 시작 조건: 가게 상세(S04)의 리뷰 탭을 열거나 정렬·페이지를 바꾼다.
- 업무 입력: storeId, sort(createdAt·rating·weight, 기본 createdAt,desc), page, size
- 선행 조건: 없음(로그인 선택)
- 종료 조건: 공통 페이지 응답(items = reviewCard + weight, bookmarked, mine)을 반환한다.

## 기본 처리 흐름
1. 가게 존재를 확인한다(폐업 가게 포함).
2. sort·page·size를 검증한다.
3. review ⋈ member ⋈ (LEFT) review_weight를 조회한다. 조건: store_id = ?, review.status = VISIBLE, 작성자 member.status = ACTIVE.
4. 정렬한다. weight 정렬에서 null(배치 전 새 리뷰)은 맨 뒤, 같으면 reviewId 내림차순.
5. 리뷰마다 메뉴·사진(sort_order 순)·리뷰어 전문 분야(reviewer_expertise)를 붙인다.
6. 토큰이 있으면 review_bookmark로 bookmarked, review.member_id로 mine을 채운다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 리뷰 없음 | items:[]. 화면은 "첫 리뷰를 남겨 보세요" | - |
| 없는 가게 | 조회하지 않음 | STORE_NOT_FOUND |
| 허용하지 않는 sort | 조회하지 않음 | INVALID_SORT |
| page·size 범위 오류 | 조회하지 않음 | INVALID_INPUT |
| 숨김 리뷰·탈퇴 회원 리뷰 | 목록·totalCount에서 제외 | - |

## 데이터 및 상태 처리
- 조회: review, review_menu, review_photo, member, reviewer_expertise, review_weight, review_bookmark
- 상태 변경 없음. 인덱스 idx_review_store_status_time.
- weight는 배치 결과라 새 리뷰는 다음 배치 전까지 null이다.

## 권한 및 UI 처리
- 로그인 없이 볼 수 있다. 북마크 버튼은 비회원이 누르면 로그인 화면으로 보낸다.
- mine=true 카드에는 수정·삭제 메뉴를 보여 준다.
- 반영도는 "이 리뷰의 반영도" 툴팁으로 보여 준다(가중치 의미 설명).

## 연관 기능
- 선행: STORE 도메인 가게 상세 조회
- 후행: [FUNC-REVIEW-003](FUNC-REVIEW-003.md) 리뷰 수정(상세·수정), [FUNC-MYP-005](../myp/FUNC-MYP-005.md)(북마크)
- 결합 API: [API-REVIEW-003](../../apis/review/API-REVIEW-003.md) (GET /api/stores/{storeId}/reviews)
- 다른 기능의 책임:
  - 반영도 계산은 RANKING 도메인 [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md)가 맡는다.
  - 리뷰 공감·신고는 MVP 제외다([FUNC-REVIEW-007](FUNC-REVIEW-007.md), [FUNC-REVIEW-010](FUNC-REVIEW-010.md)).

## 수용 기준
- AC-REVIEW-005-01: 숨김·탈퇴 회원 리뷰는 목록과 totalCount에 없다.
- AC-REVIEW-005-02: sort=weight,desc에서 weight null 리뷰는 맨 뒤다.
- AC-REVIEW-005-03: 비로그인 응답의 bookmarked·mine은 모두 false다.
- AC-REVIEW-005-04: 폐업 가게도 기존 리뷰가 조회된다.
- AC-REVIEW-005-05: 없는 가게는 STORE_NOT_FOUND, 허용하지 않는 sort는 INVALID_SORT다.

## 제외 범위
- 리뷰 키워드 검색, 사진 있는 리뷰만 보기 필터
- 공감 수·신고 버튼(MVP 제외)

## 비고
- 숨김·탈퇴 회원 리뷰는 조회 조건으로 제외한다(행은 보존).
- 반영도(weight) 정렬을 제공해 가중 평점의 근거를 보여 준다.
- 비로그인도 같은 API를 쓰고, 토큰이 있을 때만 개인 필드를 채운다.
