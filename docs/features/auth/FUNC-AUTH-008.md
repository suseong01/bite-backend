# FUNC-AUTH-008 MY 프로필 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 조회 |
| 실행 주체 | 회원 |
| 기능 목적 | 로그인한 본인의 프로필 사진, 닉네임, 공개 리뷰 수, 팔로워·팔로잉 수와 계정 정보(이메일, 권한, 비밀번호 보유, 구글 연결 여부)를 보여 준다. 화면은 이 값으로 관리자 메뉴, 비밀번호 변경/설정 버튼, 탈퇴 본인 확인 방식을 정한다. |
| 연결 API | [API-AUTH-009](../../apis/auth/API-AUTH-009.md) |

## 실행 조건
- 시작 조건: MY 화면(S09) 진입, 회원 정보 수정 화면 진입, 로그인·재발급 직후 상단 내비게이션 표시
- 업무 입력: Access Token
- 선행 조건: 로그인 상태
- 종료 조건: 프로필 정보를 돌려주거나 오류를 돌려준다.

## 기본 처리 흐름
1. Access Token의 회원 ID로 `member`를 조회한다.
2. `social_account`에 GOOGLE 행이 있는지 확인한다.
3. 공개 리뷰 수를 센다(`review.member_id=본인`, `status=VISIBLE`).
4. 팔로워 수(`member_follow.following_id=본인`)와 팔로잉 수(`follower_id=본인`)를 상대 회원이 `ACTIVE`인 행만 센다.
5. `profile_image_key`를 전체 URL로 바꾸고, `password_hash` 유무를 `hasPassword`로 바꿔 돌려준다.

## 대체 및 예외 흐름
- 탈퇴 직후: 토큰은 유효하지만 회원이 `WITHDRAWN`이면 `MEMBER_NOT_FOUND`. 프론트는 로그인 상태를 지운다.
- 프로필 사진 없음: `profileImageUrl=null`, 화면이 기본 아바타를 보여 준다.
- 제재 중: 조회는 막지 않는다.

## 데이터 및 상태 처리
- 조회: `member`, `social_account`, `review`, `member_follow`
- 개수는 조회 시점에 바로 센다. 배치 값을 쓰지 않는다.
- 비밀번호 해시 자체는 응답하지 않고 유무만 돌려준다.

## 권한 및 UI 처리
- 본인만 조회한다. 요청에 회원 ID를 받지 않는다.
- `role=ADMIN`이면 관리자 메뉴를 보여 준다.
- `hasPassword=false`면 "비밀번호 변경" 대신 "비밀번호 설정"을, 탈퇴 시 "구글로 본인 확인"을 보여 준다.
- 리뷰 수·팔로워·팔로잉 수를 누르면 각각 내 리뷰 목록, 팔로워·팔로잉 목록으로 이동한다.

## 연관 기능
- 선행: [FUNC-AUTH-003](FUNC-AUTH-003.md) 자체 로그인, [FUNC-AUTH-006](FUNC-AUTH-006.md) 구글 로그인
- 후행: [FUNC-AUTH-009](FUNC-AUTH-009.md) 회원 정보 수정, [FUNC-AUTH-013](FUNC-AUTH-013.md) 프로필 사진 등록·변경·삭제, [FUNC-AUTH-011](FUNC-AUTH-011.md) 회원 탈퇴
- 다른 기능의 책임:
  - 다른 회원의 프로필 조회: FOLLOW 도메인
  - 내 리뷰·찜 목록: MYP 도메인

## 수용 기준
- AC-AUTH-008-01: 로그인 회원은 본인의 닉네임, 이메일, 권한, 리뷰 수, 팔로워·팔로잉 수를 받는다.
- AC-AUTH-008-02: 구글로만 가입한 회원은 `hasPassword=false`, `hasGoogle=true`를 받는다.
- AC-AUTH-008-03: 팔로워가 탈퇴하면 다음 조회부터 팔로워 수에서 빠진다.
- AC-AUTH-008-04: 숨김 처리된 리뷰는 리뷰 수에 포함되지 않는다.
- AC-AUTH-008-05: 탈퇴 직후 남은 토큰으로 조회하면 `MEMBER_NOT_FOUND`를 받는다.

## 제외 범위
- 다른 회원 프로필, 활동 통계(평균 별점, 전문 카테고리) 표시

## 비고
- 탈퇴 회원과의 팔로우 관계는 행이 남아도 세지 않는다.
- 리뷰 수는 공개(`VISIBLE`) 리뷰만 센다. 신고로 숨겨진 리뷰는 빠진다.
- MY에 리뷰어 전문 카테고리(`reviewer_expertise`)를 함께 보여 줄지 확정 필요
