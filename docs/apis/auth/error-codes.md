# auth 에러 코드

> auth 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/auth/exception/AuthErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `REFRESH_EXPIRED` | 401 | 다시 로그인해 주세요. | Refresh Token이 만료·폐기됨, 쿠키 없음 | [API-AUTH-005](API-AUTH-005.md) |
| `LOGIN_FAILED` | 401 | 이메일 또는 비밀번호가 올바르지 않습니다. | 로그인·비밀번호 확인 불일치. 어느 쪽이 틀렸는지 알리지 않는다. | [API-AUTH-004](API-AUTH-004.md), [API-AUTH-011](API-AUTH-011.md), [API-AUTH-014](API-AUTH-014.md) |
| `REAUTH_REQUIRED` | 401 | 본인 확인이 필요합니다. | 재인증 토큰이 없거나 만료됨(구글 가입자 탈퇴) | [API-AUTH-013](API-AUTH-013.md), [API-AUTH-014](API-AUTH-014.md) |
| `MEMBER_NOT_FOUND` | 404 | 회원을 찾을 수 없습니다. | 없거나 탈퇴한 회원 | [API-AUTH-009](API-AUTH-009.md), [API-AUTH-010](API-AUTH-010.md), [API-AUTH-011](API-AUTH-011.md), [API-AUTH-014](API-AUTH-014.md), [API-AUTH-015](API-AUTH-015.md), [API-AUTH-016](API-AUTH-016.md) |
| `EMAIL_DUPLICATE` | 409 | 이미 사용 중인 이메일입니다. | 가입 시 이메일 중복 | [API-AUTH-001](API-AUTH-001.md) |
| `NICKNAME_DUPLICATE` | 409 | 이미 사용 중인 닉네임입니다. | 가입·수정 시 닉네임 중복 | [API-AUTH-001](API-AUTH-001.md), [API-AUTH-010](API-AUTH-010.md) |

## 구글 OAuth 실패
- OAuth 실패는 JSON으로 응답하지 않는다. `302`로 화면을 이동하고, 쿼리 파라미터 `errorCode`에 코드를 담는다. 로그인([API-AUTH-008](API-AUTH-008.md))은 로그인 화면으로, 탈퇴 재인증([API-AUTH-012](API-AUTH-012.md))은 재인증 콜백 화면(`/oauth/reauth-callback`)으로 이동한다.
- 원본 구글 오류 설명·인가 코드·토큰은 전달하지 않는다.
- 쓰는 코드: 아래 OAuth 전용 코드, 그리고 로그인에서 제재 중인 회원이면 `MEMBER_SANCTIONED`.

| 코드 | 메시지 | 언제 |
| --- | --- | --- |
| `GOOGLE_AUTH_DENIED` | 구글 인증이 취소되거나 거절되었습니다. 다시 로그인해주세요. | 구글이 `access_denied`를 반환함 ([API-AUTH-008](API-AUTH-008.md), [API-AUTH-012](API-AUTH-012.md)) |
| `INVALID_OAUTH_STATE` | 로그인 요청이 만료되었거나 유효하지 않습니다. 다시 로그인해주세요. | `state` 누락·불일치 ([API-AUTH-008](API-AUTH-008.md), [API-AUTH-012](API-AUTH-012.md)) |
| `GOOGLE_AUTH_FAILED` | 구글 인증을 완료하지 못했습니다. 다시 로그인해주세요. | 토큰 교환·사용자 정보 조회 실패 등 외부 인증 처리 실패 ([API-AUTH-008](API-AUTH-008.md), [API-AUTH-012](API-AUTH-012.md)) |
| `GOOGLE_EMAIL_NOT_VERIFIED` | 구글 계정의 이메일 인증이 필요합니다. | 구글 `email_verified`가 false라 같은 이메일의 자체 계정과 연결할 수 없음 ([API-AUTH-008](API-AUTH-008.md)) |
