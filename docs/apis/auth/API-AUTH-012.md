# API-AUTH-012 구글 가입자의 탈퇴 전 본인 확인을 위해 구글 재로그인으로 이동하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/oauth2/authorization/google?purpose=reauth` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 302 Found |
| 기능 명세 | [FUNC-AUTH-011](../../features/auth/FUNC-AUTH-011.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 구글 로그인 화면으로 보내 계정을 다시 고르게(`prompt=login`) 해 본인 확인을 시작한다. 구글 인증이 끝나면 콜백([API-AUTH-008](API-AUTH-008.md))이 `purpose=reauth`를 보고 재인증 쿠키를 심은 뒤 프론트 `/oauth/reauth-callback`으로 보낸다 |
| 쓰는 곳 | 비밀번호가 없는(구글로만 가입한) 회원의 탈퇴 확인 화면(S09)에서 "구글로 본인 확인" 버튼 |

## Headers
없음. 브라우저 주소 이동(`window.location`)이라 Authorization 헤더를 실을 수 없다. 이 단계에서는 로그인 회원을 확인하지 않고, 로그인 회원과 구글 계정이 같은 사람인지는 [API-AUTH-013](API-AUTH-013.md)에서 Access Token으로 확인한다.

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `purpose` | Query | String | O | `reauth`만 허용. 그 밖의 값이나 생략은 일반 로그인([API-AUTH-007](API-AUTH-007.md))으로 처리 | 재인증 목적 표시. OAuth `state`에 담겨 콜백까지 전달된다 |

### Body
없음

## Response
### 응답 필드
`302 Found`, JSON 본문 없음.

| 단계 | 이동 위치 | 설명 |
| --- | --- | --- |
| 1 | `https://accounts.google.com/o/oauth2/v2/auth?...&prompt=login&state=...` | 서버가 `state`(위조 방지 값 + `purpose=reauth`)를 만들어 세션 쿠키에 보관하고 구글로 보낸다 |
| 2 | `/login/oauth2/code/google?code=...&state=...` | 구글 인증 후 돌아오는 콜백. `state`를 검증하고 구글 `sub`를 얻는다 |
| 3-성공 | 프론트 `/oauth/reauth-callback` | `bite_reauth` 쿠키를 심고 이동 |
| 3-실패 | 프론트 `/oauth/reauth-callback?errorCode={코드}` | 쿠키를 심지 않고 이동 |

성공 시 심는 쿠키

| 이름 | 값 | 속성 |
| --- | --- | --- |
| `bite_reauth` | 서버 서명 값(구글 `sub`, `purpose=reauth`, 발급 시각) | HttpOnly, Secure, SameSite=Lax, `Path=/api/auth`, Max-Age=300(5분) |

## 에러 응답
이 API는 JSON 대신 `errorCode` 쿼리 파라미터로 코드를 전달한다.

- `GOOGLE_AUTH_DENIED`: 구글 화면에서 사용자가 취소함
- `INVALID_OAUTH_STATE`: `state`가 없거나 맞지 않음, 만료됨
- `GOOGLE_AUTH_FAILED`: 구글 토큰 교환 또는 사용자 정보 조회 실패

## 비고
- 로그인 회원과 다른 구글 계정으로 인증해도 이 단계에서는 실패시키지 않는다. 쿠키에는 인증한 구글 `sub`만 담기고, [API-AUTH-013](API-AUTH-013.md)이 `social_account`와 대조해 `REAUTH_REQUIRED`를 준다.
- 재인증 콜백은 회원 가입, 로그인, Refresh 쿠키 발급을 하지 않는다. 기존 로그인 상태는 그대로 둔다.
- 쿠키 Path를 `/api/auth`로 둬서 재인증 토큰 교환 요청에만 실리게 한다.
- `prompt=login`으로 구글 세션이 남아 있어도 다시 로그인하게 해, 자리를 비운 사이 다른 사람이 탈퇴시키는 일을 막는다.
