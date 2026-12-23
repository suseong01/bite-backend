# FUNC-AUTH-010 소셜 가입자 비밀번호 설정

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 구글로만 가입해 비밀번호가 없는 회원이 비밀번호를 처음 설정해, 구글 없이 이메일·비밀번호로도 로그인할 수 있게 한다. 현재 비밀번호 확인 없이 설정하며, 설정 후에는 일반 비밀번호 변경 규칙을 따른다. |
| 연결 API | [API-AUTH-011](../../apis/auth/API-AUTH-011.md) |

## 실행 조건
- 시작 조건: 회원 정보 수정 화면(S09)에서 "비밀번호 설정"을 누른다(`hasPassword=false`일 때만 보임).
- 업무 입력: 새 비밀번호(8~64자, 영문·숫자 각 1자 이상)
- 선행 조건: 로그인 상태이고 `member.password_hash IS NULL`
- 종료 조건: 비밀번호가 저장되거나 오류를 돌려준다.

## 기본 처리 흐름
1. Access Token의 회원을 조회해 `password_hash`가 비어 있는지 확인한다.
2. 새 비밀번호 규칙을 검증한다. 요청에 `currentPassword`가 있어도 무시한다.
3. BCrypt 해시를 `member.password_hash`에 저장한다.
4. 이 회원의 모든 `refresh_token`에 `revoked_at`을 기록한다(비밀번호 변경과 같은 규칙).
5. 성공을 돌려준다. 이후 이메일 로그인과 구글 로그인을 모두 쓸 수 있다.

## 대체 및 예외 흐름
- 규칙 위반: `INVALID_INPUT`
- 이미 비밀번호가 있음: 1단계에서 비밀번호 변경 흐름([FUNC-AUTH-009](FUNC-AUTH-009.md))으로 처리되어 `currentPassword`가 필요하다. 없으면 `INVALID_INPUT`.
- 동시 설정: 두 요청이 겹치면 `UPDATE ... WHERE password_hash IS NULL` 조건으로 하나만 첫 설정으로 처리되고, 다른 요청은 다시 조회해 비밀번호 변경 규칙을 적용한다.

## 데이터 및 상태 처리
- 변경: `member.password_hash`, 이 회원의 `refresh_token.revoked_at`
- `social_account`는 그대로 둔다.
- 설정 후 [FUNC-AUTH-008](FUNC-AUTH-008.md)의 `hasPassword`가 `true`가 된다.

## 권한 및 UI 처리
- 본인만 설정한다.
- 입력란은 새 비밀번호와 확인용 재입력 2개다(재입력 일치는 화면에서 검사).
- 성공 시 "이제 이메일로도 로그인할 수 있어요"를 안내하고, 버튼을 "비밀번호 변경"으로 바꾼다.

## 연관 기능
- 선행: [FUNC-AUTH-006](FUNC-AUTH-006.md) 구글 로그인
- 후행: [FUNC-AUTH-003](FUNC-AUTH-003.md) 자체 로그인
- 다른 기능의 책임:
  - 비밀번호가 있는 회원의 변경: [FUNC-AUTH-009](FUNC-AUTH-009.md)

## 수용 기준
- AC-AUTH-010-01: 비밀번호 없는 회원이 규칙에 맞는 비밀번호를 설정하면 저장되고 `hasPassword=true`가 된다.
- AC-AUTH-010-02: 설정 후 같은 이메일·새 비밀번호로 자체 로그인이 된다.
- AC-AUTH-010-03: 설정 후에도 구글 로그인이 그대로 된다.
- AC-AUTH-010-04: 이미 비밀번호가 있는 회원은 현재 비밀번호 없이 바꿀 수 없다.

## 제외 범위
- 구글 연결 해제, 비밀번호 삭제(구글 전용으로 되돌리기)

## 비고
- 첫 설정은 로그인 상태(Access Token)만으로 허용한다.
- 비밀번호 변경과 같은 API(PUT `/api/me/password`)를 쓰고 서버가 `password_hash` 유무로 분기한다.
- 첫 설정 전에 구글 재인증을 추가로 요구할지 확정 필요
