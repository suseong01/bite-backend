# FUNC-REVIEW-006 전체 리뷰 피드

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 모든 가게의 공개 리뷰를 최신순으로 보여 주는 피드다. 음식 기본 카테고리로 거를 수 있고, 로그인했으면 북마크 여부와 내 리뷰 여부를 함께 표시한다. 홈(S01)의 리뷰 영역과 리뷰 피드(S07)에서 쓴다. |
| 연결 API | [API-REVIEW-007](../../apis/review/API-REVIEW-007.md) |

## 실행 조건
- 시작 조건: 리뷰 피드(S07)나 홈(S01) 리뷰 영역을 열거나, 카테고리 필터·페이지를 바꾼다.
- 업무 입력: scope(선택, `FOLLOWING`), categoryId(선택, BASE), page, size
- 선행 조건: 없음(로그인 선택)
- 종료 조건: 공통 페이지 응답(items = reviewCard + bookmarked, mine)을 반환한다.

## 기본 처리 흐름
1. categoryId·page·size를 검증한다.
2. review ⋈ member ⋈ store를 조회한다. 조건: review.status = VISIBLE, 작성자 ACTIVE, categoryId가 있으면 store.category_id = categoryId.
3. created_at 내림차순, 같으면 reviewId 내림차순으로 정렬한다.
4. 메뉴·사진·리뷰어 전문 분야를 붙이고, 토큰이 있으면 bookmarked·mine을 채운다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 결과 없음 | items:[] | - |
| categoryId가 없거나 BASE가 아님, page·size 범위 오류 | 조회하지 않음 | INVALID_INPUT |
| 숨김·탈퇴 회원 리뷰 | 제외 | - |
| 폐업 가게 리뷰 | 포함 | - |

## 데이터 및 상태 처리
- 조회: review, review_menu, review_photo, member, reviewer_expertise, store, review_bookmark
- 상태 변경 없음. 인덱스 idx_review_created.

## 권한 및 UI 처리
- 로그인 없이 볼 수 있다.
- 카드의 가게명을 누르면 가게 상세(S04), 리뷰어 프로필(S11, [FUNC-FOLLOW-003](../follow/FUNC-FOLLOW-003.md))은 리뷰어를 눌러 이동한다.
- 무한 스크롤로 다음 page를 이어 붙인다.

## 연관 기능
- 연관: [FUNC-REVIEW-008](FUNC-REVIEW-008.md) 실시간 리뷰 띠(홈 실시간 띠), [FUNC-FOLLOW-004](../follow/FUNC-FOLLOW-004.md)(팔로우 관련 피드)
- 후행: 리뷰 상세, 가게 상세, 타인 프로필 이동
- 결합 API: [API-REVIEW-007](../../apis/review/API-REVIEW-007.md) (GET /api/reviews)
- 다른 기능의 책임: 팔로우한 사람 리뷰 모아 보기는 FOLLOW 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-006-01: 최신순이며 숨김·탈퇴 회원 리뷰는 나오지 않는다.
- AC-REVIEW-006-02: categoryId로 거르면 해당 기본 카테고리 가게의 리뷰만 나온다.
- AC-REVIEW-006-03: 비로그인 응답의 bookmarked·mine은 false다.
- AC-REVIEW-006-04: 잘못된 categoryId는 INVALID_INPUT이다.

## 제외 범위
- 개인화·추천 피드
- 지역 필터, 정렬 변경

## 비고
- 정렬은 최신순 하나로 고정해 sort 파라미터를 받지 않는다.
- 개인화 추천 없이 전체 최신순만 제공한다.
