# API-MYP-017 저장 목록을 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists/{listId}` |
| Method | DELETE |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장 목록을 지운다. 목록과 담긴 가게의 연결만 지우고 저장한 가게(wish)는 그대로 둔다 |
| 쓰는 곳 | 저장 목록 상세 화면의 목록 삭제 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `listId` | Path | Number | O | 1 이상 정수 | 저장 목록 ID |
### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `wish_list` 행 삭제, `wish_list_item` 행은 `ON DELETE CASCADE`로 함께 삭제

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
- `INVALID_INPUT`: `listId`가 숫자가 아님
- `WISH_LIST_NOT_FOUND`: 없거나 이미 지운 목록, 다른 회원의 목록(존재를 숨김)

## 비고
- `DELETE ... WHERE id = ? AND member_id = 로그인 회원`. 지운 행이 0이면 `WISH_LIST_NOT_FOUND`.
- 목록을 지워도 `wish`(전체 저장)는 지워지지 않는다. 가게는 "가고 싶은 곳"에 그대로 남는다.
- 복구 기능은 없다.
