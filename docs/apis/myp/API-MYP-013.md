# API-MYP-013 저장 목록을 만드는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists` |
| Method | POST |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 이름과 메모를 붙인 저장 목록을 새로 만든다. 가게는 [API-MYP-018](API-MYP-018.md)로 따로 담는다 |
| 쓰는 곳 | 저장 화면 "새 목록 만들기" |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 설명 | 제약 |
| --- | --- | --- | --- | --- |
| `name` | String | O | 목록 이름 | 앞뒤 공백 제거 후 1~30자 |
| `memo` | String \| null | X | 목록 메모 | 앞뒤 공백 제거 후 최대 200자. 없거나 빈 문자열이면 `null` |

예시

```json
{
  "name": "주말 브런치",
  "memo": "홍대·연남 위주"
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `listId` | Number | O | 목록 ID | `wish_list.id` |
| `name` | String | O | 목록 이름 | `wish_list.name` |
| `memo` | String | X | 목록 메모. 없으면 `null` | `wish_list.memo` |
| `storeCount` | Number | O | 담긴 가게 수 | `wish_list_item` 개수 |
| `createdAt` | String (DateTime) | O | 만든 시각(+09:00) | `wish_list.created_at` |
| `updatedAt` | String (DateTime) | O | 수정 시각(+09:00) | `wish_list.updated_at` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "listId": 7,
    "name": "주말 브런치",
    "memo": "홍대·연남 위주",
    "storeCount": 0,
    "createdAt": "2026-12-20T15:10:00+09:00",
    "updatedAt": "2026-12-20T15:10:00+09:00"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `name`이 없거나 공백뿐, 30자 초과, `memo` 200자 초과
- `WISH_LIST_NAME_DUPLICATE`: 내게 같은 이름의 목록이 이미 있음
- `MEMBER_SANCTIONED`: 제재 중인 회원(MVP에서는 발생하지 않음)

## 비고
- 이름 중복은 같은 회원 안에서만 비교한다(`UNIQUE(member_id, name)`). 대소문자·공백 차이는 그대로 다른 이름으로 본다(앞뒤 공백만 제거).
- 한 회원이 만들 수 있는 목록 수에는 상한을 두지 않는다.
- 회원 ID는 토큰에서만 받는다.
