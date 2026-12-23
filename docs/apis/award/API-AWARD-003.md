# API-AWARD-003 BITE 100 선정 명단을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/bite100/selections` |
| Method | GET |
| 도메인 | AWARD |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AWARD-002](../../features/award/FUNC-AWARD-002.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 선정 연도·지역·분야 조합의 BITE 100 선정 가게 명단을 가게 이름 가나다순으로 돌려준다. 순위는 보여 주지 않는다 |
| 쓰는 곳 | BITE 100 화면(S06) 명단, 홈(S01) BITE 100 카드(전국·전체 일부) |

## Headers
없음 (인증 불필요)

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `year` | Query | Number | O | 4자리 정수 | 선정 연도 |
| `regionId` | Query | Number | X | 기본 `1`(전국). `region`에 있는 ID | 선정 지역 |
| `categoryId` | Query | Number | X | 기본 `0`(전체). `0` 또는 `category`에 있는 ID | 선정 분야 |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/bite100/selections?year=2026&regionId=2&categoryId=3&page=0&size=20
```

### Body
없음

## Response
### 응답 필드
응답 `data` (공통 문서 2.3 페이지 응답)

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | 선정 가게. `store.name` 오름차순(가나다), 같으면 가게 ID 내림차순. 없으면 `[]` | `bite100_award` JOIN `store` |
| `page` | Number | 현재 페이지 | - |
| `size` | Number | 요청 크기 | - |
| `totalCount` | Number | 조합의 선정 가게 수 | - |
| `hasNext` | Boolean | 다음 페이지 여부 | - |

응답 `items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `consecutiveYears` | Number | 이 조합에서 연속 선정된 해 수(1 이상, 선정 시점에 고정) | `bite100_award.consecutive_years` |
| `selectedAt` | String (DateTime) | 선정 시각(+09:00) | `bite100_award.selected_at` |
| `store` | Object | storeCard(공통 문서 2.3). 현재 값(평점·상태)을 보여 준다 | `store`, `store_score` |

### 예시
2026 서울특별시 일식

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "consecutiveYears": 2,
        "selectedAt": "2026-01-02T10:15:00+09:00",
        "store": {
          "storeId": 1024,
          "name": "멘야하나비 홍대점",
          "categoryName": "일식",
          "specialtyName": "라멘",
          "regionName": "마포구",
          "areaName": "홍대",
          "roadAddress": "서울 마포구 와우산로 00",
          "thumbnailUrl": null,
          "thumbnailSource": null,
          "weightedScore": 4.312,
          "reviewCount": 57,
          "status": "OPEN",
          "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 2 }, "bite100": [ { "year": 2026, "regionName": "서울특별시", "categoryName": "일식", "consecutiveYears": 2 } ], "awards": [] }
        }
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 100,
    "hasNext": true
  }
}
```

선정 이력이 없는 조합

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `year` 누락·4자리 정수 아님, 없는 `regionId`·`categoryId`, `page`·`size` 범위 오류

## 비고
- 쿼리: `WHERE award_year=? AND region_id=? AND category_id=?` (`uk_bite100`) JOIN `store` ORDER BY `store.name`, `store.id DESC`.
- 선정 후 폐업한 가게도 1년 동안 명단에 남는다. `store.status=CLOSED`로 내려가며 화면은 폐업 표시를 한다.
- `sort` 파라미터는 받지 않는다(가나다순 고정).
- 선정은 매년 정해진 날 스케줄러가 자동으로 하고, 관리자도 배치 수동 실행 API(`jobName=BITE100`)로 실행할 수 있다([FUNC-AWARD-001](../../features/award/FUNC-AWARD-001.md)). 연도당 1회다.
