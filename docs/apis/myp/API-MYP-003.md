# API-MYP-003 가고 싶은 곳 메모를 수정하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wishes/{wishId}` |
| Method | PATCH |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-002](../../features/myp/FUNC-MYP-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장한 가고 싶은 곳의 이유 메모를 바꾸거나 지운다 |
| 쓰는 곳 | MY(S09) "가고 싶은 곳" 항목의 메모 편집 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `wishId` | Path | Number | O | 1 이상 정수 | 저장 ID |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `reason` | String \| null | O | 앞뒤 공백 제거 후 최대 200자. `null` 또는 빈 문자열이면 메모 삭제 | 새 메모 |

예시

메모 수정

```json
{
  "reason": "주말 점심에 가 보기"
}
```

메모 삭제

```json
{
  "reason": null
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `wishId` | Number | O | 저장 ID | `wish.id` |
| `reason` | String | X | 저장된 메모. 지웠으면 `null` | `wish.reason` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "wishId": 55,
    "reason": "주말 점심에 가 보기"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `reason` 필드 자체가 없음, 200자 초과
- `WISH_NOT_FOUND`: 없는 저장, 다른 회원의 저장(존재를 숨김)

## 비고
- `WHERE id = ? AND member_id = 로그인 회원`으로 갱신한다. 바뀐 행이 0이면 `WISH_NOT_FOUND`.
- 폐업 가게의 저장도 메모를 고칠 수 있다.
