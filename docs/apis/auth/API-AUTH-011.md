# API-AUTH-011 비밀번호를 변경하거나(자체 가입자), 처음 설정하는(구글 가입자) API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/password` |
| Method | PUT |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-009](../../features/auth/FUNC-AUTH-009.md), [FUNC-AUTH-010](../../features/auth/FUNC-AUTH-010.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 비밀번호가 있는 회원은 현재 비밀번호를 확인한 뒤 새 비밀번호로 바꾼다. 구글로만 가입해 비밀번호가 없는 회원은 현재 비밀번호 없이 새 비밀번호를 설정해 이메일 로그인도 쓸 수 있게 한다 |
| 쓰는 곳 | MY 회원 정보 수정 화면(S09)의 "비밀번호 변경" 또는 "비밀번호 설정"(`hasPassword=false`일 때) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `currentPassword` | String | 조건부 | 비밀번호가 있는 회원은 필수. 없는 회원이 보내면 무시 | 현재 비밀번호 |
| `newPassword` | String | O | 8~64자, 영문과 숫자를 각각 1자 이상 포함. 현재 비밀번호와 같으면 안 됨 | 새 비밀번호 |

비밀번호 변경 예시

```json
{
  "currentPassword": "bite1234",
  "newPassword": "newbite5678"
}
```

구글 가입자의 첫 설정 예시

```json
{
  "newPassword": "newbite5678"
}
```

## Response
### 응답 필드
없음 (`data: null`). DB: `member.password_hash` 갱신, 이 회원의 모든 `refresh_token.revoked_at` 기록

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null
}
```

## 에러 응답
- `INVALID_INPUT`: 새 비밀번호 규칙 위반, 새 비밀번호가 현재와 같음, 비밀번호가 있는 회원이 `currentPassword`를 빠뜨림
- `LOGIN_FAILED`: 현재 비밀번호가 맞지 않음

## 비고
- 비밀번호를 바꾸거나 처음 설정하면 다른 기기의 Refresh Token을 모두 폐기한다. 이 요청에는 Refresh 쿠키가 실리지 않아(`Path=/api/auth`) 기기를 구분할 수 없으므로, Access Token의 회원 기준으로 이 기기를 포함한 전체를 폐기한다. 현재 Access Token은 만료(최대 30분)까지 쓸 수 있고, 그 뒤 재발급이 실패하면 프론트가 로그인 화면으로 보낸다.
- 값을 통째로 바꾸는 요청이라 PUT을 쓴다.
- 비밀번호 원문은 로그에 남기지 않는다.
