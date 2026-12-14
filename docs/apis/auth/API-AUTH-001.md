# API-AUTH-001 이메일·비밀번호·닉네임으로 자체 회원가입을 하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members` |
| Method | POST |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-001](../../features/auth/FUNC-AUTH-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 이메일·비밀번호·닉네임으로 자체 회원가입을 한다. 비밀번호는 BCrypt 해시로 저장하고 권한은 `USER`, 상태는 `ACTIVE`로 만든다. 가입만 하고 자동 로그인은 하지 않는다 |
| 쓰는 곳 | 회원가입 화면(S10) "가입하기" 버튼. 성공하면 로그인 화면으로 이동 |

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
| `email` | String | O | 이메일 형식, 최대 255자. 앞뒤 공백 제거, 소문자로 저장 | 로그인 ID |
| `password` | String | O | 8~64자, 영문과 숫자를 각각 1자 이상 포함 | 비밀번호. 해시만 저장 |
| `nickname` | String | O | 2~30자, 앞뒤 공백 제거 후 빈 값 불가, `탈퇴회원_`로 시작 불가 | 닉네임 |

예시

```json
{
  "email": "bite@example.com",
  "password": "bite1234",
  "nickname": "라멘러버"
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `memberId` | Number | O | 생성된 회원 ID | `member.id` |
| `email` | String | O | 저장된 이메일(소문자) | `member.email` |
| `nickname` | String | O | 닉네임 | `member.nickname` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "memberId": 7,
    "email": "bite@example.com",
    "nickname": "라멘러버"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 이메일 형식 오류, 비밀번호 규칙 위반, 닉네임 길이 오류, 필수값 누락
- `EMAIL_DUPLICATE`: 이미 가입된 이메일
- `NICKNAME_DUPLICATE`: 이미 사용 중인 닉네임

## 비고
- 탈퇴 회원의 이메일·닉네임은 탈퇴 시 익명 값으로 바뀌므로([API-AUTH-014](API-AUTH-014.md)) 같은 값으로 다시 가입할 수 있다.
- 중복 확인([API-AUTH-002](API-AUTH-002.md), [API-AUTH-003](API-AUTH-003.md))을 통과해도 동시 가입으로 충돌할 수 있어 `uk_member_email`, `uk_member_nickname` UNIQUE 위반을 각각 `EMAIL_DUPLICATE`, `NICKNAME_DUPLICATE`로 바꿔 응답한다.
- 같은 이메일로 구글 계정만 연결된 회원(비밀번호 없음)이 이미 있으면 `EMAIL_DUPLICATE`로 응답한다. 이 회원은 MY에서 비밀번호를 설정해([API-AUTH-011](API-AUTH-011.md)) 자체 로그인을 추가한다.
- 비밀번호 원문은 응답·로그에 남기지 않는다.
