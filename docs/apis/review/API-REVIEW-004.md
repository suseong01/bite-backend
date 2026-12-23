# API-REVIEW-004 리뷰 상세를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/reviews/{reviewId}` |
| Method | GET |
| 도메인 | REVIEW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-003](../../features/review/FUNC-REVIEW-003.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 리뷰 한 건의 상세를 돌려준다. 리뷰 수정 화면을 채울 때도 쓴다. 숨김 리뷰는 작성자 본인과 관리자만 볼 수 있다 |
| 쓰는 곳 | 리뷰 상세, 리뷰 수정 화면 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `bookmarked`·`mine`을 채우고, 본인·관리자는 숨김 리뷰도 조회 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `reviewId` | Long | O | 1 이상 정수 | 리뷰 ID |

예시

```javascript
GET /api/reviews/880
```

## Response
### 응답 필드
`data` = reviewCard(공통 문서 2.3) + 아래 필드

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `specialtyCategoryId` | Integer \| null | 리뷰어가 고른 특화 카테고리 | `review.specialty_category_id` |
| `specialtyCategoryName` | String \| null | 특화 카테고리 이름 | `category.name` |
| `locationVerifiedBy` | String | `GPS`, `PHOTO`, `EXEMPT` | `review.location_verified_by` |
| `status` | String | `VISIBLE`, `HIDDEN`. 다른 사람에게는 항상 `VISIBLE`만 보인다 | `review.status` |
| `updatedAt` | String | 마지막 수정 시각 ISO-8601 +09:00 | `review.updated_at` |
| `weight` | Number \| null | 반영도(소수 3자리). 배치 전이면 `null` | `review_weight.weight` |
| `bookmarked` | Boolean | 로그인 회원의 북마크 여부. 비로그인 `false` | `review_bookmark` |
| `mine` | Boolean | 로그인 회원이 작성자인지. 비로그인 `false` | `review.member_id` |

### 예시
공개 리뷰

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 880,
    "rating": 4.3,
    "content": "국물이 진하고 면이 쫄깃했다",
    "menus": ["시오라멘"],
    "photos": [ { "photoId": 7001, "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", "sortOrder": 1 } ],
    "createdAt": "2026-12-10T14:20:00+09:00",
    "reviewer": { "memberId": 7, "nickname": "라멘러버", "profileImageUrl": null, "expertCategories": ["일식"] },
    "store": { "storeId": 1024, "name": "멘야하나비 홍대점" },
    "specialtyCategoryId": 21,
    "specialtyCategoryName": "라멘",
    "locationVerifiedBy": "GPS",
    "status": "VISIBLE",
    "updatedAt": "2026-12-10T14:20:00+09:00",
    "weight": null,
    "bookmarked": false,
    "mine": true
  }
}
```

작성자 본인이 숨김 리뷰를 볼 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 512,
    "rating": 1.0,
    "content": "별로였다",
    "menus": [],
    "photos": [],
    "createdAt": "2026-11-02T20:05:00+09:00",
    "reviewer": { "memberId": 7, "nickname": "라멘러버", "profileImageUrl": null, "expertCategories": [] },
    "store": { "storeId": 301, "name": "합정 분식" },
    "specialtyCategoryId": null,
    "specialtyCategoryName": null,
    "locationVerifiedBy": "PHOTO",
    "status": "HIDDEN",
    "updatedAt": "2026-11-02T20:05:00+09:00",
    "weight": null,
    "bookmarked": false,
    "mine": true
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `reviewId` 형식 오류
- `REVIEW_NOT_FOUND`: 없는 리뷰, 숨김 리뷰(본인·관리자 제외), 탈퇴 회원의 리뷰

## 비고
- 숨김 리뷰의 `weight`는 배치에서 빠지므로 `null`이다.
- 수정 화면은 이 응답의 `photos`(`photoId`·`sortOrder`)를 그대로 써서 사진 순서를 편집한 뒤 [API-REVIEW-005](API-REVIEW-005.md)로 보낸다.
- 관리자는 신고 처리 화면에서 숨김 리뷰를 확인할 때 이 API를 쓴다(`role=ADMIN`이면 숨김도 조회).
