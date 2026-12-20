# API-MYP-018 저장 목록에 가게를 담는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists/{listId}/stores/{storeId}` |
| Method | PUT |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 저장(wish)한 가게를 저장 목록에 담는다. 이미 담겨 있으면 그대로 성공한다 |
| 쓰는 곳 | 저장 목록 상세 화면, 저장 화면에서 목록 고르기 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `listId` | Path | Number | O | 1 이상 정수 | 저장 목록 ID |
| `storeId` | Path | Number | O | 1 이상 정수 | 담을 가게 ID |

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `wish_list_item` 행 생성(이미 있으면 변화 없음)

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
- `WISH_NOT_FOUND`: 내가 저장(wish)하지 않은 가게(없는 가게 포함)
- `MEMBER_SANCTIONED`: 제재 중인 회원(MVP에서는 발생하지 않음)

## 비고
- 확인 순서: 목록 소유자 확인(`WISH_LIST_NOT_FOUND`) → `wish WHERE member_id = 로그인 회원 AND store_id = ?`로 저장 확인(`WISH_NOT_FOUND`) → 담기.
- 담기는 `INSERT IGNORE`(PK `list_id, wish_id`)로 멱등 처리한다. 같은 가게를 다시 담아도 200이다.
- 이슈 요구사항의 "wish에 없으면 400"은 저장 도메인 규약(`WISH_NOT_FOUND` 404)을 따르기로 했다. 응답 형식이 바뀌므로 프론트와 맞춘다.
- 가게를 먼저 [API-MYP-001](API-MYP-001.md)로 저장해야 담을 수 있다.
