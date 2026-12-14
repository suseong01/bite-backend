# API-STORE-005 가게 상세(기본 정보, 평점, 리뷰 사진, 배지, 내 상태)를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-008](../../features/store/FUNC-STORE-008.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게 하나의 기본 정보(공공데이터 동기화 값), 평점 요약, 대표 리뷰 사진, 배지, 로그인 회원의 찜·리뷰 상태를 돌려준다. 로그인 회원이 조회하면 최근 본 가게에 기록한다 |
| 쓰는 곳 | 가게 상세 화면(S04). 리뷰 목록은 REVIEW 도메인의 가게 리뷰 목록 API로 따로 불러온다 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `my`를 채우고 최근 본 가게에 기록한다 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `storeId` | Path | Number | O | 1 이상 정수 | 가게 ID |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 ID | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `categoryName` | String | O | 기본 카테고리 | `category.name` |
| `specialtyName` | String | X | 특화 카테고리. 없으면 `null` | `category.name`(`specialty_category_id`) |
| `regionName` | String | O | 구 이름 | `region.name` |
| `roadAddress` | String | X | 도로명 주소 | `store.road_address` |
| `jibunAddress` | String | X | 지번 주소 | `store.jibun_address` |
| `phone` | String | X | 전화번호. 없으면 `null` | `store.phone` |
| `kakaoPlaceUrl` | String | X | 카카오 장소 링크. `kakao_match_status=MATCHED`일 때만 값 | `store.kakao_place_url` |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `closedAt` | String (Date) | X | 폐업일 `yyyy-MM-dd`. 폐업이 아니면(영업·휴업) `null` | `store.closed_at` |
| `lat` | Number | X | 위도 소수 7자리. 좌표 없으면 `null` | `store.lat` |
| `lng` | Number | X | 경도 소수 7자리. 좌표 없으면 `null` | `store.lng` |
| `photos` | Array | O | 대표 리뷰 사진 최대 10장, 최신 리뷰순. 없으면 `[]` | `review_photo` |
| `score` | Object | O | 평점 요약. 아래 표 | `store_score` |
| `badges` | Object | O | storeCard의 `badges`와 같은 구조 | `ranking`, `bite100_award`, `store_award` |
| `my` | Object \| null | O | 비로그인이면 `null`. 아래 표 | `wish`, `review` |

응답 `photos[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `photoId` | Number | 사진 ID | `review_photo.id` |
| `url` | String | 이미지 전체 URL | `review_photo.image_key` |
| `reviewId` | Number | 사진이 달린 리뷰 ID | `review_photo.review_id` |

응답 `score`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `weightedScore` | Number | 가중 평점, 소수 셋째 자리. 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `rawAvg` | Number | 단순 평균, 소수 셋째 자리. 리뷰가 없으면 `null` | `store_score.raw_avg` |
| `reviewCount` | Number | 리뷰 수 | `store_score.review_count` |
| `reviewerCount` | Number | 리뷰어 수 | `store_score.reviewer_count` |
| `ratingDist` | Object | 0.5점 단위 8구간별 리뷰 수. 키: `1.0-1.4`, `1.5-1.9`, `2.0-2.4`, `2.5-2.9`, `3.0-3.4`, `3.5-3.9`, `4.0-4.4`, `4.5-5.0` | `store_score.rating_dist` |
| `calculatedAt` | String (DateTime) | 마지막 배치 계산 시각(+09:00). 배치 전이면 `null` | `store_score.calculated_at` |

응답 `my`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `wished` | Boolean | 가고 싶은 곳에 저장했는지 | `wish` |
| `wishId` | Number \| null | 저장했으면 ID(메모 수정·삭제에 사용) | `wish.id` |
| `reviewed` | Boolean | 이 가게에 리뷰를 썼는지(숨김 포함) | `review` |
| `reviewId` | Number \| null | 쓴 리뷰 ID | `review.id` |

### 예시
로그인 회원, 영업 중(휴업 포함) 가게

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "storeId": 1024,
    "name": "멘야하나비 홍대점",
    "categoryName": "일식",
    "specialtyName": "라멘",
    "regionName": "마포구",
    "roadAddress": "서울 마포구 와우산로 00",
    "jibunAddress": "서울 마포구 서교동 000",
    "phone": "02-000-0000",
    "kakaoPlaceUrl": "https://place.map.kakao.com/00000000",
    "status": "OPEN",
    "closedAt": null,
    "lat": 37.5563120,
    "lng": 126.9236410,
    "photos": [ { "photoId": 301, "url": "https://cdn.bite.example/reviews/880/1.webp", "reviewId": 880 } ],
    "score": {
      "weightedScore": 4.312,
      "rawAvg": 4.105,
      "reviewCount": 57,
      "reviewerCount": 57,
      "ratingDist": { "1.0-1.4": 0, "1.5-1.9": 1, "2.0-2.4": 1, "2.5-2.9": 3, "3.0-3.4": 6, "3.5-3.9": 12, "4.0-4.4": 20, "4.5-5.0": 14 },
      "calculatedAt": "2026-12-10T04:12:00+09:00"
    },
    "badges": { "ranking": { "regionName": "마포구", "categoryName": "일식", "rank": 2 }, "bite100": [], "awards": [] },
    "my": { "wished": true, "wishId": 55, "reviewed": true, "reviewId": 880 }
  }
}
```

비회원, 리뷰가 없는 폐업 가게

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "storeId": 3001,
    "name": "옛날분식",
    "categoryName": "분식",
    "specialtyName": null,
    "regionName": "종로구",
    "roadAddress": "서울 종로구 종로 00",
    "jibunAddress": null,
    "phone": null,
    "kakaoPlaceUrl": null,
    "status": "CLOSED",
    "closedAt": "2026-11-30",
    "lat": null,
    "lng": null,
    "photos": [],
    "score": {
      "weightedScore": null,
      "rawAvg": null,
      "reviewCount": 0,
      "reviewerCount": 0,
      "ratingDist": { "1.0-1.4": 0, "1.5-1.9": 0, "2.0-2.4": 0, "2.5-2.9": 0, "3.0-3.4": 0, "3.5-3.9": 0, "4.0-4.4": 0, "4.5-5.0": 0 },
      "calculatedAt": null
    },
    "badges": { "ranking": null, "bite100": [], "awards": [] },
    "my": null
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `storeId`가 숫자가 아님
- `STORE_NOT_FOUND`: 없는 가게

## 비고
- 폐업 가게도 조회된다. 기존 리뷰는 그대로 보이고, 화면은 리뷰 작성·찜 버튼을 숨긴다.
- 사진은 `VISIBLE` 리뷰이면서 작성자가 `ACTIVE`인 리뷰의 사진만 쓴다.
- 최근 본 가게 기록: 로그인 상태면 `recent_view`에 (회원, 가게)를 넣거나 시각을 갱신하고 회원별 최신 20개만 남긴다. 기록 실패는 상세 응답을 막지 않는다.
- 주소·전화·카테고리는 일일 동기화 배치로 저장한 값이다. 요청마다 외부 API를 부르지 않는다.
- 가게 메뉴(`store_menu`)는 확장 기능이라 응답에 넣지 않는다.
