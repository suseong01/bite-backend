# API-MYP-016 저장 목록의 이름·메모를 수정하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists/{listId}` |
| Method | PATCH |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장 목록의 이름이나 메모를 바꾼다. 보낸 필드만 바꾸고 보내지 않은 필드는 그대로 둔다 |
| 쓰는 곳 | 저장 목록 상세 화면의 이름·메모 편집 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `listId` | Path | Number | O | 1 이상 정수 | 저장 목록 ID |
### Body
| 필드 | 타입 | 필수 | 설명 | 제약 |
| --- | --- | --- | --- | --- |
| `name` | String | X | 새 이름 | 보낸 경우 앞뒤 공백 제거 후 1~30자. `null`·빈 문자열 불가 |
| `memo` | String \| null | X | 새 메모 | 보낸 경우 앞뒤 공백 제거 후 최대 200자. `null` 또는 빈 문자열이면 메모 삭제 |

`name`과 `memo` 중 하나는 반드시 보내야 한다.

예시

```json
{
  "name": "주말 브런치 맛집",
  "memo": null
}
```

## Response
### 응답 필드
응답 `data`는 [API-MYP-013](API-MYP-013.md)의 응답과 같다(`storeCount`는 현재 담긴 가게 수).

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
    "name": "주말 브런치 맛집",
    "memo": null,
    "storeCount": 3,
    "createdAt": "2026-12-20T15:10:00+09:00",
    "updatedAt": "2026-12-20T16:00:00+09:00"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `name`·`memo`를 모두 보내지 않음, `name`이 빈 값이거나 30자 초과, `memo` 200자 초과, `listId`가 숫자가 아님
- `WISH_LIST_NOT_FOUND`: 없는 목록, 다른 회원의 목록(존재를 숨김)
- `WISH_LIST_NAME_DUPLICATE`: 바꾸려는 이름이 내 다른 목록과 같음

## 비고
- `UPDATE ... WHERE id = ? AND member_id = 로그인 회원`. 바뀐 행이 0이면 `WISH_LIST_NOT_FOUND`.
- 이름을 지금과 같은 값으로 보내는 것은 중복이 아니다(자기 자신은 중복 검사에서 제외).
- `updated_at`은 DB가 갱신 시각으로 바꾼다.
