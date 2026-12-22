# FUNC-FOLLOW-002 팔로워·팔로잉 목록

| 항목 | 내용 |
| --- | --- |
| 도메인 | FOLLOW |
| 기능 유형 | 조회 |
| 실행 주체 | 회원 |
| 기능 목적 | MY에서 프로필 영역(팔로워·팔로잉 수)을 누르면 팔로우 목록 화면이 열리고, 팔로워 탭과 팔로잉 탭으로 회원 목록(프로필 사진, 닉네임, 리뷰 수, 팔로우 버튼)을 페이지 단위로 보여 준다. 웹은 MY 위 가운데 팝업, 모바일은 전체 화면이다. 상단에는 닉네임 검색칸([FUNC-FOLLOW-005](FUNC-FOLLOW-005.md))이 있다. |
| 연결 API | [API-FOLLOW-003](../../apis/follow/API-FOLLOW-003.md), [API-FOLLOW-004](../../apis/follow/API-FOLLOW-004.md) |

## 실행 조건
- 시작 조건: MY(S09)의 팔로워·팔로잉 수를 누름, 탭 전환, 스크롤로 다음 페이지 요청
- 업무 입력: 대상 회원 ID(MY에서는 내 ID), 탭(팔로워/팔로잉), `page`, `size`
- 선행 조건: 로그인. 대상 회원이 ACTIVE다.
- 종료 조건: 탭에 맞는 회원 요약 목록과 페이지 정보가 반환된다.

## 기본 처리 흐름
1. 대상 회원이 있고 ACTIVE인지 확인한다.
2. 팔로워 탭: `member_follow.following_id = 대상`, 팔로잉 탭: `member_follow.follower_id = 대상`인 행을 상대 회원과 조인하고 상대가 ACTIVE인 것만 남긴다.
3. `member_follow.created_at` 내림차순(같으면 회원 ID 내림차순)으로 페이지를 자른다.
4. 항목마다 공개 리뷰 수, 내가 팔로우 중인지(`followedByMe`), 나인지(`isMe`)를 채운다.
5. 페이지 응답(`items, page, size, totalCount, hasNext`)으로 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 목록이 비어 있음 | `items: []`. 화면은 "아직 팔로워가 없어요" / "팔로우한 리뷰어가 없어요" | 없음 |
| 상대가 탈퇴함 | 목록·`totalCount`에서 빠진다 | 없음 |
| 대상 회원이 없거나 탈퇴 | 거절 | `MEMBER_NOT_FOUND` |
| `page`·`size` 범위 오류 | 거절 | `INVALID_INPUT` |
| 목록을 보는 중 언팔로우 | 현재 페이지에서는 버튼만 바뀌고, 다시 불러오면 팔로잉 탭에서 빠진다 | 없음 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `member_follow`(`idx_follow_following`, PK), `member`(nickname, profile_image_key, status), `review`(VISIBLE 개수)
- 리뷰 수는 실시간 개수다(배치 값 아님).

## 권한 및 UI 처리
- 로그인 회원만 조회한다. 팔로우 관계는 공개 정보로 보고 다른 회원의 목록도 API로 조회할 수 있으나, MVP 화면은 내 목록만 연다.
- 팝업이 열린 동안 MY 뒤 화면은 스크롤되지 않는다(프론트).
- 항목의 버튼은 [FUNC-FOLLOW-001](FUNC-FOLLOW-001.md)을 호출한다. `isMe` 항목은 버튼이 없다.

## 연관 기능
- 진입: MY 통계 [FUNC-MYP-011](../myp/FUNC-MYP-011.md)가 있는 MY 화면(S09)의 팔로워·팔로잉 수
- 연계: [FUNC-FOLLOW-001](FUNC-FOLLOW-001.md) 팔로우·언팔로우, [FUNC-FOLLOW-005](FUNC-FOLLOW-005.md) 닉네임 검색
- 결합 API: [API-FOLLOW-003](../../apis/follow/API-FOLLOW-003.md), [API-FOLLOW-004](../../apis/follow/API-FOLLOW-004.md)
- 다른 기능의 책임:
  - 팔로워·팔로잉 수 표시는 내 정보 조회(AUTH)의 책임이다.

## 수용 기준
- AC-FOLLOW-002-01: 팔로워·팔로잉 탭 목록이 최근 팔로우순으로 페이지 단위로 반환된다.
- AC-FOLLOW-002-02: 탈퇴 회원은 목록과 `totalCount`에서 빠진다.
- AC-FOLLOW-002-03: 팔로워 탭에서 내가 맞팔한 회원은 `followedByMe=true`다.
- AC-FOLLOW-002-04: 없는 회원 ID는 `MEMBER_NOT_FOUND`다.
- AC-FOLLOW-002-05: 목록이 비면 `items: []`로 성공한다.

## 제외 범위
- 타인 프로필에서 목록 열기
- 목록 내 정렬 변경

## 비고
- 정렬은 최근 팔로우순 고정, `sort`를 받지 않는다.
- 회원 요약 구조 `{ memberId, nickname, profileImageUrl, reviewCount, followedByMe, isMe }`를 목록·검색 API가 같이 쓴다.
- 맞팔 여부는 팔로워 탭의 `followedByMe`로 알 수 있으므로 별도 필드를 두지 않는다.
