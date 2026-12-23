# API-AUTH-004 이메일·비밀번호로 로그인해 Access Token을 받고 Refresh Token 쿠키를 심는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/auth/login` |
| Method | POST |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-003](../../features/auth/FUNC-AUTH-003.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 이메일과 비밀번호를 확인한 뒤 Access Token(30분)을 응답 `data`로, Refresh Token(14일)을 HttpOnly 쿠키로 준다. Refresh Token은 SHA-256 해시만 DB에 저장한다 |
| 쓰는 곳 | 로그인 화면(S10) "로그인" 버튼. 성공하면 Access Token을 Pinia 메모리에 두고 이전 화면 또는 홈으로 이동 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `email` | String | O | 이메일 형식. 앞뒤 공백 제거, 소문자로 비교 | 로그인 ID |
| `password` | String | O | 빈 값 불가 | 비밀번호 |

예시

```json
{
  "email": "bite@example.com",
  "password": "bite1234"
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `accessToken` | String | O | JWT Access Token. 회원 ID와 권한을 담는다 | - |
| `expiresIn` | Number | O | Access 유효 시간(초). `1800` | - |
| `member` | Object | O | 로그인한 회원. 필드는 아래 표 | `member` |

응답 `member`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `memberId` | Number | O | 회원 ID | `member.id` |
| `nickname` | String | O | 닉네임 | `member.nickname` |
| `profileImageUrl` | String | X | 프로필 사진 URL. 없으면 `null`(기본 아바타) | `member.profile_image_key` |
| `role` | String (Enum) | O | `USER`, `ADMIN` | `member.role` |

응답 헤더: `Set-Cookie: refreshToken={값}; HttpOnly; Secure; SameSite=Lax; Path=/api/auth; Max-Age=1209600`. DB에는 `refresh_token` 행(`token_hash`, `expires_at`)을 추가한다.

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
      "profileImageUrl": null,
      "role": "USER"
    }
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 이메일 형식 오류, 값 누락
- `LOGIN_FAILED`: 이메일이 없음, 비밀번호 불일치, 비밀번호가 없는 구글 전용 회원, 탈퇴 회원. 어느 경우인지 알리지 않는다
- `MEMBER_SANCTIONED`: 비밀번호는 맞지만 제재 기간 중인 회원

## 비고
- 제재 중 판단: `member_sanction`에 `start_at ≤ 현재 < end_at`이고 `released_at`이 `null`인 행이 있으면 제재 중이다. 제재 여부는 비밀번호 확인 뒤에 판단해 제재 사실이 비밀번호 없이 드러나지 않게 한다.
- 로그인할 때마다 Refresh Token 행을 새로 만든다(기기별 로그인 허용). 이전 기기의 Refresh는 그대로 둔다.
- 비밀번호 원문·토큰 원문은 로그에 남기지 않는다.
