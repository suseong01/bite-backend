# API-MYP-019 저장 목록에서 가게를 빼는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists/{listId}/stores/{storeId}` |
| Method | DELETE |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장 목록에서 가게를 뺀다. 저장(wish)은 그대로 남는다 |
| 쓰는 곳 | 저장 목록 상세 화면의 가게 빼기 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `listId` | Path | Number | O | 1 이상 정수 | 저장 목록 ID |
| `storeId` | Path | Number | O | 1 이상 정수 | 뺄 가게 ID |

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `wish_list_item` 행 삭제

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
- `INVALID_INPUT`: `listId`·`storeId`가 숫자가 아님
- `WISH_LIST_NOT_FOUND`: 없는 목록, 다른 회원의 목록(존재를 숨김)

## 비고
- 목록 소유자를 먼저 확인한 뒤 `wish_list_item`에서 해당 가게의 행을 지운다.
- 담겨 있지 않은 가게를 빼도 200이다(멱등). 연속 클릭에 안전하다.
- 저장 자체를 풀려면 [API-MYP-004](API-MYP-004.md)를 쓴다.
