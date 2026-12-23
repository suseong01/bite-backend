# API-AUTH-008 구글 인증 결과를 받아 회원 생성·연결 후 Refresh 쿠키를 심고 화면으로 이동하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/login/oauth2/code/google` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 302 Found |
| 기능 명세 | [FUNC-AUTH-006](../../features/auth/FUNC-AUTH-006.md), [FUNC-AUTH-007](../../features/auth/FUNC-AUTH-007.md), [FUNC-AUTH-011](../../features/auth/FUNC-AUTH-011.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 구글이 돌려준 인가 코드로 사용자 정보(sub, email, email_verified, name)를 확인한다. 연결된 계정이 있으면 로그인, 없고 같은 이메일의 자체 계정이 있으면 연결(계정 통합), 둘 다 없으면 비밀번호 없이 자동 가입한다. Refresh 쿠키를 심고 화면으로 이동시킨다 |
| 쓰는 곳 | 구글 인증 후 구글이 브라우저를 보내는 주소. 프론트가 직접 부르지 않는다 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- | --- |
| `code` | Query | String | X | 구글이 준 인가 코드. 성공 시 있음 |
| `state` | Query | String | O | 시작 요청([API-AUTH-007](API-AUTH-007.md)) 때 붙인 값. 저장값과 다르면 실패 |
| `error` | Query | String | X | 사용자가 취소하면 `access_denied` |

### Body
없음

## Response
### 응답 필드
- 성공: `302 Found`, `Location: /oauth/callback`. `Set-Cookie`로 Refresh Token을 심는다. 화면은 이어서 `POST /api/auth/refresh`([API-AUTH-005](API-AUTH-005.md))로 Access Token을 받는다. URL에는 토큰을 싣지 않는다.
- 실패: `302 Found`, `Location: /login?errorCode={코드}`.

### 처리 순서
1. `error`가 있으면 `GOOGLE_AUTH_DENIED`, `state`가 다르면 `INVALID_OAUTH_STATE`로 실패 이동한다.
2. 인가 코드를 토큰으로 바꾸고 사용자 정보를 받는다. 실패하면 `GOOGLE_AUTH_FAILED`.
3. `social_account(provider=GOOGLE, provider_user_id=sub)`가 있으면 그 회원으로 로그인한다.
4. 없으면 `member.email = 구글 email`인 활성 회원을 찾는다. 있으면 `email_verified = true`일 때만 `social_account`를 추가해 연결하고, 아니면 `GOOGLE_EMAIL_NOT_VERIFIED`로 실패한다. 그 회원에 이미 다른 GOOGLE `social_account`가 있으면 연결하지 않고 `GOOGLE_AUTH_FAILED`로 실패한다.
5. 둘 다 없으면 `member`(`password_hash = null`)와 `social_account`를 한 트랜잭션으로 만든다.
6. 제재 중이면 `MEMBER_SANCTIONED`로 실패한다. 아니면 `refresh_token` 행을 만들고 쿠키를 심는다.
7. **재인증 분기**: `state`에 `purpose=reauth`가 담겨 있으면([API-AUTH-012](API-AUTH-012.md)에서 시작) 2단계 뒤 3~6단계를 건너뛴다. 가입·연결·Refresh 쿠키 발급 없이 `bite_reauth` 쿠키(구글 `sub`, 5분, `Path=/api/auth`)만 심고 `/oauth/reauth-callback`으로 이동한다. 실패하면 `/oauth/reauth-callback?errorCode={코드}`로 이동한다.

### 예시
```javascript
HTTP/1.1 302 Found
Location: https://bite.example/oauth/callback
Set-Cookie: refreshToken=...; HttpOnly; Secure; SameSite=Lax; Path=/api/auth; Max-Age=1209600
```

```javascript
HTTP/1.1 302 Found
Location: https://bite.example/login?errorCode=GOOGLE_AUTH_DENIED
```

## 에러 응답
아래 코드는 JSON이 아니라 `errorCode` 쿼리 파라미터로 전달된다.

- `GOOGLE_AUTH_DENIED`: 사용자가 취소·거절
- `INVALID_OAUTH_STATE`: `state` 누락·불일치
- `GOOGLE_AUTH_FAILED`: 토큰 교환·사용자 정보 조회 실패
- `GOOGLE_EMAIL_NOT_VERIFIED`: 같은 이메일의 자체 계정이 있으나 구글 이메일이 인증되지 않아 연결 불가
- `MEMBER_SANCTIONED`: 제재 기간 중인 회원

## 비고
- 자동 가입 닉네임은 구글 `name`을 2~30자로 자르고, 중복이면 뒤에 숫자 4자리를 붙여 만든다. 이후 MY에서 바꿀 수 있다.
- 구글 프로필 사진은 가져오지 않는다(`profile_image_key = null`, 기본 아바타).
- 탈퇴 회원은 이메일이 익명화되고 `social_account`가 삭제되므로 같은 구글 계정으로 오면 새 회원으로 가입된다.
- 구글 원본 오류 설명·인가 코드·토큰은 리다이렉트 URL과 로그에 남기지 않는다.
