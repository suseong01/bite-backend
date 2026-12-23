# API-AUTH-007 구글 로그인 화면으로 이동하는 API (Spring Security 기본 경로)

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/oauth2/authorization/google` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 302 Found |
| 기능 명세 | [FUNC-AUTH-006](../../features/auth/FUNC-AUTH-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 브라우저를 구글 인증 화면으로 `302` 이동시킨다. Spring Security OAuth2 Client 기본 경로이며 JSON 응답은 없다 |
| 쓰는 곳 | 로그인·회원가입 화면(S10)의 "구글로 시작하기" 버튼. `window.location.href`로 이동하고 axios로 호출하지 않는다 |

## Headers
없음

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
`302 Found`. `Location` 헤더가 구글 인증 주소(`accounts.google.com/o/oauth2/v2/auth?...`)이며 `client_id`, `redirect_uri=/login/oauth2/code/google`, `scope=openid profile email`, `state`를 담는다. JSON 본문 없음.

### 예시
```javascript
HTTP/1.1 302 Found
Location: https://accounts.google.com/o/oauth2/v2/auth?response_type=code&client_id=...&scope=openid%20profile%20email&state=...&redirect_uri=https://bite.example/login/oauth2/code/google
```

## 에러 응답
- 없음
- OAuth 실패는 JSON이 아니라 로그인 화면으로의 302와 `errorCode` 쿼리 파라미터로 전달하며, 실패는 콜백([API-AUTH-008](API-AUTH-008.md))에서 처리한다

## 비고
- `state`는 서버 세션(또는 쿠키 기반 저장소)에 보관하고 콜백에서 비교해 CSRF를 막는다(Spring Security 기본 동작).
- 이미 로그인한 상태에서 눌러도 새로 인증한다. 기존 Access Token은 프론트가 지운다.
- 구글 프로필 사진은 가져오지 않으므로 `scope`에 추가 권한을 요청하지 않는다.
