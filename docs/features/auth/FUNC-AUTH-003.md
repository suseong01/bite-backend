# FUNC-AUTH-003 자체 로그인

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 비회원 |
| 기능 목적 | 이메일과 비밀번호를 확인하고 Access Token(30분)과 Refresh Token(14일)을 발급한다. Access Token은 응답 본문으로, Refresh Token은 HttpOnly 쿠키로 준다. |
| 연결 API | [API-AUTH-004](../../apis/auth/API-AUTH-004.md) |

## 실행 조건
- 시작 조건: 로그인 화면(S10)에서 "로그인"을 누른다. 로그인이 필요한 동작을 하다 로그인 화면으로 온 경우도 같다.
- 업무 입력: 이메일, 비밀번호
- 선행 조건: 비밀번호가 있는 `ACTIVE` 회원이어야 한다.
- 종료 조건: 토큰이 발급되거나, 로그인 실패·제재 오류를 돌려준다.

## 기본 처리 흐름
1. 이메일을 소문자로 바꿔 `member`를 찾는다.
2. 회원이 없거나 `WITHDRAWN`이거나 `password_hash`가 없으면 로그인 실패로 처리한다.
3. BCrypt로 비밀번호를 비교한다.
4. 비밀번호가 맞으면 제재 중인지 확인한다(`member_sanction`에 `start_at ≤ 현재 < end_at`, `released_at IS NULL`인 행).
5. Access Token(회원 ID, 권한, 30분)을 만든다.
6. Refresh Token 원문을 만들고 SHA-256 해시를 `refresh_token`에 저장한다(`expires_at` = 14일 뒤).
7. Access Token과 회원 요약(`memberId`, `nickname`, `profileImageUrl`, `role`)을 돌려주고 Refresh 쿠키를 심는다.

## 대체 및 예외 흐름
- 로그인 실패: 없는 이메일, 비밀번호 불일치, 비밀번호 없는 구글 전용 회원, 탈퇴 회원은 모두 `LOGIN_FAILED`. 어느 경우인지 구분해 알리지 않는다.
- 제재 중: 비밀번호가 맞은 뒤에만 `MEMBER_SANCTIONED`를 준다. 토큰을 만들지 않는다.
- 입력 오류: 이메일 형식 오류·빈 값은 `INVALID_INPUT`.

## 데이터 및 상태 처리
- 조회: `member`, `member_sanction`
- 저장: `refresh_token`(`member_id`, `token_hash`, `expires_at`) 1행. 기기마다 행이 생기고 기존 행은 그대로 둔다.
- 쿠키: `refreshToken`, HttpOnly, Secure, SameSite=Lax, `Path=/api/auth`, Max-Age 14일
- 비밀번호·토큰 원문은 로그에 남기지 않는다.

## 권한 및 UI 처리
- 인증 없이 호출한다.
- 프론트는 Access Token을 Pinia 메모리에만 두고 localStorage에 저장하지 않는다.
- 성공하면 로그인 전에 보던 화면, 없으면 홈으로 이동한다.
- 실패 문구는 "이메일 또는 비밀번호가 맞지 않아요" 하나로 보여 준다. 제재 중이면 제재 안내를 보여 준다.
- 구글 전용 회원을 위해 로그인 화면에 "구글로 로그인"을 함께 둔다.

## 연관 기능
- 선행: [FUNC-AUTH-001](FUNC-AUTH-001.md) 자체 회원가입
- 후행: [FUNC-AUTH-004](FUNC-AUTH-004.md) 토큰 재발급, [FUNC-AUTH-005](FUNC-AUTH-005.md) 로그아웃
- 다른 기능의 책임:
  - 구글 로그인: [FUNC-AUTH-006](FUNC-AUTH-006.md)
  - 제재 등록·해제: ADMIN 도메인 회원 제재 기능
  - 요청별 토큰 검증: [FUNC-AUTH-012](FUNC-AUTH-012.md)

## 수용 기준
- AC-AUTH-003-01: 맞는 이메일·비밀번호로 로그인하면 `expiresIn=1800`인 Access Token과 Refresh 쿠키를 받는다.
- AC-AUTH-003-02: 틀린 비밀번호, 없는 이메일, 구글 전용 회원, 탈퇴 회원은 모두 같은 `LOGIN_FAILED`를 받는다.
- AC-AUTH-003-03: 제재 중인 회원은 비밀번호가 맞아도 `MEMBER_SANCTIONED`를 받고 `refresh_token` 행이 생기지 않는다.
- AC-AUTH-003-04: `refresh_token.token_hash`에는 원문이 아니라 해시가 저장된다.
- AC-AUTH-003-05: 두 기기에서 로그인하면 Refresh 행이 2개가 되고 둘 다 재발급에 쓸 수 있다.

## 제외 범위
- 로그인 실패 횟수 잠금, 자동 로그인 체크박스, 2단계 인증, 비밀번호 찾기(이메일 발송)

## 비고
- 여러 기기 동시 로그인을 허용한다.
- Refresh Token은 해시만 저장해 DB가 새도 토큰을 재사용할 수 없게 한다.
- 쿠키 Path를 `/api/auth`로 좁혀 다른 API 요청에 Refresh 쿠키가 실리지 않게 한다.
- 비밀번호 찾기 제공 여부 확정 필요
- 로그인 시도 횟수 제한(IP·계정 단위) 기준 확정 필요
