# API-RANKING-003 랭킹 동네 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/rankings/areas` |
| Method | GET |
| 도메인 | RANKING |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-RANKING-003](../../features/ranking/FUNC-RANKING-003.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 서울·부산·대구·대전에서 랭킹 후보 가게가 있는 동네를 가게 많은 순으로 돌려준다. 동네 이름은 요청 시점에 주소에서 계산한다 |
| 쓰는 곳 | 랭킹 화면(S05) 동네 선택. 고른 항목의 `regionId`·`areaName`을 [API-RANKING-001](API-RANKING-001.md)에 넘긴다 |

## Headers
없음 (인증 불필요)

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `regionId` | Query | Number | O | 서울·부산·대구·대전의 시도(SIDO) ID | 동네를 볼 시도 |
| `categoryId` | Query | Number | X | 기본 `0`(전체). `0` 또는 `category`에 있는 ID | 기본·특화 카테고리 |

### Body
없음

## Response
### 응답 필드
응답 `data.items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `regionId` | Number | 동네가 속한 시군구 ID | `store.region_id` |
| `areaName` | String | 동네 이름 | `store.jibun_address`, `store.road_address`에서 계산 |
| `storeCount` | Number | 랭킹 후보 가게 수 | `store`, `store_score` |

정렬은 `storeCount` 내림차순, 같으면 `areaName`, `regionId` 오름차순. 후보가 없으면 `items: []`.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "regionId": 15, "areaName": "홍대", "storeCount": 4 },
      { "regionId": 15, "areaName": "망원", "storeCount": 3 }
    ]
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `regionId`가 없거나 대상 4개 시도가 아님, `categoryId`가 없는 ID, 숫자가 아님
