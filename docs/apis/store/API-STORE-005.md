# API-STORE-005 가게 상세(기본 정보, 평점, 리뷰 사진, 배지, 내 상태)를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-008](../../features/store/FUNC-STORE-008.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게 하나의 기본 정보(공공데이터 동기화 값), 평점 요약, 대표 리뷰 사진, 가게 대표사진, 배지, 로그인 회원의 찜·리뷰 상태를 돌려준다. 로그인 회원이 조회하면 최근 본 가게에 기록한다 |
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
| `areaName` | String | X | 동네 이름([FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null` | `store.jibun_address`, `store.road_address` |
| `roadAddress` | String | X | 도로명 주소 | `store.road_address` |
| `jibunAddress` | String | X | 지번 주소 | `store.jibun_address` |
| `phone` | String | X | 전화번호. 없으면 `null` | `store.phone` |
| `kakaoPlaceUrl` | String | X | 카카오 장소 링크. `kakao_match_status=MATCHED`일 때만 값 | `store.kakao_place_url` |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `closedAt` | String (Date) | X | 폐업일 `yyyy-MM-dd`. 폐업이 아니면(영업·휴업) `null` | `store.closed_at` |
| `lat` | Number | X | 위도 소수 7자리. 좌표 없으면 `null` | `store.lat` |
| `lng` | Number | X | 경도 소수 7자리. 좌표 없으면 `null` | `store.lng` |
| `photos` | Array | O | 대표 리뷰 사진 최대 10장, 최신 리뷰순. 없으면 `[]` | `review_photo` |
| `imageUrl` | String | X | 가게 대표사진. 리뷰 사진 첫 장, 없으면 TourAPI 사진, 둘 다 없으면 `null` | `review_photo.image_key`, `store.image_url` |
| `imageSource` | String (Enum) | X | `imageUrl`의 출처. `REVIEW`, `TOUR_API`. `imageUrl`이 `null`이면 `null` | - |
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
| `weightedScore` | Number | 가중 평점, 소수 셋째 자리. 반영 리뷰 5건 미만이면 가중하지 않은 별점 평균 값. 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `reviewCount` | Number | 리뷰 수 | `store_score.review_count` |
| `reviewerCount` | Number | 리뷰어 수 | `store_score.reviewer_count` |
| `calculatedAt` | String (DateTime) | 평점을 마지막으로 계산한 시각(+09:00). 리뷰가 없으면 `null` | `store_score.calculated_at` |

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
    "areaName": "홍대",
    "roadAddress": "서울 마포구 와우산로 00",
    "jibunAddress": "서울 마포구 서교동 000",
    "phone": "02-000-0000",
    "kakaoPlaceUrl": "https://place.map.kakao.com/00000000",
    "status": "OPEN",
    "closedAt": null,
    "lat": 37.5563120,
    "lng": 126.9236410,
    "photos": [ { "photoId": 301, "url": "https://cdn.bite.example/reviews/880/1.webp", "reviewId": 880 } ],
    "imageUrl": "https://cdn.bite.example/reviews/880/1.webp",
    "imageSource": "REVIEW",
    "score": {
      "weightedScore": 4.312,
      "reviewCount": 57,
      "reviewerCount": 57,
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
    "areaName": null,
    "roadAddress": "서울 종로구 종로 00",
    "jibunAddress": null,
    "phone": null,
    "kakaoPlaceUrl": null,
    "status": "CLOSED",
    "closedAt": "2026-11-30",
    "lat": null,
    "lng": null,
    "photos": [],
    "imageUrl": null,
    "imageSource": null,
    "score": {
      "weightedScore": null,
      "reviewCount": 0,
      "reviewerCount": 0,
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
- `imageSource=TOUR_API`이면 화면에 "사진 출처: 한국관광공사"를 표기한다. `imageUrl=null`이면 기본 이미지를 보여 준다.
- 사진은 `VISIBLE` 리뷰이면서 작성자가 `ACTIVE`인 리뷰의 사진만 쓴다.
- 최근 본 가게 기록: 로그인 상태면 `recent_view`에 (회원, 가게)를 넣거나 시각을 갱신하고 회원별 최신 20개만 남긴다. 기록 실패는 상세 응답을 막지 않는다.
- 주소·전화·카테고리는 일일 동기화 배치로 저장한 값이다. 요청마다 외부 API를 부르지 않는다. 예외: 카카오 매칭이 `PENDING`인 가게는 조회 중에 카카오 키워드 검색을 불러 `kakaoPlaceUrl`을 채운다. 실패하면 `null`로 응답한다([FUNC-STORE-012](../../features/store/FUNC-STORE-012.md)). 리뷰 사진이 없고 대표사진을 아직 조회하지 않은 가게는 TourAPI를 부른다([FUNC-STORE-008](../../features/store/FUNC-STORE-008.md)).
- 가게 메뉴(`store_menu`)는 확장 기능이라 응답에 넣지 않는다.
