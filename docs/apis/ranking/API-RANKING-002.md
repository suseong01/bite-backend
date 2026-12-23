# API-RANKING-002 현재 트렌드 가게 Top10과 인기 키워드를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/rankings/trend` |
| Method | GET |
| 도메인 | RANKING |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-RANKING-010](../../features/ranking/FUNC-RANKING-010.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 선택 지역에서 최근 7일 동안 새 리뷰가 많이 달린 가게 Top10과 인기 키워드 칩을 돌려준다. 매일 새벽 배치가 저장한 `ranking(TREND)`와 `trend_keyword`의 가장 최근 기준일 값을 읽는다 |
| 쓰는 곳 | 홈 화면(S01) 현재 트렌드 카드 |

## Headers
없음 (인증 불필요)

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `regionId` | Query | Number | X | 기본 `1`(전국). `region`에 있는 ID | 트렌드 지역 |

예시

```javascript
GET /api/rankings/trend?regionId=15
```

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `rankingDate` | String (Date) \| null | 기준일 `yyyy-MM-dd`. 집계 기간은 기준일 직전 7일(기준일 전날 포함 7일, 0시~24시 KST). 배치 전이면 `null` | `ranking.ranking_date` |
| `region` | Object | `{ regionId, name }` | `region` |
| `items` | Array | 최대 10개, 순위 오름차순. 없으면 `[]` | `ranking`(TREND, category_id=0) |
| `keywords` | Array | 인기 키워드 칩, 순위 오름차순 최대 10개. 없으면 `[]` | `trend_keyword` |

응답 `items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `rank` | Number | 순위 1~10 | `ranking.rank_no` |
| `rankChange` | Number \| null | 직전 기준일 TREND 순위 − 오늘 순위. 신규 진입이거나 직전 데이터가 없으면 `null` | `ranking` |
| `isNew` | Boolean | 직전 기준일 같은 지역 Top10에 없던 가게면 `true`. 직전 데이터 자체가 없으면 `false` | `ranking` |
| `newReviewCount` | Number | 집계 기간 새 리뷰 수(1 이상) | `ranking.review_count` |
| `store` | Object | storeCard(공통 문서 2.3) | `store`, `store_score` |

응답 `keywords[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `rank` | Number | 칩 순서 1~10 | `trend_keyword.rank_no` |
| `type` | String (Enum) | `MENU`(리뷰에 적힌 메뉴), `THEME`(테마) | `trend_keyword.keyword_type` |
| `keyword` | String | 칩 문구(50자 이하) | `trend_keyword.keyword` |
| `themeId` | Number \| null | `THEME`이면 테마 ID(칩을 누르면 테마 가게 목록으로 이동), `MENU`면 `null` | `trend_keyword.theme_id` |
| `reviewCount` | Number | 집계 기간 이 키워드가 붙은 리뷰 수(3 이상) | `trend_keyword.review_count` |

### 예시
마포구 트렌드

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": "2026-12-10",
    "region": { "regionId": 15, "name": "마포구" },
    "items": [
      {
        "rank": 1,
        "rankChange": null,
        "isNew": true,
        "newReviewCount": 14,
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
          "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 2 }, "bite100": [], "awards": [] }
        }
      },
      {
        "rank": 2,
        "rankChange": 1,
        "isNew": false,
        "newReviewCount": 9,
        "store": {
          "storeId": 4410,
          "name": "연남 하이볼바",
          "categoryName": "주점",
          "specialtyName": null,
          "regionName": "마포구",
          "areaName": "연남",
          "roadAddress": "서울 마포구 동교로 00",
          "thumbnailUrl": "https://cdn.bite.example/reviews/2026/12/c9.webp",
          "thumbnailSource": "REVIEW",
          "weightedScore": 3.981,
          "reviewCount": 9,
          "status": "OPEN",
          "badges": { "ranking": null, "bite100": [], "awards": [] }
        }
      }
    ],
    "keywords": [
      { "rank": 1, "type": "THEME", "keyword": "연말 모임", "themeId": 4, "reviewCount": 31 },
      { "rank": 2, "type": "MENU", "keyword": "하이볼", "themeId": null, "reviewCount": 12 }
    ]
  }
}
```

배치 전

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": null,
    "region": { "regionId": 1, "name": "전국" },
    "items": [],
    "keywords": []
  }
}
```

최근 7일 리뷰가 없는 지역(기준일은 그대로 준다)

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "rankingDate": "2026-12-10",
    "region": { "regionId": 30, "name": "도봉구" },
    "items": [],
    "keywords": []
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `regionId`가 숫자가 아니거나 없는 지역

## 비고
- 기준일: `ranking_type='TREND'`의 가장 최근 `ranking_date`. 키워드도 같은 날짜의 `trend_keyword.trend_date`를 쓴다. 키워드 행이 없으면 `keywords: []`.
- 트렌드는 카테고리 구분 없이 `category_id=0`으로만 저장한다. TREND 행의 `ranking.review_count`에는 누적 리뷰 수가 아니라 집계 기간 새 리뷰 수를 넣는다.
- 트렌드는 랭킹 후보 기준(리뷰 10개)을 쓰지 않는다. 기간 안에 반영 리뷰가 1건 이상인 영업 중(휴업 포함) 가게면 대상이다. 그래서 `store.badges.ranking`이 `null`인 가게도 나올 수 있다.
- 순위 변동은 직전 기준일(보통 어제) TREND 행과 비교한다. 직전 7일 기간과 따로 비교하지 않는다.
