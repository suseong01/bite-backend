# FUNC-AUTH-006 구글 로그인

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 비회원 |
| 기능 목적 | 구글 OAuth 2.0으로 본인을 확인해 로그인한다. 처음 오는 구글 계정이면 비밀번호 없는 회원을 자동으로 만든다. 같은 이메일의 자체 계정이 있으면 [FUNC-AUTH-007](FUNC-AUTH-007.md)로 연결한다. 토큰은 URL에 싣지 않고 Refresh 쿠키만 심은 뒤 재발급으로 Access Token을 받는다. |
| 연결 API | [API-AUTH-007](../../apis/auth/API-AUTH-007.md), [API-AUTH-008](../../apis/auth/API-AUTH-008.md) |

## 실행 조건
- 시작 조건: 로그인·회원가입 화면(S10)에서 "구글로 계속하기"를 누른다.
- 업무 입력: 구글이 돌려주는 인가 코드와 `state`, 구글 사용자 정보(`sub`, `email`, `email_verified`, `name`)
- 선행 조건: 서버에 구글 클라이언트 ID·시크릿·리다이렉트 URI가 설정되어 있다.
- 종료 조건: Refresh 쿠키를 받고 `/oauth/callback`으로 이동하거나, `/login?errorCode=...`로 이동한다.

## 기본 처리 흐름
1. 브라우저를 `/oauth2/authorization/google`로 보낸다. 서버는 `state`를 만들어 보관하고 구글 인증 화면으로 보낸다.
2. 구글 인증 후 `/login/oauth2/code/google`로 돌아오면 `state`를 검증하고 인가 코드를 토큰으로 바꿔 사용자 정보를 받는다.
3. `social_account(provider=GOOGLE, provider_user_id=sub)`가 있으면 그 회원으로 로그인한다.
4. 없고 같은 이메일의 `ACTIVE` 회원이 있으면 계정 통합을 한다.
5. 둘 다 없으면 `member`(`password_hash=NULL`, 닉네임 자동 생성)와 `social_account`를 한 트랜잭션으로 만든다.
6. 제재 중인지 확인한다.
7. `refresh_token` 행을 만들고 Refresh 쿠키를 심어 프론트 `/oauth/callback`으로 302 이동한다.
8. 프론트는 [FUNC-AUTH-004](FUNC-AUTH-004.md)로 Access Token을 받고, 로그인 전 화면 또는 홈으로 이동한다.

## 대체 및 예외 흐름
- 사용자 취소: `GOOGLE_AUTH_DENIED`
- state 오류: 없음·불일치·만료는 `INVALID_OAUTH_STATE`
- 구글 통신 실패: `GOOGLE_AUTH_FAILED`
- 이메일 미인증 계정 통합 시도: `GOOGLE_EMAIL_NOT_VERIFIED`
- 제재 중: `MEMBER_SANCTIONED`. Refresh를 만들지 않는다.
- 모든 오류는 JSON이 아니라 `/login?errorCode={코드}` 이동으로 전달한다.
- 자동 닉네임 중복: 구글 `name`을 2~30자로 자르고, 중복이면 뒤에 숫자 4자리를 붙여 다시 시도한다.

## 데이터 및 상태 처리
- 조회: `social_account`, `member`, `member_sanction`
- 저장: 신규 시 `member`(`role=USER`, `status=ACTIVE`, `profile_image_key=NULL`)와 `social_account`(`provider=GOOGLE`, `provider_user_id=sub`), 매번 `refresh_token` 1행
- 구글 프로필 사진은 가져오지 않는다.
- 구글 인가 코드·토큰·오류 원문은 URL과 로그에 남기지 않는다.

## 권한 및 UI 처리
- 인증 없이 시작한다.
- `/oauth/callback` 화면은 재발급이 끝날 때까지 로딩을 보여 준다.
- 로그인 화면은 `errorCode`를 읽어 안내 문구를 보여 준다(취소는 문구 없이 그대로 둠).
- 자동 가입된 회원에게는 첫 로그인 후 닉네임을 바꿀 수 있다는 안내를 보여 준다.

## 연관 기능
- 연계: [FUNC-AUTH-007](FUNC-AUTH-007.md) 계정 통합
- 후행: [FUNC-AUTH-004](FUNC-AUTH-004.md) 토큰 재발급, [FUNC-AUTH-010](FUNC-AUTH-010.md) 소셜 가입자 비밀번호 설정
- 결합 API: [API-AUTH-007](../../apis/auth/API-AUTH-007.md), [API-AUTH-008](../../apis/auth/API-AUTH-008.md), [API-AUTH-005](../../apis/auth/API-AUTH-005.md)
- 다른 기능의 책임:
  - 탈퇴 전 구글 재인증: [FUNC-AUTH-011](FUNC-AUTH-011.md)

## 수용 기준
- AC-AUTH-006-01: 처음 오는 구글 계정은 비밀번호 없는 회원과 `social_account`가 함께 생성되고 로그인된다.
- AC-AUTH-006-02: 이미 연결된 구글 계정은 새 회원을 만들지 않고 같은 회원으로 로그인된다.
- AC-AUTH-006-03: 콜백 이동 URL에 토큰이나 인가 코드가 들어 있지 않다.
- AC-AUTH-006-04: 사용자가 취소하면 `/login?errorCode=GOOGLE_AUTH_DENIED`로 돌아온다.
- AC-AUTH-006-05: `state`를 바꾼 요청은 `INVALID_OAUTH_STATE`로 실패한다.
- AC-AUTH-006-06: 제재 중인 회원은 `MEMBER_SANCTIONED`로 돌아오고 Refresh가 생기지 않는다.
- AC-AUTH-006-07: 자동 생성 닉네임이 겹쳐도 가입이 실패하지 않는다.

## 제외 범위
- 카카오·네이버 등 다른 소셜 로그인, 구글 프로필 사진 가져오기, 구글 계정 연결 해제

## 비고
- 소셜 제공자는 구글 하나다.
- 콜백 응답에 토큰을 싣지 않는다. Refresh 쿠키 → 재발급 순서로 Access Token을 받는다.
- 구글 경로는 `/api` 접두사를 쓰지 않는다(Spring Security 기본 경로).
- 탈퇴 회원은 `social_account`가 지워져 같은 구글 계정으로 오면 새 회원이 된다.
- 구글 계정 연결 해제(비밀번호 설정 후) 제공 여부 확정 필요
