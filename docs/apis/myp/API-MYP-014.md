# API-MYP-014 내 저장 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 만든 저장 목록을 목록별 담긴 가게 수와 함께 돌려준다 |
| 쓰는 곳 | 저장 화면 목록 탭, 가게를 담을 목록 고르기 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 내 저장 목록. 없으면 `[]` |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `listId` | Number | O | 목록 ID | `wish_list.id` |
| `name` | String | O | 목록 이름 | `wish_list.name` |
| `memo` | String | X | 목록 메모. 없으면 `null` | `wish_list.memo` |
| `storeCount` | Number | O | 담긴 가게 수 | `wish_list_item` 개수 |
| `createdAt` | String (DateTime) | O | 만든 시각(+09:00) | `wish_list.created_at` |
| `updatedAt` | String (DateTime) | O | 수정 시각(+09:00) | `wish_list.updated_at` |

정렬: `createdAt` 내림차순, 같으면 `listId` 내림차순. 페이징은 하지 않는다.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "listId": 7,
        "name": "주말 브런치",
        "memo": "홍대·연남 위주",
        "storeCount": 3,
        "createdAt": "2026-12-20T15:10:00+09:00",
        "updatedAt": "2026-12-20T15:10:00+09:00"
      }
    ]
  }
}
```

## 에러 응답
공통 코드만 발생한다.

## 비고
- 담긴 가게 수는 `wish_list_item`을 `LEFT JOIN ... GROUP BY`로 한 번에 센다(목록마다 따로 세지 않는다).
- 탈퇴·폐업 여부와 관계없이 담긴 항목은 모두 센다.
