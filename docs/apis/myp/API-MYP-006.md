# API-MYP-006 북마크한 리뷰 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-bookmarks` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-005](../../features/myp/FUNC-MYP-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 북마크한 리뷰를 북마크한 순서(최신순)로 페이지 단위로 돌려준다. 숨김 처리된 리뷰와 탈퇴 회원의 리뷰는 뺀다 |
| 쓰는 곳 | MY(S09) "북마크한 리뷰" 탭 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

### Body
없음

## Response
### 응답 필드
응답 `data`: 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`)

응답 `items[]` (reviewCard + 북마크 시각)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `reviewId` | Number | O | 리뷰 ID | `review.id` |
| `rating` | Number | O | 별점 1.0~5.0 | `review.rating` |
| `content` | String | O | 본문 | `review.content` |
| `menus` | Array\<String> | O | 먹은 메뉴. 없으면 `[]` | `review_menu` |
| `photos` | Array | O | `{photoId, url, sortOrder}` 최대 10장 | `review_photo` |
| `createdAt` | String (DateTime) | O | 리뷰 작성 시각(+09:00) | `review.created_at` |
| `reviewer` | Object | O | `{memberId, nickname, profileImageUrl, expertCategories}` | `member`, `reviewer_expertise` |
| `store` | Object | O | `{storeId, name}` | `store` |
| `bookmarkedAt` | String (DateTime) | O | 북마크한 시각(+09:00) | `review_bookmark.created_at` |

### 예시
북마크가 있을 때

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
        "menus": ["토리파이탄", "교자"],
        "photos": [ { "photoId": 301, "url": "https://cdn.bite.example/reviews/880/1.webp", "sortOrder": 1 } ],
        "createdAt": "2026-12-06T16:10:02+09:00",
        "reviewer": { "memberId": 12, "nickname": "면요정", "profileImageUrl": null, "expertCategories": ["일식"] },
        "store": { "storeId": 1024, "name": "멘야하나비 홍대점" },
        "bookmarkedAt": "2026-12-10T09:30:00+09:00"
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

북마크가 없을 때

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
- `INVALID_INPUT`: `page`·`size` 형식·범위 오류

## 비고
- 숨김(`HIDDEN`) 리뷰, 작성자가 탈퇴한 리뷰는 북마크 행이 남아 있어도 목록과 `totalCount`에서 뺀다. 숨김이 풀리면 다시 보인다.
- `expertCategories`는 `reviewer_expertise`에서 전문성 기준(가중치 상위)을 넘은 기본 카테고리 이름 목록이다. 없으면 `[]`.
