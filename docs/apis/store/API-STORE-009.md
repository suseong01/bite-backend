# API-STORE-009 테마에 속한 가게를 조회하는 API (폐업 가게 제외)

| 항목       | 내용                                                       |
|----------|----------------------------------------------------------|
| Endpoint | `/api/themes/{themeId}/stores`                           |
| Method   | GET                                                      |
| 도메인      | STORE                                                    |
| 인증 필요    | X                                                        |
| 성공 코드    | 200 OK                                                   |
| 기능 명세    | [FUNC-STORE-014](../../features/store/FUNC-STORE-014.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능

| 항목   | 내용                                                       |
|------|----------------------------------------------------------|
| 기능   | 테마 하나에 속한 영업 중(휴업 포함) 가게를 지역으로 거르고 가중 평점순으로 페이지 단위로 돌려준다 |
| 쓰는 곳 | 홈 테마 아이콘 → 탐색 화면(S03)의 테마 가게 목록                          |

## Headers

없음

## Request

### Path / Query Parameter

| 이름         | 위치    | 타입     | 필수 | 제약                                                                        | 설명                        |
|------------|-------|--------|----|---------------------------------------------------------------------------|---------------------------|
| `themeId`  | Path  | Number | O  | 1 이상 정수                                                                   | 테마 ID                     |
| `regionId` | Query | Number | X  | 존재하는 `region.id`. 기본 1(전국)                                                | 시도를 고르면 그 아래 구까지 포함       |
| `sort`     | Query | String | X  | `weightedScore`, `reviewCount`  • `,asc`/`,desc`. 기본 `weightedScore,desc` | 정렬. 같은 값이면 `storeId` 내림차순 |
| `page`     | Query | Number | X  | 0 이상, 기본 0                                                                | 페이지 번호                    |
| `size`     | Query | Number | X  | 1~50, 기본 20                                                               | 페이지 크기                    |

### Body

없음

## Response

### 응답 필드

응답 `data`

| 필드                                      | 타입                | 설명                                                       | ERD                     |
|-----------------------------------------|-------------------|----------------------------------------------------------|-------------------------|
| `theme`                                 | Object            | `{themeId, name}`. 화면 제목용                                | `theme`                 |
| `items`                                 | Array\<storeCard> | 가게 카드([API-STORE-001](API-STORE-001.md) 표와 같음). 없으면 `[]` | `theme_store` → `store` |
| `page`, `size`, `totalCount`, `hasNext` | -                 | 공통 페이지 정보                                                | -                       |

### 예시

가게가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "theme": {
      "themeId": 2,
      "name": "노포"
    },
    "items": [
      {
        "storeId": 512,
        "name": "을지면옥",
        "categoryName": "한식",
        "specialtyName": "냉면",
        "regionName": "중구",
        "areaName": "충무로",
        "roadAddress": "서울 중구 충무로 00",
        "thumbnailUrl": "https://cdn.bite.example/reviews/120/1.webp",
        "thumbnailSource": "REVIEW",
        "weightedScore": 4.402,
        "reviewCount": 88,
        "status": "OPEN",
        "badges": {
          "ranking": null,
          "bite100": [],
          "awards": [
            {
              "awardType": "BLUE_RIBBON",
              "grade": "1",
              "awardYear": 2026
            }
          ]
        }
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 18,
    "hasNext": false
  }
}
```

가게가 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "theme": {
      "themeId": 2,
      "name": "노포"
    },
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답

- `INVALID_INPUT`: 형식·범위 오류, 없는 `regionId`
- `INVALID_SORT`: 허용하지 않는 정렬
- `THEME_NOT_FOUND`: 없거나 비활성인 테마

## 비고

- 폐업 가게는 뺀다.
- 테마-가게 연결(`theme_store`)은 운영자가 직접 고른 큐레이션 데이터다. 자동 분류는 하지 않는다.
- 평점 정렬에서 `null`(리뷰 없음)은 맨 뒤에 둔다.
