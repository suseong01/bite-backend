# API-STORE-006 가게에 올라온 리뷰 사진 전체를 조회하는 API (가게 상세의 사진 더보기)

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}/photos` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-017](../../features/store/FUNC-STORE-017.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 가게에 달린 공개 리뷰의 사진 전체를 최신순으로 페이지 단위로 돌려준다. 가게 사진은 따로 올리지 않고 리뷰 사진만 모아 보여 준다 |
| 쓰는 곳 | 가게 상세(S04) 사진 영역의 "더보기" → 사진 모아보기 화면. 사진을 누르면 해당 리뷰로 이동 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `storeId` | Path | Number | O | 1 이상 정수 | 가게 ID |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

### Body
없음

## Response
### 응답 필드
응답 `data`: 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`)

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `photoId` | Number | O | 사진 ID | `review_photo.id` |
| `url` | String | O | 이미지 전체 URL | `review_photo.image_key` |
| `reviewId` | Number | O | 사진이 달린 리뷰 ID | `review_photo.review_id` |
| `sortOrder` | Number | O | 리뷰 안에서의 순서(1~10) | `review_photo.sort_order` |
| `createdAt` | String (DateTime) | O | 리뷰 작성 시각(+09:00) | `review.created_at` |

정렬: `review.created_at` 내림차순 → `sort_order` 오름차순.

### 예시
사진이 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "photoId": 301, "url": "https://cdn.bite.example/reviews/880/1.webp", "reviewId": 880, "sortOrder": 1, "createdAt": "2026-12-06T16:10:02+09:00" },
      { "photoId": 302, "url": "https://cdn.bite.example/reviews/880/2.webp", "reviewId": 880, "sortOrder": 2, "createdAt": "2026-12-06T16:10:02+09:00" }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 84,
    "hasNext": true
  }
}
```

사진이 없을 때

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
- `STORE_NOT_FOUND`: 없는 가게

## 비고
- `review.status=VISIBLE`이고 작성자가 `ACTIVE`인 리뷰의 사진만 준다. 리뷰에 연결되지 않은 사진(`review_id IS NULL`)은 뺀다.
- 폐업 가게도 조회된다.
