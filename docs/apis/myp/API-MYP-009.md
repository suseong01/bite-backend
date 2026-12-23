# API-MYP-009 내 리뷰 지도의 지역별 묶음을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-map/clusters` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-010](../../features/myp/FUNC-MYP-010.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 리뷰 지도에서 리뷰한 가게를 지역(서울은 구, 그 외는 광역) 단위로 묶어 클러스터로 내려준다 |
| 쓰는 곳 | S13 내 리뷰 지도 (축소 배율, 진입 직후) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | Bearer {accessToken} | O | 로그인 회원만 호출 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| year | Integer | X | 2000 이상, 올해 이하 | 리뷰 작성 연도(`review.created_at`, KST 기준). 없으면 전체 기간 |
| categoryId | Long | X | BASE 카테고리 id | 가게 기본 카테고리 필터. 없으면 전체 |

예시

```javascript
GET /api/me/review-map/clusters?year=2026&categoryId=3
```

## Response
### 응답 필드
성공 200

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| items | Array | 클러스터 목록. 리뷰가 없으면 빈 배열 | - |
| items[].regionId | Long | 지역 id(서울은 SIGUNGU, 그 외는 SIDO) | region.id (서울은 store.region_id의 행, 그 외는 그 행의 parent_id가 가리키는 시도 행) |
| items[].regionName | String | 지역 이름(storeCard regionName과 같은 기준) | region.name |
| items[].lat | Number | 클러스터 중심 위도(소수 7자리). 이 지역 내 리뷰 가게 좌표 평균 | 집계 (store.lat) |
| items[].lng | Number | 클러스터 중심 경도(소수 7자리). 가게 좌표 평균 | 집계 (store.lng) |
| items[].storeCount | Integer | 이 지역에서 내가 리뷰한 가게 수 | 집계 |
| items[].avgRating | Number | 이 지역 내 내 평점 평균(소수 2자리, 반올림) | 집계 (review.rating) |
| items[].stores | Array | 지역 내 가게. 내 평점 높은 순, 같으면 storeId 내림차순 | - |
| items[].stores[].storeId | Long | 가게 id | store.id |
| items[].stores[].name | String | 가게 이름 | store.name |
| items[].stores[].myRating | Number | 내 리뷰 평점(1.0~5.0) | review.rating |

items 정렬: storeCount 내림차순, 같으면 regionId 오름차순.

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
        "regionId": 12,
        "regionName": "마포구",
        "lat": 37.5663245,
        "lng": 126.9019532,
        "storeCount": 2,
        "avgRating": 4.25,
        "stores": [
          { "storeId": 101, "name": "연남 칼국수", "myRating": 4.5 },
          { "storeId": 87, "name": "망원 스시", "myRating": 4.0 }
        ]
      }
    ]
  }
}
```

리뷰가 없을 때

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
- INVALID_INPUT: year가 범위를 벗어나거나 숫자가 아님, categoryId가 없거나 BASE 카테고리가 아님

## 비고
- 대상은 로그인 회원 본인의 리뷰 중 `review.status = VISIBLE`인 것만. 숨김·삭제 리뷰는 제외한다.
- 가게가 폐업(`store.status = CLOSED`)이어도 내 리뷰가 있으면 포함한다. 좌표가 없는 가게(`store.geocode_status`가 OK가 아님)는 제외한다.
- 지역은 `store.region_id` 기준이다. `store.region_id`는 항상 시군구이므로, 서울은 그 구로 묶고 그 외는 상위 시도(`region.parent_id`)로 환산해 묶는다(storeCard의 regionName과 같은 규칙). 예를 들어 해운대구와 수영구의 가게는 모두 부산광역시 하나로 묶인다. 클러스터 중심은 그 지역에 속한 내 리뷰 가게 좌표의 평균이다.
- 확대 배율에서 개별 핀은 [API-MYP-010](API-MYP-010.md), 지역 요약은 [API-MYP-011](API-MYP-011.md)를 쓴다. 클러스터를 누른 뒤 리뷰 목록은 REVIEW 도메인의 내 리뷰 목록 API를 쓴다.
- 평균은 표시용이며 가중 평점(store_score)과 무관하다.
