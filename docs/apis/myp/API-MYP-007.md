# API-MYP-007 리뷰를 북마크하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-bookmarks/{reviewId}` |
| Method | PUT |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-005](../../features/myp/FUNC-MYP-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 리뷰를 북마크한다. 이미 북마크했으면 그대로 성공한다(멱등) |
| 쓰는 곳 | 리뷰 카드의 북마크 버튼(가게 상세 리뷰 목록, 피드, 다른 회원 프로필) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `reviewId` | Path | Number | O | 1 이상 정수 | 북마크할 리뷰 ID |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `reviewId` | Number | O | 리뷰 ID | `review_bookmark.review_id` |
| `bookmarked` | Boolean | O | 항상 `true` | - |
| `bookmarkedAt` | String (DateTime) | O | 북마크 시각(+09:00). 이미 있었으면 처음 북마크한 시각 | `review_bookmark.created_at` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 880,
    "bookmarked": true,
    "bookmarkedAt": "2026-12-10T09:30:00+09:00"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `reviewId`가 숫자가 아님
- `REVIEW_NOT_FOUND`: 없는 리뷰, 숨김 리뷰, 작성자가 탈퇴한 리뷰

## 비고
- 리소스(내 북마크 집합의 한 원소)를 만드는 멱등 요청이라 PUT을 쓴다. UNIQUE(`member_id`, `review_id`)로 중복을 막고, 이미 있으면 새로 넣지 않고 성공한다.
- 내 리뷰도 북마크할 수 있다.
