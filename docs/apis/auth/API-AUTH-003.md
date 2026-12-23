# API-AUTH-003 닉네임을 쓸 수 있는지(중복 아닌지) 확인하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members/check-nickname` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-002](../../features/auth/FUNC-AUTH-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 입력한 닉네임을 쓸 수 있는지 알려준다. 로그인 상태로 부르면 내 현재 닉네임은 중복으로 보지 않는다. 이미 쓰는 닉네임이어도 에러가 아니라 `available: false`로 답한다 |
| 쓰는 곳 | 회원가입 화면(S10) 닉네임 입력칸, MY 회원 정보 수정 화면(S09) 닉네임 입력칸 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 내 현재 닉네임은 `available: true`로 본다 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- | --- |
| `nickname` | Query | String | O | 확인할 닉네임. 앞뒤 공백 제거 후 2~30자 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `available` | Boolean | O | 쓸 수 있으면 `true`, 다른 회원이 쓰고 있으면 `false` | `member.nickname` |

### 예시
다른 회원이 쓰고 있을 때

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

쓸 수 있거나 내 현재 닉네임일 때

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

## 에러 응답
- `INVALID_INPUT`: `nickname`이 없거나 길이가 2~30자가 아님

## 비고
- 토큰은 선택이다. 토큰이 만료됐거나 틀려도 이 API는 실패시키지 않고 비로그인으로 처리한다.
- 탈퇴 회원의 닉네임은 익명 값으로 바뀌므로 다시 쓸 수 있다.
- 결과는 확인 시점 기준이며, 가입([API-AUTH-001](API-AUTH-001.md))·수정([API-AUTH-010](API-AUTH-010.md))에서 UNIQUE 제약으로 한 번 더 막는다.
