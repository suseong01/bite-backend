# FUNC-AUTH-007 계정 통합

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 자동 처리 |
| 실행 주체 | 비회원 |
| 기능 목적 | 구글 로그인 중, 구글 계정은 처음이지만 같은 이메일로 가입한 자체 계정이 있으면 새 회원을 만들지 않고 그 계정에 구글 계정을 연결한다. 한 사람이 계정을 두 개 갖게 되는 일을 막는다. 구글이 이메일 소유를 확인한 경우에만 연결한다. |
| 연결 API | [API-AUTH-008](../../apis/auth/API-AUTH-008.md) |

## 실행 조건
- 시작 조건: [FUNC-AUTH-006](FUNC-AUTH-006.md) 3단계에서 `social_account`를 찾지 못했을 때 자동으로 실행된다.
- 업무 입력: 구글 `sub`, `email`, `email_verified`
- 선행 조건: 구글 인증과 `state` 검증이 끝난 상태
- 종료 조건: 기존 회원에 `social_account`가 추가되어 로그인이 이어지거나, 연결할 회원이 없어 자동 가입으로 넘어가거나, 오류로 끝난다.

## 기본 처리 흐름
1. 구글 이메일을 소문자로 바꿔 `member.email`이 같은 `ACTIVE` 회원을 찾는다.
2. 없으면 이 기능을 끝내고 구글 로그인의 자동 가입 단계로 넘긴다.
3. 있으면 `email_verified=true`인지 확인한다.
4. 그 회원에 `social_account(provider=GOOGLE, provider_user_id=sub)`를 추가한다.
5. 구글 로그인의 제재 확인·Refresh 발급 단계로 이어간다. 회원의 닉네임·비밀번호·프로필은 바꾸지 않는다.

## 대체 및 예외 흐름
- 이메일 미인증: `email_verified=false`면 연결하지 않고 `GOOGLE_EMAIL_NOT_VERIFIED`로 끝낸다. 새 회원도 만들지 않는다(같은 이메일 중복 방지).
- 이미 다른 구글 계정이 연결됨: 그 회원에 GOOGLE `social_account`가 이미 있으면(구글 이메일이 바뀐 경우 등) 연결하지 않고 `GOOGLE_AUTH_FAILED`로 끝낸다.
- 동시 요청: 같은 `sub`로 두 요청이 겹치면 `social_account`의 UNIQUE(`provider`, `provider_user_id`)로 하나만 성공하고, 다른 요청은 다시 조회해 그 회원으로 로그인한다.
- 제재 중인 회원: 연결은 저장하고 로그인은 `MEMBER_SANCTIONED`로 막는다.

## 데이터 및 상태 처리
- 조회: `member`, `social_account`
- 저장: `social_account`(`member_id`, `provider=GOOGLE`, `provider_user_id`) 1행
- `member.password_hash`는 그대로 둔다. 통합 후 이 회원은 이메일·구글 로그인을 모두 쓸 수 있다.

## 권한 및 UI 처리
- 사용자 확인 단계 없이 자동으로 연결한다(구글이 이메일 소유를 확인했기 때문).
- 오류 시 로그인 화면이 `errorCode`에 맞는 안내를 보여 준다. 미인증이면 "이메일로 로그인해 주세요"를 안내한다.
- 연결 결과는 MY의 `hasGoogle`로 확인할 수 있다.

## 연관 기능
- 선행: [FUNC-AUTH-006](FUNC-AUTH-006.md) 구글 로그인
- 후행: [FUNC-AUTH-004](FUNC-AUTH-004.md) 토큰 재발급
- 결합 API: [API-AUTH-008](../../apis/auth/API-AUTH-008.md) 처리 순서 4단계
- 다른 기능의 책임:
  - 구글 전용 회원의 이메일 로그인 추가: [FUNC-AUTH-010](FUNC-AUTH-010.md)

## 수용 기준
- AC-AUTH-007-01: 자체 계정과 같은 이메일(인증됨)의 구글 계정으로 처음 로그인하면 새 회원 없이 기존 회원에 `social_account`가 생기고 로그인된다.
- AC-AUTH-007-02: 통합 후 이메일·비밀번호 로그인도 그대로 된다.
- AC-AUTH-007-03: 구글 이메일이 미인증이면 `GOOGLE_EMAIL_NOT_VERIFIED`로 끝나고 회원·연결이 생기지 않는다.
- AC-AUTH-007-04: 이미 다른 구글 계정이 연결된 회원에는 두 번째 구글 계정이 연결되지 않는다.
- AC-AUTH-007-05: 같은 구글 계정으로 동시에 두 번 로그인해도 `social_account`는 1행이다.

## 제외 범위
- 구글 계정 연결 해제, 서로 다른 이메일 계정 병합, 사용자의 수동 계정 연결

## 비고
- 연결 기준은 이메일 일치 + 구글 `email_verified=true`다.
- 한 회원에 구글 계정은 하나만 연결한다.
- 연결 해제는 제공하지 않는다.
- 통합 사실을 이메일 등으로 알릴지 확정 필요
