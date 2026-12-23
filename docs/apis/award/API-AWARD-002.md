# API-AWARD-002 BITE 100 분야·지역 카드를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/bite100/groups` |
| Method | GET |
| 도메인 | AWARD |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AWARD-002](../../features/award/FUNC-AWARD-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 선정 연도의 BITE 100 분야·지역 카드 목록(지역 × 카테고리 조합과 선정 가게 수)을 돌려준다. 카드를 누르면 그 조합의 명단([API-AWARD-003](API-AWARD-003.md))으로 이동한다 |
| 쓰는 곳 | BITE 100 화면(S06) 카드 목록 |

## Headers
없음 (인증 불필요)

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `year` | Query | Number | O | 4자리 정수 | 선정 연도 |
| `regionId` | Query | Number | X | `region`에 있는 ID | 이 지역 카드만 |
| `categoryId` | Query | Number | X | `0` 또는 `category`에 있는 ID | 이 분야 카드만 |

예시

```javascript
GET /api/bite100/groups?year=2026&regionId=1
```

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `year` | Number | 요청 연도 | `bite100_award.award_year` |
| `items` | Array | 카드 목록. 지역 순서(전국 → 시도 → 구, 각 `sort_order`) → 분야 순서(전체 → 카테고리 `sort_order`). 없으면 `[]` | `bite100_award` GROUP BY region_id, category_id |

응답 `items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `region` | Object | `{ regionId, name }` | `region` |
| `category` | Object | `{ categoryId, name }`. `categoryId=0`이면 `name`은 `"전체"` | `category` |
| `count` | Number | 선정 가게 수(1~100) | `COUNT(bite100_award.id)` |

### 예시
2026년 전국 카드

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "year": 2026,
    "items": [
      { "region": { "regionId": 1, "name": "전국" }, "category": { "categoryId": 0, "name": "전체" }, "count": 100 },
      { "region": { "regionId": 1, "name": "전국" }, "category": { "categoryId": 3, "name": "일식" }, "count": 100 },
      { "region": { "regionId": 1, "name": "전국" }, "category": { "categoryId": 41, "name": "라멘" }, "count": 37 }
    ]
  }
}
```

선정 이력이 없는 연도

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "year": 2024,
    "items": []
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `year` 누락·4자리 정수 아님, `regionId`·`categoryId`가 숫자가 아니거나 없는 ID

## 비고
- 선정 당시 후보가 100개보다 적었던 조합은 `count`가 100 미만이다. 선정 가게가 0개인 조합은 행이 없으므로 카드도 없다.
- 선정 결과는 1년 고정이다. 이후 폐업한 가게도 `count`에 그대로 포함된다.
