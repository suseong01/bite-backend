# FUNC-FOLLOW-004 팔로잉 리뷰 모아 보기

| 항목 | 내용 |
| --- | --- |
| 도메인 | FOLLOW |
| 기능 유형 | 조회 |
| 실행 주체 | 회원 |
| 기능 목적 | 리뷰 피드(S07)에 "팔로잉" 탭을 두어 내가 팔로우한 리뷰어의 공개 리뷰만 최신순으로 모아 보여 준다. |
| 연결 API | [API-REVIEW-007](../../apis/review/API-REVIEW-007.md) (`scope=FOLLOWING`) |

## 실행 조건
- 시작 조건: 리뷰 피드에서 팔로잉 탭 선택, 다음 페이지 요청
- 업무 입력: 인증된 내 회원 ID, `page`, `size`
- 선행 조건: 로그인
- 종료 조건: 팔로잉 리뷰 목록(reviewCard)이 페이지 단위로 반환된다.

## 기본 처리 흐름
1. `member_follow.follower_id = 나`인 팔로잉 중 ACTIVE 회원 ID를 구한다.
2. 그 회원들의 `VISIBLE` 리뷰를 `created_at` 내림차순(같으면 리뷰 ID 내림차순)으로 페이지 조회한다.
3. reviewCard와 리뷰 피드 공통 필드(`bookmarked`, `mine` 등)를 채워 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 팔로잉이 0명 | `items: []`. 화면은 "리뷰어를 팔로우해 보세요" | 없음 |
| 팔로잉한 리뷰어가 탈퇴 | 그 리뷰어 리뷰는 빠진다 | 없음 |
| 비로그인 | 공통 인증 처리 | 공통 제외 코드 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `member_follow`, `member`, `review`(`idx_review_member_time`), 리뷰 피드와 같은 연관 테이블

## 권한 및 UI 처리
- 로그인 회원만.

## 연관 기능
- 선행: [FUNC-FOLLOW-001](FUNC-FOLLOW-001.md) 팔로우·언팔로우
- 연계: 리뷰 피드 [API-REVIEW-007](../../apis/review/API-REVIEW-007.md)
- 결합 계약: 응답은 리뷰 피드와 같은 구조다.
- 다른 기능의 책임:
  - 리뷰 카드 구성은 REVIEW 도메인의 책임이다.

## 수용 기준
- AC-FOLLOW-004-01: 비로그인으로 팔로잉 리뷰를 요청하면 `UNAUTHORIZED`다.
- AC-FOLLOW-004-02: 팔로잉한 ACTIVE 리뷰어의 공개 리뷰만 최신순으로 반환된다.

## 제외 범위
- 팔로잉 새 리뷰 알림

## 비고
- 리뷰 피드 API(`GET /api/reviews`)의 `scope=FOLLOWING`으로 조회한다. `categoryId`와 함께 쓸 수 있다.
