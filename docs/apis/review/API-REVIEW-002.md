# API-REVIEW-002 리뷰를 작성하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}/reviews` |
| Method | POST |
| 도메인 | REVIEW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-001](../../features/review/FUNC-REVIEW-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게에 리뷰를 작성한다. 현재 위치가 가게 반경 500m 안(`GPS`)이거나, 첨부 사진 중 하나의 촬영 위치가 반경 안(`PHOTO`)일 때만 등록된다. 좌표 없는 가게는 면제(`EXEMPT`). 1인 1가게 1리뷰 |
| 쓰는 곳 | S08 리뷰 작성 화면(S04 가게 상세에서 진입) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 회원만 호출 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `storeId` | Long | O | 존재하는 영업 중(휴업 포함) 가게 | 리뷰할 가게 |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `rating` | Number | O | 1.0~5.0, 0.1 단위 | 별점 |
| `content` | String | O | 앞뒤 공백 제거 후 1~1000자 | 본문 |
| `menus` | Array\<String> | X | 최대 10개, 각 1~50자. 앞뒤 공백 제거, 중복 제거. 없으면 `[]` | 먹은 메뉴(자유 입력). 트렌드 키워드 집계에 쓰인다 |
| `specialtyCategoryId` | Integer \| null | X | `kind=SPECIALTY`이고 가게 기본 카테고리에서 허용되는 카테고리([FUNC-COMMON-002](../../features/common/FUNC-COMMON-002.md) 허용표) | 리뷰어가 고른 특화 카테고리(라멘 등). 특화 카테고리 보정 배치 입력 |
| `photoIds` | Array\<Long> | X | 최대 10개. 본인이 이 가게로 올린 미연결 사진만. 배열 순서가 사진 순서 | 먼저 올린 사진 |
| `location` | Object \| null | X | `{lat: -90~90, lng: -180~180}` | 현재 위치. 검증에만 쓰고 저장하지 않는다. 사진으로 인증하거나 면제 가게면 생략 가능 |

예시 — 현재 위치로 인증

```json
{
  "rating": 4.3,
  "content": "국물이 진하고 면이 쫄깃했다",
  "menus": ["시오라멘", "교자"],
  "specialtyCategoryId": 21,
  "photoIds": [7001, 7002],
  "location": { "lat": 37.5563120, "lng": 126.9236410 }
}
```

예시 — 사진으로 인증(위치 권한 거부)

```json
{
  "rating": 4.0,
  "content": "웨이팅이 있었지만 맛있었다",
  "menus": [],
  "specialtyCategoryId": null,
  "photoIds": [7001],
  "location": null
}
```

## Response
### 응답 필드
`data` = reviewCard(공통 문서 2.3) + 아래 필드

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `reviewId` | Long | 리뷰 ID | `review.id` |
| `rating` | Number | 별점 | `review.rating` |
| `content` | String | 본문 | `review.content` |
| `menus` | Array\<String> | 먹은 메뉴. 없으면 `[]` | `review_menu.menu_name` |
| `photos` | Array | `{photoId, url, sortOrder}`. `sortOrder`는 1부터. 없으면 `[]` | `review_photo` |
| `createdAt` | String | 작성 시각 ISO-8601 +09:00 | `review.created_at` |
| `reviewer` | Object | `{memberId, nickname, profileImageUrl, expertCategories}` | `member`, `reviewer_expertise` |
| `store` | Object | `{storeId, name}` | `store` |
| `specialtyCategoryId` | Integer \| null | 선택한 특화 카테고리 | `review.specialty_category_id` |
| `locationVerifiedBy` | String | `GPS`, `PHOTO`, `EXEMPT` | `review.location_verified_by` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 880,
    "rating": 4.3,
    "content": "국물이 진하고 면이 쫄깃했다",
    "menus": ["시오라멘", "교자"],
    "photos": [
      { "photoId": 7001, "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", "sortOrder": 1 },
      { "photoId": 7002, "url": "https://cdn.bite.example/reviews/2026/12/8b71d0aa.png", "sortOrder": 2 }
    ],
    "createdAt": "2026-12-10T14:20:00+09:00",
    "reviewer": { "memberId": 7, "nickname": "라멘러버", "profileImageUrl": null, "expertCategories": ["일식"] },
    "store": { "storeId": 1024, "name": "멘야하나비 홍대점" },
    "specialtyCategoryId": 21,
    "locationVerifiedBy": "GPS"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 별점 범위·단위 오류, 본문 비었거나 1000자 초과, 메뉴 개수·길이 초과, 잘못된 `specialtyCategoryId`, 좌표 형식 오류
- `STORE_NOT_FOUND`: 없는 가게
- `STORE_CLOSED`: 폐업 가게
- `REVIEW_ALREADY_EXISTS`: 이 가게에 이미 쓴 리뷰가 있음(동시 요청 포함)
- `PHOTO_NOT_FOUND`: 없는 사진, 다른 회원이 올린 사진, 다른 가게로 올린 사진, 이미 다른 리뷰에 연결된 사진
- `PHOTO_LIMIT_EXCEEDED`: `photoIds`가 11개 이상
- `LOCATION_NOT_VERIFIED`: 좌표 있는 가게인데 현재 위치도 사진도 반경 밖
- `MEMBER_SANCTIONED`: 제재 중인 회원

## 비고
- 위치 판정 순서: ① 가게 좌표 없음(`geocode_status` ≠ `OK`) → `EXEMPT` ② `location`이 있고 Haversine 거리 ≤ 500m → `GPS` ③ `photoIds` 중 `geo_verified=1`인 사진이 있음 → `PHOTO` ④ 그 밖 → `LOCATION_NOT_VERIFIED`.
- 한 트랜잭션: `review` INSERT → `review_menu` INSERT → `review_photo.review_id`·`sort_order` UPDATE(`WHERE id IN (...) AND member_id = ? AND store_id = ? AND review_id IS NULL`, 바뀐 행 수가 `photoIds` 수와 다르면 `PHOTO_NOT_FOUND`로 롤백).
- 중복은 `UNIQUE(member_id, store_id)` 위반을 잡아 `REVIEW_ALREADY_EXISTS`로 바꾼다.
- 저장한 가게(`wish`)에 리뷰를 써도 `wish`는 그대로 둔다.
- 내 평점과 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다.
