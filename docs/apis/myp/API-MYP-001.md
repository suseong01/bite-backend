# API-MYP-001 가게를 저장하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wishes` |
| Method | POST |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-001](../../features/myp/FUNC-MYP-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게를 "가고 싶은 곳"에 저장하고 이유 메모를 남긴다. 간 곳·안 간 곳 구분 없이 하나의 목록이다 |
| 쓰는 곳 | 가게 상세(S04)의 저장(하트) 버튼, 가게 카드의 저장 버튼 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 존재하는 영업 중(휴업 포함) 가게 | 저장할 가게 ID |
| `reason` | String | X | 앞뒤 공백 제거 후 최대 200자. 빈 문자열은 `null`로 저장 | 가고 싶은 이유 메모 |

예시

메모와 함께 저장

```json
{
  "storeId": 1024,
  "reason": "친구가 추천한 라멘집"
}
```

메모 없이 저장

```json
{
  "storeId": 1024
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `wishId` | Number | O | 저장 ID(메모 수정·삭제에 사용) | `wish.id` |
| `storeId` | Number | O | 가게 ID | `wish.store_id` |
| `reason` | String | X | 메모. 없으면 `null` | `wish.reason` |
| `createdAt` | String (DateTime) | O | 저장 시각(+09:00) | `wish.created_at` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "wishId": 55,
    "storeId": 1024,
    "reason": "친구가 추천한 라멘집",
    "createdAt": "2026-12-10T14:10:00+09:00"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `storeId` 누락·형식 오류, `reason` 200자 초과
- `STORE_NOT_FOUND`: 없는 가게
- `STORE_CLOSED`: 폐업 가게
- `WISH_ALREADY_EXISTS`: 이미 저장한 가게

## 비고
- 중복 기준은 UNIQUE(`member_id`, `store_id`)다. 동시에 두 번 눌러도 1건만 저장되고 나머지는 `WISH_ALREADY_EXISTS`다.
- 프론트는 `WISH_ALREADY_EXISTS`를 받으면 저장된 상태로 표시한다.
- 저장 해제는 [API-MYP-004](API-MYP-004.md)를 쓴다(가게 상세 `my.wishId` 사용).
