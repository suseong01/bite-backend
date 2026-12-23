# API-STORE-001 폐업 가게를 뺀 가게 목록을 지역·카테고리·평점 등으로 거르고 정렬해 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-004](../../features/store/FUNC-STORE-004.md), [FUNC-STORE-015](../../features/store/FUNC-STORE-015.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 폐업이 아닌 가게(`OPEN`, 휴업 `SUSPENDED`)를 지역·카테고리·평점·리뷰 수·수상·가게 이름으로 거르고 정렬해 페이지 단위로 돌려준다. 로그인 회원이 `keyword`로 첫 페이지를 조회하면 최근 검색어에 저장한다 |
| 쓰는 곳 | 탐색 화면(S03) 목록의 필터·정렬, 검색(S02) 결과, 홈(S01) 카테고리 아이콘 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 최근 검색어 저장에 쓴다. 없어도 같은 목록을 돌려준다 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `regionId` | Query | Number | X | 존재하는 `region.id`. 기본 1(전국) | 시도를 고르면 그 아래 구까지 포함 |
| `categoryId` | Query | Number | X | `category.type=BASE`인 ID | 기본 카테고리 |
| `specialtyId` | Query | Number | X | `type=SPECIALTY`인 ID. `categoryId`와 함께 오면 그 기본에서 허용되는 조합이어야 함 | 특화 카테고리 |
| `ratingMin` | Query | Number | X | 1.0~5.0, 0.1 단위, `ratingMax` 이하 | 가중 평점 하한 |
| `ratingMax` | Query | Number | X | 1.0~5.0, 0.1 단위 | 가중 평점 상한 |
| `minReviews` | Query | Number | X | 0 이상 정수 | 최소 리뷰 수 |
| `keyword` | Query | String | X | 앞뒤 공백 제거 후 1~100자 | 가게 이름 부분 일치 |
| `award` | Query | String (Enum) | X | `MICHELIN`, `BLUE_RIBBON` | 해당 외부 수상 이력이 있는 가게만 |
| `sort` | Query | String | X | `weightedScore`, `reviewCount`, `createdAt`  • `,asc` 또는 `,desc`. 기본 `weightedScore,desc` | 정렬. 같은 값이면 `storeId` 내림차순 |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/stores?regionId=10&categoryId=3&specialtyId=21&ratingMin=4.0&sort=weightedScore,desc&page=0&size=20
```

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `items` | Array\<storeCard> | 가게 카드 목록. 없으면 `[]` |
| `page` | Number | 요청 페이지 |
| `size` | Number | 페이지 크기 |
| `totalCount` | Number | 조건에 맞는 전체 가게 수 |
| `hasNext` | Boolean | 다음 페이지 존재 여부 |

응답 `items[]` (storeCard, 공통 문서 정의)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 ID | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `categoryName` | String | O | 기본 카테고리 이름 | `category.name`(`store.category_id`) |
| `specialtyName` | String | X | 특화 카테고리 이름. 없으면 `null` | `category.name`(`store.specialty_category_id`) |
| `regionName` | String | O | 구 이름 | `region.name` |
| `areaName` | String | X | 동네 이름([FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null` | `store.jibun_address`, `store.road_address` |
| `roadAddress` | String | X | 도로명 주소 | `store.road_address` |
| `thumbnailUrl` | String | X | 대표 사진(가장 최근 공개 리뷰의 첫 사진). 없으면 TourAPI 대표사진, 둘 다 없으면 `null` | `review_photo.image_key`, `store.image_url` |
| `thumbnailSource` | String (Enum) | X | `thumbnailUrl`의 출처. `REVIEW`, `TOUR_API`. `thumbnailUrl`이 `null`이면 `null`. | - |
| `weightedScore` | Number | X | 가중 평점, 소수 셋째 자리. 반영 리뷰 5건 미만이면 가중하지 않은 별점 평균 값. 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `reviewCount` | Number | O | 평점에 반영된 리뷰 수 | `store_score.review_count` |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`, `CLOSED`. 이 API는 `OPEN` 또는 `SUSPENDED`(휴업, 화면은 "휴업 중" 표시) | `store.status` |
| `badges` | Object | O | 배지 묶음. 아래 표 | - |

응답 `badges`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `ranking` | Object \| null | 최신 `REALTIME` 랭킹에서 이 가게의 가장 좋은 순위 1개 `{regionName, categoryName, rank}`. Top 100 밖이면 `null` | `ranking` |
| `bite100` | Array | 가장 최근 선정 연도의 BITE 100 선정 `{year, regionName, categoryName, consecutiveYears}`. 범위가 넓은 순, 그 연도에 선정되지 않았으면 `[]` | `bite100_award` |
| `awards` | Array | 외부 수상 `{awardType, grade, awardYear}`. `awardType`: `MICHELIN`, `BLUE_RIBBON` | `store_award` |

### 예시
결과가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "storeId": 1024,
        "name": "멘야하나비 홍대점",
        "categoryName": "일식",
        "specialtyName": "라멘",
        "regionName": "마포구",
        "areaName": "홍대",
        "roadAddress": "서울 마포구 와우산로 00",
        "thumbnailUrl": "https://cdn.bite.example/reviews/88/1.webp",
        "thumbnailSource": "REVIEW",
        "weightedScore": 4.312,
        "reviewCount": 57,
        "status": "OPEN",
        "badges": {
          "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 2 },
          "bite100": [ { "year": 2026, "regionName": "서울", "categoryName": "일식", "consecutiveYears": 2 } ],
          "awards": []
        }
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 134,
    "hasNext": true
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
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 숫자가 아닌 값, `size` 1~50 밖, 평점 범위·단위 오류, `ratingMin > ratingMax`, `keyword` 100자 초과, 없는 `regionId`·`categoryId`, `specialtyId`가 `categoryId`에서 허용되지 않음, 없는 `award` 값
- `INVALID_SORT`: 허용 목록에 없는 정렬 필드나 방향

## 비고
- 폐업(`CLOSED`) 가게는 항상 뺀다. 휴업(`SUSPENDED`) 가게는 포함한다.
- 평점·리뷰 수는 `store_score` 값이다. 반영 리뷰 5건 미만 가게는 리뷰를 쓰면 바로, 5건 이상 가게는 다음 새벽 배치에서 반영된다.
- 평점 정렬에서 `null`(리뷰 없음)은 방향과 상관없이 맨 뒤에 둔다. 평점 필터를 주면 `null` 가게는 빠진다.
- 최근 검색어 저장 조건: 로그인 상태, `keyword` 있음, `page=0`. 같은 검색어가 있으면 시각만 갱신하고, 회원별 최신 10개만 남긴다(`search_history`).
- `sort` 값은 허용 목록으로 SQL 컬럼에 매핑한다. MyBatis `${}`에 입력값을 그대로 넣지 않는다.
