# FUNC-FOLLOW-003 리뷰어 프로필

| 항목 | 내용 |
| --- | --- |
| 도메인 | FOLLOW |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 리뷰 카드의 리뷰어 닉네임을 누르면 그 리뷰어의 프로필(닉네임, 프로필 사진, 공개 리뷰 수, 분야별 리뷰 수·전문 분야, 팔로워·팔로잉 수, 작성 리뷰 목록)을 보여 주고, 그 자리에서 팔로우할 수 있게 한다. |
| 연결 API | [API-FOLLOW-006](../../apis/follow/API-FOLLOW-006.md), [API-FOLLOW-007](../../apis/follow/API-FOLLOW-007.md) |

## 실행 조건
- 시작 조건: 리뷰 카드·목록에서 리뷰어 닉네임·프로필 사진을 누름
- 업무 입력: 대상 회원 ID, 리뷰 목록 페이지
- 선행 조건: 대상 회원이 ACTIVE다.
- 종료 조건: 프로필 요약과 리뷰 목록 첫 페이지가 반환된다.

## 기본 처리 흐름
1. 대상 회원이 있고 ACTIVE인지 확인한다.
2. 프로필 요약을 만든다: 닉네임, 프로필 사진 URL, 공개(`VISIBLE`) 리뷰 수, 기본 카테고리별 공개 리뷰 수, 전문 분야(`reviewer_expertise`, 리뷰 수 많은 순), ACTIVE 팔로워·팔로잉 수.
3. 로그인 상태면 `followedByMe`, `isMe`를 채운다.
4. 대상의 공개 리뷰를 reviewCard로 최신순 페이지 조회한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 없는 회원·탈퇴 회원 | 404 | `MEMBER_NOT_FOUND` |
| 공개 리뷰가 없음 | 요약은 보여 주고 리뷰 목록 `[]` | 없음 |
| 비회원 | `followedByMe=null`, 팔로우 버튼을 누르면 로그인 화면으로 | 없음 |
| 경로 ID·`page`·`size` 오류 | 거절 | `INVALID_INPUT` |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `member`, `review`(VISIBLE), `store`(category_id), `reviewer_expertise`, `member_follow`
- 숨김 리뷰는 본인에게도 프로필에서는 보이지 않는다(본인은 MY의 내 리뷰에서 확인).

## 권한 및 UI 처리
- 전체 공개(비회원 포함). 팔로우 버튼은 [FUNC-FOLLOW-001](FUNC-FOLLOW-001.md)을 쓴다.
- 이메일 등 개인정보는 노출하지 않는다.

## 연관 기능
- 연계: [FUNC-FOLLOW-001](FUNC-FOLLOW-001.md) 팔로우·언팔로우, [FUNC-FOLLOW-002](FUNC-FOLLOW-002.md) 팔로워·팔로잉 목록
- 결합 계약: 리뷰 목록은 reviewCard 구조에 `bookmarked`, `mine`을 더해 쓴다.
- 다른 기능의 책임:
  - 전문 분야 계산은 RANKING 도메인([FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md))의 책임이다.

## 수용 기준
- AC-FOLLOW-003-01: 비회원도 프로필과 리뷰 목록을 볼 수 있고 `followedByMe=null`이다.
- AC-FOLLOW-003-02: 탈퇴 회원 프로필은 `MEMBER_NOT_FOUND`다.
- AC-FOLLOW-003-03: 프로필의 리뷰 목록에는 공개 리뷰만 나온다.

## 제외 범위
- 프로필에서 팔로워·팔로잉 목록 열기(화면)

## 비고
- 전용 API는 `GET /api/members/{memberId}`, `GET /api/members/{memberId}/reviews`다.
- 화면 설계는 와이어프레임 S11을 따른다.
