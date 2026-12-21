# FUNC-FOLLOW-001 팔로우·언팔로우

| 항목 | 내용 |
| --- | --- |
| 도메인 | FOLLOW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 회원이 관심 있는 리뷰어를 팔로우하거나 취소한다. 팔로우 관계는 `member_follow` 한 행으로 저장되며, 팔로워 수는 다음 날 배치에서 리뷰어 가중치(팔로워 보정 1.0~1.2, 작성 리뷰가 1건 이상인 팔로워만 세고 리뷰가 적은 리뷰어는 거의 반영하지 않음)에 반영되어 가게 가중 평점에 영향을 준다. 팔로우 목록 화면과 닉네임 검색 결과의 버튼이 같은 API를 쓴다. |
| 연결 API | [API-FOLLOW-001](../../apis/follow/API-FOLLOW-001.md), [API-FOLLOW-002](../../apis/follow/API-FOLLOW-002.md) |

## 실행 조건
- 시작 조건: 팔로우 목록 화면(S14)이나 검색 결과에서 팔로우/팔로잉 버튼을 누름
- 업무 입력: 대상 회원 ID(경로), 인증된 내 회원 ID(토큰)
- 선행 조건: 로그인. 팔로우 시 대상이 본인이 아니고 ACTIVE다.
- 종료 조건: 팔로우는 (나, 대상) 행이 있는 상태, 언팔로우는 없는 상태가 되고 성공 응답(`data: null`)을 받는다.

## 기본 처리 흐름
**3-1. 팔로우 (`PUT /api/me/followings/{memberId}`)**

1. 대상 ID가 내 ID와 같으면 거절한다.
2. 대상 회원이 있고 `status=ACTIVE`인지 확인한다.
3. `member_follow(follower_id=나, following_id=대상)`을 중복 무시로 넣는다.
4. 성공 응답. 화면은 버튼을 "팔로잉"으로 바꾼다.

**3-2. 언팔로우 (`DELETE /api/me/followings/{memberId}`)**

1. `member_follow`에서 (나, 대상) 행을 지운다.
2. 지운 행이 없어도 성공 응답. 화면은 버튼을 "팔로우"로 바꾼다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 본인을 팔로우 | 거절 | `SELF_FOLLOW` |
| 없는 회원·탈퇴 회원을 팔로우 | 거절 | `MEMBER_NOT_FOUND` |
| 이미 팔로우 중인데 다시 팔로우 | 행을 늘리지 않고 성공(멱등) | 없음 |
| 팔로우 중이 아닌데 언팔로우 | 성공(멱등) | 없음 |
| 버튼을 빠르게 두 번 누름(동시 요청) | PK가 중복을 막아 한 행만 남고 둘 다 성공 | 없음 |
| 경로 ID 형식 오류 | 거절 | `INVALID_INPUT` |
| 비로그인 | 공통 인증 처리 | 공통 제외 코드 |

## 데이터 및 상태 처리
- 쓰기: `member_follow`(PK `follower_id, following_id`, `created_at`). CHECK `follower_id <> following_id`.
- 갱신·수정 개념이 없다(행이 있거나 없거나).
- 탈퇴 시 팔로우 행은 지우지 않고 남기며, 모든 조회·집계에서 `member.status=ACTIVE` 조건으로 뺀다([FUNC-AUTH-011](../auth/FUNC-AUTH-011.md)).
- 팔로워 수는 저장하지 않고 배치가 `member_follow`에서 세어 `reviewer_stat.follower_count`·`follower_factor`로 저장한다. 팔로워가 ACTIVE이고 작성 리뷰가 1건 이상인 경우만 센다(리뷰 없는 계정의 팔로우는 제외).

## 권한 및 UI 처리
- 로그인 회원만 실행한다. 내 팔로우 관계만 바꿀 수 있다(요청 body로 follower를 받지 않음).
- 버튼 상태는 목록·검색 응답의 `followedByMe`로 그리고, 요청 성공 후 화면에서 바로 바꾼다. 실패하면 원래 상태로 되돌린다.
- `isMe=true` 항목에는 버튼을 그리지 않는다.

## 연관 기능
- 진입: [FUNC-FOLLOW-002](FUNC-FOLLOW-002.md) 팔로워·팔로잉 목록, [FUNC-FOLLOW-005](FUNC-FOLLOW-005.md) 닉네임 검색
- 후행: [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md) (팔로워 보정)
- 연계: [FUNC-AUTH-011](../auth/FUNC-AUTH-011.md)
- 결합 API: [API-FOLLOW-001](../../apis/follow/API-FOLLOW-001.md), [API-FOLLOW-002](../../apis/follow/API-FOLLOW-002.md)
- 결합 계약: 응답은 둘 다 `data: null`. 화면은 응답 본문이 아니라 성공 여부로 버튼을 바꾼다.
- 다른 기능의 책임:
  - 팔로워 수의 가중치 반영은 RANKING 도메인([FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md))의 책임이다.
  - 탈퇴 회원 제외 조건은 각 조회 기능이 지킨다.

## 수용 기준
- AC-FOLLOW-001-01: 다른 ACTIVE 회원을 팔로우하면 `member_follow`에 한 행이 생긴다.
- AC-FOLLOW-001-02: 본인 팔로우는 `SELF_FOLLOW`, 탈퇴·없는 회원은 `MEMBER_NOT_FOUND`다.
- AC-FOLLOW-001-03: 같은 대상에 팔로우를 두 번(동시 포함) 보내도 행은 하나이고 두 요청 모두 성공한다.
- AC-FOLLOW-001-04: 팔로우 중이 아닌 대상에 언팔로우를 보내도 성공한다.
- AC-FOLLOW-001-05: 팔로우·언팔로우 결과는 다음 날 배치 후 대상의 팔로워 보정에 반영된다. 작성 리뷰가 없는 회원의 팔로우는 팔로워 수에 세지 않는다.

## 제외 범위
- 팔로우 알림
- 팔로우 요청·승인(비공개 계정)
- 차단

## 비고
- 팔로우는 PUT, 언팔로우는 DELETE로 둘 다 멱등이다. 중복 팔로우를 에러로 돌려주지 않는다.
- 탈퇴 회원 관계는 행 유지 + 조회 제외로 처리한다.
- 팔로우는 제재 확인 대상이 아니다(공개 콘텐츠 작성이 아님).
- 팔로우 알림은 보내지 않는다.
