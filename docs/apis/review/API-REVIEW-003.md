# API-REVIEW-003 가게별 리뷰 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}/reviews` |
| Method | GET |
| 도메인 | REVIEW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-005](../../features/review/FUNC-REVIEW-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게의 공개 리뷰를 최신순·별점순·반영도순으로 페이지 단위로 돌려준다. 숨김 리뷰와 탈퇴 회원 리뷰는 뺀다. 로그인했으면 북마크 여부를 채운다 |
| 쓰는 곳 | S04 가게 상세 > 리뷰 탭 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `bookmarked`·`mine`을 로그인 회원 기준으로 채움 |

## Request
### Path / Query Parameter
Path Parameter

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `storeId` | Long | O | 존재하는 가게(폐업 포함) | 가게 ID |

Query Parameter

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `sort` | String | X | `createdAt`, `rating`, `weight` 뒤에 `,asc`/`,desc`를 붙임. 기본 `createdAt,desc` | 정렬. 같으면 `reviewId` 내림차순 |
| `page` | Integer | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Integer | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/stores/1024/reviews?sort=weight,desc&page=0&size=20
```

## Response
### 응답 필드
`data` = 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`)

`items[]` = reviewCard(공통 문서 2.3) + 아래 필드

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `weight` | Number \| null | 반영도(이 리뷰가 가중 평점에 반영된 가중치, 소수 3자리). 배치 전이면 `null` | `review_weight.weight` |
| `bookmarked` | Boolean | 로그인 회원이 북마크했는지. 비로그인은 `false` | `review_bookmark` |
| `mine` | Boolean | 로그인 회원이 쓴 리뷰인지. 비로그인은 `false` | `review.member_id` |

### 예시
리뷰가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "reviewId": 880,
        "rating": 4.5,
        "content": "국물이 진하고 면이 탱탱해요.",
        "menus": ["토리파이탄"],
        "photos": [ { "photoId": 7001, "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", "sortOrder": 1 } ],
        "createdAt": "2026-12-06T16:10:02+09:00",
        "reviewer": { "memberId": 12, "nickname": "면요정", "profileImageUrl": null, "expertCategories": ["일식"] },
        "store": { "storeId": 1024, "name": "멘야하나비 홍대점" },
        "weight": 2.150,
        "bookmarked": false,
        "mine": false
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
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
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `storeId`·`page`·`size` 형식·범위 오류
- `INVALID_SORT`: 허용하지 않는 정렬
- `STORE_NOT_FOUND`: 없는 가게

## 비고
- 조건: `review.store_id = ? AND review.status = 'VISIBLE'` AND 작성자 `member.status = 'ACTIVE'`. 인덱스 `idx_review_store_status_time`.
- `sort=weight`는 `review_weight.weight` 기준이며 `null`(배치 전 새 리뷰)은 방향과 관계없이 맨 뒤에 둔다.
- 폐업 가게도 기존 리뷰를 보여 준다.
- 토큰이 있지만 만료됐으면 `TOKEN_EXPIRED`가 나고, 프론트가 재발급 후 다시 호출한다(공통 처리).
