# API-REVIEW-007 전체 리뷰 피드를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/reviews` |
| Method | GET |
| 도메인 | REVIEW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-006](../../features/review/FUNC-REVIEW-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 전체 공개 리뷰를 최신순으로 페이지 단위로 돌려준다. 기본 카테고리로 거를 수 있다. 숨김 리뷰와 탈퇴 회원 리뷰는 뺀다 |
| 쓰는 곳 | S07 리뷰 피드, S01 홈 리뷰 영역 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `bookmarked`·`mine`을 채움 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `scope` | String | X | `FOLLOWING`만 허용 | 내가 팔로우한 회원의 리뷰만. 없으면 전체. 로그인 필수([FUNC-FOLLOW-004](../../features/follow/FUNC-FOLLOW-004.md)) |
| `categoryId` | Integer | X | `kind=BASE` 카테고리 | 가게 기본 카테고리 필터 |
| `page` | Integer | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Integer | X | 1~50, 기본 20 | 페이지 크기 |

정렬은 `createdAt` 내림차순(같으면 `reviewId` 내림차순) 하나뿐이라 `sort` 파라미터를 받지 않는다.

예시

```javascript
GET /api/reviews?categoryId=3&page=0&size=20
```

## Response
### 응답 필드
`data` = 공통 페이지 응답. `items[]` = reviewCard + 아래 필드

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `bookmarked` | Boolean | 로그인 회원의 북마크 여부. 비로그인 `false` | `review_bookmark` |
| `mine` | Boolean | 로그인 회원이 작성자인지. 비로그인 `false` | `review.member_id` |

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
        "reviewId": 901,
        "rating": 3.8,
        "content": "짜장면 면발이 좋았다",
        "menus": ["짜장면"],
        "photos": [],
        "createdAt": "2026-12-10T13:58:00+09:00",
        "reviewer": { "memberId": 31, "nickname": "중식탐험가", "profileImageUrl": "https://cdn.bite.example/profiles/31/a9b8.jpg", "expertCategories": ["중식"] },
        "store": { "storeId": 2210, "name": "연남 반점" },
        "bookmarked": true,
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
- `INVALID_INPUT`: `scope`가 `FOLLOWING`이 아님, `categoryId`가 없거나 `BASE`가 아님, `page`·`size` 범위 오류
- `UNAUTHORIZED`: 비로그인으로 `scope=FOLLOWING` 요청

## 비고
- 조건: `review.status = 'VISIBLE'` AND 작성자 `ACTIVE` (AND `store.category_id = categoryId`). 인덱스 `idx_review_created`.
- 폐업 가게의 리뷰도 포함한다.
- `scope=FOLLOWING`은 위 조건에 `member_follow.follower_id = 나`인 작성자 조건을 더한다([FUNC-FOLLOW-004](../../features/follow/FUNC-FOLLOW-004.md)). `member_follow`는 읽기 전용으로 조회한다.
