# API-MYP-010 내 리뷰 지도의 가게별 핀을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-map/pins` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-006](../../features/myp/FUNC-MYP-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 확대한 지역 또는 지도 화면 영역 안에서 내가 리뷰한 가게별 핀과 말풍선(내 별점·작성일·사진·리뷰 미리보기) 데이터를 내려준다 |
| 쓰는 곳 | S13 내 리뷰 지도 (지역 선택·확대 배율) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | Bearer {accessToken} | O | 로그인 회원만 호출 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| regionId | Long | 조건부 | SIDO 또는 SIGUNGU id. 화면 영역 4개 값과 함께 보낼 수 없음 | 해당 지역(하위 지역 포함) 가게만 |
| swLat | Number | 조건부 | -90~90, swLat \< neLat | 화면 남서쪽 위도 |
| swLng | Number | 조건부 | -180~180, swLng \< neLng | 화면 남서쪽 경도 |
| neLat | Number | 조건부 | -90~90 | 화면 북동쪽 위도 |
| neLng | Number | 조건부 | -180~180 | 화면 북동쪽 경도 |
| year | Integer | X | 2000 이상, 올해 이하 | 리뷰 작성 연도(KST) |
| categoryId | Long | X | BASE 카테고리 id | 가게 기본 카테고리 필터 |

- regionId와 화면 영역(sw/ne 4개) 중 정확히 하나를 보내야 한다. 둘 다 없거나 둘 다 있으면 INVALID_INPUT.
- 화면 영역은 4개 값을 모두 보내야 한다. 일부만 오면 INVALID_INPUT.

예시

```javascript
GET /api/me/review-map/pins?swLat=37.5400000&swLng=126.9000000&neLat=37.5700000&neLng=126.9400000&year=2026
GET /api/me/review-map/pins?regionId=12
```

## Response
### 응답 필드
성공 200

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| items | Array | 핀 목록(가게당 1개). 없으면 빈 배열. 최대 500개 | - |
| items[].storeId | Long | 가게 id | store.id |
| items[].reviewId | Long | 내 리뷰 id(말풍선 클릭 시 상세 이동) | review.id |
| items[].name | String | 가게 이름 | store.name |
| items[].lat | Number | 위도(소수 7자리) | store.lat |
| items[].lng | Number | 경도(소수 7자리) | store.lng |
| items[].categoryId | Long | 기본 카테고리 id(핀 아이콘 구분) | store.category_id |
| items[].status | String | OPEN, SUSPENDED(휴업), CLOSED | store.status |
| items[].myRating | Number | 내 별점(1.0~5.0) | review.rating |
| items[].createdAt | String | 리뷰 작성 시각 ISO-8601 +09:00 | review.created_at |
| items[].thumbnailUrl | String \| null | 내 리뷰 첫 사진(sortOrder 최소) 전체 URL. 사진 없으면 null | review_photo.image_key |
| items[].contentPreview | String \| null | 본문 앞 50자. 50자 초과 시 말줄임(…) 추가. 본문 없으면 null | review.content |
| truncated | Boolean | 결과가 500개를 넘어 잘렸는지. true면 화면을 더 확대하도록 안내 | - |

items 정렬: createdAt 내림차순, 같으면 reviewId 내림차순.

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
        "reviewId": 880,
        "name": "멘야하나비 홍대점",
        "lat": 37.5563000,
        "lng": 126.9236000,
        "categoryId": 3,
        "status": "OPEN",
        "myRating": 4.5,
        "createdAt": "2026-12-06T19:20:00+09:00",
        "thumbnailUrl": "https://cdn.bite.example/reviews/880/a1b2.webp",
        "contentPreview": "국물이 진하고 면이 쫄깃했다…"
      }
    ],
    "truncated": false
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
    "truncated": false
  }
}
```

## 에러 응답
- INVALID_INPUT: regionId와 화면 영역을 둘 다 보내거나 둘 다 안 보냄, 좌표 범위·대소 관계 오류, year 범위 오류, regionId가 없거나 COUNTRY 레벨, categoryId가 없거나 BASE 카테고리가 아님

## 비고
- 대상은 본인의 `review.status = VISIBLE` 리뷰만. 회원은 가게당 리뷰 1개이므로 가게당 핀 1개다.
- 폐업 가게도 포함하고 status로 구분 표시한다. 좌표 없는 가게는 제외한다.
- 축소 배율 클러스터는 [API-MYP-009](API-MYP-009.md), 지역 요약은 [API-MYP-011](API-MYP-011.md)를 쓴다.
- 이미지 URL은 S3 키에 CDN 도메인을 붙여 응답한다.
