# API-AUTH-005 Refresh Token 쿠키로 Access Token을 다시 받는 API (Refresh도 새로 발급)

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/auth/refresh` |
| Method | POST |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-004](../../features/auth/FUNC-AUTH-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | Refresh Token 쿠키를 확인해 새 Access Token을 주고, Refresh Token도 새로 발급한다(회전). 사용한 Refresh는 폐기한다 |
| 쓰는 곳 | axios 인터셉터(`401 TOKEN_EXPIRED`를 받으면 자동 호출 후 원래 요청 1회 재시도), 구글 로그인 직후 `/oauth/callback` 화면, 새로고침 후 로그인 상태 복구 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Cookie | `refreshToken={REFRESH_TOKEN}` | O | 브라우저가 자동으로 보냄(`withCredentials: true`). 쿠키 경로는 `/api/auth` |

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `accessToken` | String | O | 새 Access Token | - |
| `expiresIn` | Number | O | 유효 시간(초). `1800` | - |
| `member` | Object | O | `{ memberId, nickname, profileImageUrl, role }`. [API-AUTH-004](API-AUTH-004.md)와 같은 형식 | `member` |

응답 헤더: 새 Refresh Token을 `Set-Cookie`로 다시 심는다. DB에서는 사용한 행의 `refresh_token.revoked_at`을 기록하고 새 행을 추가한다.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "expiresIn": 1800,
    "member": {
      "memberId": 7,
      "nickname": "라멘러버",
      "profileImageUrl": "https://cdn.bite.example/profiles/7/2b1c.webp",
      "role": "USER"
    }
  }
}
```

## 에러 응답
- `REFRESH_EXPIRED`: 쿠키 없음, 해시가 DB에 없음, 만료(`expires_at` 지남), 폐기됨(`revoked_at` 있음), 탈퇴 회원. 프론트는 메모리 토큰을 지우고 로그인 화면으로 보낸다
- `MEMBER_SANCTIONED`: 제재 기간 중인 회원. 이때 해당 Refresh도 폐기한다

## 비고
- 이미 폐기된 Refresh가 다시 들어오면 탈취로 보고 그 회원의 유효한 Refresh를 모두 폐기한 뒤 `REFRESH_EXPIRED`로 응답한다.
- 여러 탭이 동시에 재발급을 요청하면 먼저 처리된 요청만 성공한다. 프론트는 재발급 요청을 하나로 묶어(진행 중 Promise 공유) 보낸다.
- 회전된 새 Refresh의 만료는 발급 시점부터 다시 14일이다.
