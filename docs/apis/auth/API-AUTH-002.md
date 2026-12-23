# API-AUTH-002 이메일을 쓸 수 있는지(중복 아닌지) 확인하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members/check-email` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-002](../../features/auth/FUNC-AUTH-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 입력한 이메일로 새로 가입할 수 있는지 알려준다. 이미 쓰는 이메일이어도 에러가 아니라 `available: false`로 답한다 |
| 쓰는 곳 | 회원가입 화면(S10) 이메일 입력칸에서 입력을 멈추거나 포커스를 벗어날 때 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- | --- |
| `email` | Query | String | O | 확인할 이메일. 이메일 형식, 최대 255자. 앞뒤 공백을 지우고 소문자로 바꿔 비교 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `available` | Boolean | O | 가입에 쓸 수 있으면 `true`, 이미 쓰고 있으면 `false` | `member.email` |

### 예시
쓸 수 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "available": true
  }
}
```

이미 쓰고 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "available": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `email`이 없거나 형식이 틀리거나 255자를 넘음

## 비고
- 탈퇴 회원의 이메일은 탈퇴 시 익명 값으로 바뀌므로 `available: true`가 된다.
- 결과는 확인 시점 기준이다. 가입 요청([API-AUTH-001](API-AUTH-001.md))에서 UNIQUE 제약으로 한 번 더 막는다.
- 이메일 존재 여부를 대량으로 알아내는 것을 막기 위해 같은 IP의 과도한 호출은 제한하는 것을 권장한다(구현 선택).
