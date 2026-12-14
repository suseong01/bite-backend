# API-MYP-005 내 맛집 지도 핀을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/pins` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-004](../../features/myp/FUNC-MYP-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 저장한 가고 싶은 곳을 지도 핀으로 돌려준다. 기본 카테고리로만 거르고, 좌표가 없는 가게는 핀에서 뺀다 |
| 쓰는 곳 | MY(S09) "가고 싶은 곳" 탭의 지도 보기(내 맛집 지도) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `categoryId` | Query | Number | X | `type=BASE`인 카테고리 ID | 기본 카테고리 필터 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 핀 목록. 없으면 `[]` |
| `excludedCount` | Number | O | 좌표가 없어 핀에서 뺀 저장 가게 수. 화면이 "지도에 표시할 수 없는 가게 N곳"으로 안내 |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `wishId` | Number | O | 저장 ID | `wish.id` |
| `storeId` | Number | O | 가게 ID | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `lat` | Number | O | 위도, 소수 7자리 | `store.lat` |
| `lng` | Number | O | 경도, 소수 7자리 | `store.lng` |
| `categoryId` | Number | O | 기본 카테고리 ID(핀 아이콘 구분) | `store.category_id` |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`(휴업), `CLOSED`. 폐업 가게는 흐린 핀으로 표시 | `store.status` |
| `reason` | String | X | 저장 메모. 없으면 `null` | `wish.reason` |

정렬: 저장 시각 내림차순. 페이징하지 않는다(회원별 저장 수가 많지 않음).

### 예시
핀이 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "wishId": 55, "storeId": 1024, "name": "멘야하나비 홍대점", "lat": 37.5563120, "lng": 126.9236410, "categoryId": 3, "status": "OPEN", "reason": "친구 추천" }
    ],
    "excludedCount": 1
  }
}
```

저장한 가게가 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "excludedCount": 0
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `categoryId` 형식 오류, 없는 카테고리

## 비고
- 좌표 조건: `store.geocode_status=OK`.
- 회원이 핀 색을 고르는 기능(`member_pin_color`)은 확장 기능이라 MVP 응답에 없다.
- 지도 표시는 프론트가 카카오 JS SDK로 한다.
