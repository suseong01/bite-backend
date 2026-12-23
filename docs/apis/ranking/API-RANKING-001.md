# API-RANKING-001 실시간 랭킹 Top10·Top100을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/rankings` |
| Method | GET |
| 도메인 | RANKING |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-RANKING-003](../../features/ranking/FUNC-RANKING-003.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 지역·카테고리 조건의 실시간 랭킹 Top10 또는 Top100을 돌려준다. 매일 새벽 배치가 저장한 가장 최근 기준일의 `ranking(REALTIME)` 행을 읽기만 하며, 요청 시점에 순위를 계산하지 않는다. `areaName`을 주면 예외로 그 동네의 후보를 요청 시점에 순위 매긴다 |
| 쓰는 곳 | 랭킹 화면(S05, `limit=100`), 홈 랭킹 카드(S01, `limit=10`) |

## Headers
없음 (인증 불필요. 토큰을 보내도 응답이 달라지지 않는다)

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `regionId` | Query | Number | X | 기본 `1`(전국). `region`에 있는 ID | 랭킹 지역. 전국(COUNTRY), 시도(SIDO), 서울 구(SIGUNGU) 모두 가능 |
| `areaName` | Query | String | X | 공백 불가. 주면 `regionId`는 서울·부산·대구·대전의 시군구 ID | 동네 이름([API-RANKING-003](API-RANKING-003.md)이 돌려준 값) |
| `categoryId` | Query | Number | X | 기본 `0`(전체). `0` 또는 `category`에 있는 ID | 기본 카테고리(BASE)나 특화 카테고리(SPECIALTY) |
| `limit` | Query | Number | X | `10` 또는 `100`. 기본 `10` | 가져올 순위 수 |

예시

```javascript
GET /api/rankings?regionId=15&categoryId=3&limit=100
GET /api/rankings?regionId=15&areaName=홍대&limit=10
```

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `rankingDate` | String (Date) \| null | 랭킹 기준일 `yyyy-MM-dd`. 랭킹 배치가 한 번도 성공하지 않았으면 `null` | `ranking.ranking_date` |
| `calculatedAt` | String (DateTime) \| null | 해당 기준일 랭킹 배치 완료 시각(+09:00). `rankingDate`가 `null`이면 `null` | `batch_job_history.finished_at` (job_name=RANKING, SUCCESS) |
| `region` | Object | `{ regionId, name }`. 요청한 지역 | `region` |
| `category` | Object | `{ categoryId, name }`. `categoryId=0`이면 `name`은 `"전체"` | `category` |
| `items` | Array | 순위 오름차순. 후보가 없으면 `[]` | `ranking` |

응답 `items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `rank` | Number | 순위 1~100 | `ranking.rank_no` |
| `rankChange` | Number \| null | 직전 기준일 같은 조건 순위 − 오늘 순위. 양수면 상승, 음수면 하락, 0이면 유지. 신규 진입이거나 직전 기준일 데이터가 없으면 `null` | `ranking`(직전 `ranking_date`) |
| `isNew` | Boolean | 직전 기준일 같은 조건 목록에 없던 가게면 `true`. 직전 기준일 데이터 자체가 없으면 모두 `false` | `ranking` |
| `store` | Object | storeCard(공통 문서 2.3). `weightedScore`, `reviewCount`, `badges` 포함. 이 API는 `thumbnailUrls`를 더 담는다 | `store`, `store_score` |
| `store.thumbnailUrls` | Array(String) | 가게의 최신 공개 리뷰 사진 URL 최대 5장. 첫 장은 `thumbnailUrl`과 같다. 리뷰 사진이 없으면 TourAPI 대표사진 1장, 그것도 없으면 `[]` | `review_photo`, `store.image_url` |

### 예시
마포구 일식 Top100 (일부)

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": "2026-12-10",
    "calculatedAt": "2026-12-10T04:31:12+09:00",
    "region": { "regionId": 15, "name": "마포구" },
    "category": { "categoryId": 3, "name": "일식" },
    "items": [
      {
        "rank": 1,
        "rankChange": 0,
        "isNew": false,
        "store": {
          "storeId": 2210,
          "name": "스시하루",
          "categoryName": "일식",
          "specialtyName": "스시",
          "regionName": "마포구",
          "areaName": "합정",
          "roadAddress": "서울 마포구 양화로 00",
          "thumbnailUrl": "https://cdn.bite.example/reviews/2026/12/a1.webp",
          "thumbnailSource": "REVIEW",
          "thumbnailUrls": [ "https://cdn.bite.example/reviews/2026/12/a1.webp", "https://cdn.bite.example/reviews/2026/12/a2.webp" ],
          "weightedScore": 4.402,
          "reviewCount": 88,
          "status": "OPEN",
          "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 1 }, "bite100": [], "awards": [] }
        }
      },
      {
        "rank": 2,
        "rankChange": 2,
        "isNew": false,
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
          "thumbnailUrls": [],
          "weightedScore": 4.312,
          "reviewCount": 57,
          "status": "OPEN",
          "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 2 }, "bite100": [ { "year": 2026, "regionName": "서울특별시", "categoryName": "일식", "consecutiveYears": 1 } ], "awards": [] }
        }
      },
      {
        "rank": 3,
        "rankChange": null,
        "isNew": true,
        "store": {
          "storeId": 3150,
          "name": "카츠야",
          "categoryName": "일식",
          "specialtyName": null,
          "regionName": "마포구",
          "areaName": null,
          "roadAddress": null,
          "thumbnailUrl": null,
          "thumbnailSource": null,
          "thumbnailUrls": [],
          "weightedScore": 4.250,
          "reviewCount": 12,
          "status": "OPEN",
          "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 3 }, "bite100": [], "awards": [] }
        }
      }
    ]
  }
}
```

후보가 없는 조건

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": "2026-12-10",
    "calculatedAt": "2026-12-10T04:31:12+09:00",
    "region": { "regionId": 30, "name": "도봉구" },
    "category": { "categoryId": 41, "name": "라멘" },
    "items": []
  }
}
```

첫 랭킹 배치 전

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": null,
    "calculatedAt": null,
    "region": { "regionId": 1, "name": "전국" },
    "category": { "categoryId": 0, "name": "전체" },
    "items": []
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `limit`이 10·100이 아님, `regionId`·`categoryId`가 숫자가 아니거나 없는 ID(카테고리·지역 전용 NOT_FOUND 코드는 없음), `areaName`이 공백이거나 `areaName`을 주고 `regionId`가 대상 4개 시도의 시군구가 아님

## 비고
- 조회 기준일: `ranking_type='REALTIME'`의 가장 최근 `ranking_date`. 배치는 기준일 데이터를 모두 넣은 뒤에만 성공으로 끝나고, 실패하면 그 기준일 행을 지우므로 화면은 직전 기준일을 계속 본다.
- 조회 쿼리: `WHERE ranking_type='REALTIME' AND ranking_date=? AND region_id=? AND category_id=? AND rank_no<=? ORDER BY rank_no` (ranking PK 범위 스캔).
- 후보 조건(영업 중(휴업 포함), 반영 리뷰 10개·리뷰어 8명 이상)과 정렬(가중 평점 → 리뷰 수 → 가게 ID 내림차순)은 배치([FUNC-RANKING-001](../../features/ranking/FUNC-RANKING-001.md)·[FUNC-RANKING-002](../../features/ranking/FUNC-RANKING-002.md))에서 적용한다. 이 API는 다시 거르지 않는다.
- 기준일 이후 폐업한 가게는 다음 배치 전까지 목록에 남을 수 있다. 이때 `store.status`가 `CLOSED`로 내려가며 화면은 폐업 표시를 한다.
- `store.weightedScore`·`reviewCount`는 `store_score` 값이다. 같은 배치 실행에서 `ranking` 스냅샷과 함께 계산되므로 순위와 어긋나지 않는다.
- 동네 랭킹(`areaName`)은 `rankChange=null`, `isNew=false`이고 `region`은 요청한 시군구다. 점수는 `store_score`의 현재 값이고 `rankingDate`·`calculatedAt`은 최신 배치 값이다.
- 내가 리뷰한 가게 표시([FUNC-RANKING-005](../../features/ranking/FUNC-RANKING-005.md))는 MVP 제외라 응답에 넣지 않는다.
