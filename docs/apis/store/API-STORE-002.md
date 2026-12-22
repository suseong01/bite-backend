# API-STORE-002 검색창에 입력하는 동안 가게 이름이 일치하는 가게 일부를 미리 보여주는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/suggestions` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-005](../../features/store/FUNC-STORE-005.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 검색창에 입력하는 동안 가게 이름에 검색어가 들어간 영업 중(휴업 포함) 가게를 최대 10개까지 미리 보여 준다. 검색어 저장은 하지 않는다 |
| 쓰는 곳 | 검색 화면(S02) 입력창 아래 미리보기 목록. 항목을 누르면 가게 상세로 이동, 엔터를 누르면 [API-STORE-001](API-STORE-001.md)로 검색 결과를 연다 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `keyword` | Query | String | O | 앞뒤 공백 제거 후 1~100자 | 입력 중인 검색어 |
| `limit` | Query | Number | X | 1~10, 기본 8 | 최대 개수 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 미리보기 목록. 없으면 `[]` |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 ID | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `categoryName` | String | O | 기본 카테고리 | `category.name` |
| `regionName` | String | O | 구 이름 | `region.name` |
| `areaName` | String | X | 동네 이름([FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null` | `store.jibun_address`, `store.road_address` |

정렬: 이름이 검색어로 시작하는 가게 → 나머지, 같은 그룹 안에서는 `store_score.review_count` 내림차순, 그다음 `storeId` 내림차순.

### 예시
결과가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "storeId": 1024, "name": "멘야하나비 홍대점", "categoryName": "일식", "regionName": "마포구", "areaName": "홍대" },
      { "storeId": 2210, "name": "멘야산다이메", "categoryName": "일식", "regionName": "강남구", "areaName": "역삼" }
    ]
  }
}
```

결과가 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": []
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 빈 검색어, 100자 초과, `limit` 범위 오류

## 비고
- 폐업 가게는 뺀다.
- 최근 검색어에 저장하지 않는다. 저장은 검색을 확정한 [API-STORE-001](API-STORE-001.md)에서만 한다.
- 프론트는 입력 후 300ms 디바운스를 두고, 늦게 도착한 이전 응답은 버린다.
- 검색어의 `%`, `_`는 LIKE 이스케이프 처리한다.
