# API-REVIEW-008 홈 실시간 리뷰 띠를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/reviews/live` |
| Method | GET |
| 도메인 | REVIEW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-008](../../features/review/FUNC-REVIEW-008.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 홈의 자동으로 흐르는 실시간 리뷰 띠에 쓸 최신 공개 리뷰를 내려준다. 프론트가 30초마다 마지막으로 받은 리뷰 ID(`after`)로 새 리뷰만 받아 온다(폴링, SSE 미사용) |
| 쓰는 곳 | S01 홈 실시간 리뷰 띠 |

## Headers
인증 헤더 없음(비회원도 호출).

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `after` | Long | X | 1 이상 | 마지막으로 받은 리뷰 ID. 없으면 최신 리뷰부터 |
| `limit` | Integer | X | 1~20, 기본 20 | 최대 개수 |

예시

```javascript
GET /api/reviews/live?limit=20
GET /api/reviews/live?after=901&limit=20
```

## Response
### 응답 필드
| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | reviewCard 목록. `reviewId` 내림차순(최신 먼저). 새 리뷰가 없으면 `[]` | `review` |
| `lastId` | Long \| null | 다음 호출의 `after` 값. `items`가 있으면 그중 가장 큰 `reviewId`, 없으면 요청한 `after` 그대로(최초 호출이고 리뷰가 전혀 없으면 `null`) | - |

### 예시
첫 호출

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
        "reviewer": { "memberId": 31, "nickname": "중식탐험가", "profileImageUrl": null, "expertCategories": ["중식"] },
        "store": { "storeId": 2210, "name": "연남 반점" }
      }
    ],
    "lastId": 901
  }
}
```

새 리뷰가 없을 때(`after=901`)

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "lastId": 901
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `after`·`limit` 형식·범위 오류

## 비고
- 공통 문서 1항대로 이 API만 오프셋 페이징 대신 `after` 커서를 쓴다.
- 조건: `review.status = 'VISIBLE'` AND 작성자 `ACTIVE` (AND `review.id > after`) `ORDER BY review.id DESC LIMIT limit`.
- 30초 사이 새 리뷰가 `limit`보다 많으면 최신 `limit`개만 받는다(띠 표시용이라 누락을 허용).
- 비로그인 API라 `bookmarked`·`mine`을 넣지 않는다.
