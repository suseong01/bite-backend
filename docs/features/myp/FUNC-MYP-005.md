# FUNC-MYP-005 리뷰 북마크

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 회원이 참고하고 싶은 리뷰를 북마크(등록·해제)하고, MY 화면에서 북마크한 리뷰를 모아 본다. 등록·해제는 멱등으로 처리해 버튼을 여러 번 눌러도 최종 상태가 요청과 같다. |
| 연결 API | [API-MYP-007](../../apis/myp/API-MYP-007.md), [API-MYP-008](../../apis/myp/API-MYP-008.md), [API-MYP-006](../../apis/myp/API-MYP-006.md) |

## 실행 조건
- 시작 조건: 회원이 리뷰 카드(가게 상세 S04, 피드, 타인 프로필 S14 등)의 북마크 버튼을 누르거나 MY(S09) "북마크한 리뷰" 탭을 연다.
- 업무 입력: 등록·해제는 reviewId(경로), 목록은 page·size
- 선행 조건: 로그인 상태. 등록 시 대상 리뷰가 VISIBLE이고 작성자가 ACTIVE다.
- 종료 조건: 등록·해제는 {reviewId, bookmarked}를 반환하고, 목록은 공통 페이지 응답을 반환한다.

## 기본 처리 흐름
**등록(PUT)**
1. 인증된 회원 ID와 reviewId를 받는다.
2. 리뷰가 존재하고 VISIBLE이며 작성자가 ACTIVE인지 확인한다. 아니면 REVIEW_NOT_FOUND.
3. review_bookmark(member_id, review_id)를 INSERT하되 이미 있으면 아무것도 하지 않는다(PK 충돌 무시).
4. {reviewId, bookmarked:true}를 반환한다.

**해제(DELETE)**
1. `DELETE FROM review_bookmark WHERE member_id = ? AND review_id = ?`를 실행한다.
2. 지운 행이 0이어도 성공으로 보고 {reviewId, bookmarked:false}를 반환한다. 리뷰 상태는 확인하지 않는다(숨김 리뷰 북마크도 정리 가능).

**목록(GET)**
1. review_bookmark ⋈ review ⋈ member ⋈ store를 member_id = 로그인 회원으로 조회한다.
2. review.status = VISIBLE, 작성자 member.status = ACTIVE인 행만 남긴다.
3. 북마크 시각 내림차순(같으면 reviewId 내림차순)으로 정렬해 reviewCard + bookmarkedAt으로 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 등록: 없는 리뷰, 숨김 리뷰, 탈퇴 회원 리뷰 | 저장하지 않음 | REVIEW_NOT_FOUND |
| 등록: 이미 북마크함 | 변경 없이 bookmarked:true | - |
| 해제: 북마크가 없음 | 변경 없이 bookmarked:false | - |
| 본인 리뷰 북마크 | 허용(제한하지 않음) | - |
| 목록: 북마크한 리뷰가 나중에 숨김·작성자 탈퇴 | 행은 남기고 목록·totalCount에서 제외. 숨김 해제 시 다시 보임 | - |
| reviewId·page·size 형식 오류 | 처리하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- 생성·삭제: review_bookmark(member_id, review_id, created_at). PK(member_id, review_id)로 중복을 막는다.
- 조회: review, review_menu, review_photo, member, reviewer_expertise, store
- 작성자가 리뷰를 지우면(물리 삭제) FK ON DELETE CASCADE로 북마크도 함께 삭제된다.
- 북마크 여부는 리뷰 카드 조회 시 로그인 회원 기준으로 함께 내려줄 수 있다(REVIEW 도메인 책임).

## 권한 및 UI 처리
- 회원만 실행한다. 비회원이 북마크를 누르면 로그인 화면(S10)으로 보낸다.
- 버튼은 낙관적 갱신(누르는 즉시 상태 전환)을 하고, 실패하면 원래 상태로 되돌린다.
- 북마크는 기록 작성이 아니므로 제재 중인 회원도 허용한다.
- 북마크 목록은 본인만 볼 수 있다.

## 연관 기능
- 선행: REVIEW 도메인 리뷰 목록·상세 조회(리뷰 카드 노출)
- 후행: 북마크 목록에서 가게 상세·리뷰 상세 이동
- 결합 API:
  - 등록·해제: [API-MYP-007](../../apis/myp/API-MYP-007.md), [API-MYP-008](../../apis/myp/API-MYP-008.md)
  - 목록: [API-MYP-006](../../apis/myp/API-MYP-006.md) (GET /api/me/review-bookmarks), items[] = reviewCard + bookmarkedAt
- 다른 기능의 책임:
  - 리뷰 숨김 처리는 ADMIN 도메인 신고 처리가 맡는다.
  - expertCategories 계산은 RANKING 도메인 리뷰어 가중치 배치(reviewer_expertise)가 맡는다.

## 수용 기준
- AC-MYP-005-01: VISIBLE 리뷰를 북마크하면 bookmarked:true이고, 같은 요청을 반복해도 행은 1건이다.
- AC-MYP-005-02: 북마크가 없는 상태에서 해제해도 성공하며 bookmarked:false다.
- AC-MYP-005-03: 없는·숨김·탈퇴 회원 리뷰를 북마크하면 REVIEW_NOT_FOUND다.
- AC-MYP-005-04: 북마크한 리뷰가 숨김되거나 작성자가 탈퇴하면 목록과 totalCount에서 빠진다.
- AC-MYP-005-05: 목록은 북마크 시각 최신순이며 본인 북마크만 나온다.

## 제외 범위
- 북마크 폴더 분류, 메모
- 다른 회원의 북마크 목록 공개
- 리뷰별 북마크 수 집계·표시

## 비고
- 등록은 PUT, 해제는 DELETE로 두고 둘 다 멱등 처리한다. 응답은 최종 상태 {reviewId, bookmarked}.
- 숨김·탈퇴 리뷰는 새로 북마크할 수 없지만, 기존 북마크 행은 지우지 않고 목록에서만 뺀다.
- 본인 리뷰 북마크를 막지 않는다.
