# API-REVIEW-005 리뷰를 수정하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/reviews/{reviewId}` |
| Method | PUT |
| 도메인 | REVIEW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-003](../../features/review/FUNC-REVIEW-003.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 리뷰를 수정한다. 폼 전체(별점·본문·메뉴·특화 카테고리·사진 순서)를 다시 보내는 전체 교체 방식이다. 위치 인증은 다시 하지 않는다 |
| 쓰는 곳 | 리뷰 수정 화면 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 회원만 호출 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `reviewId` | Long | O | 1 이상 정수 | 수정할 리뷰 |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `rating` | Number | O | 1.0~5.0, 0.1 단위 | 별점 |
| `content` | String | O | 앞뒤 공백 제거 후 1~1000자 | 본문 |
| `menus` | Array\<String> | O | 최대 10개, 각 1~50자. 빈 배열 허용 | 먹은 메뉴 전체 |
| `specialtyCategoryId` | Integer \| null | O | `null` 또는 가게 기본 카테고리에서 허용되는 `SPECIALTY`([FUNC-COMMON-002](../../features/common/FUNC-COMMON-002.md) 허용표) | 특화 카테고리 |
| `photoIds` | Array\<Long> | O | 최대 10개. 이 리뷰에 이미 연결된 사진 + 본인이 이 가게로 올린 미연결 사진. 순서 = 사진 순서. 빈 배열 허용 | 수정 후 사진 전체 |

`location`은 받지 않는다.

예시

```json
{
  "rating": 4.5,
  "content": "두 번째 방문도 만족",
  "menus": ["시오라멘"],
  "specialtyCategoryId": 21,
  "photoIds": [7002, 7001, 7105]
}
```

## Response
### 응답 필드
`data` = 수정된 리뷰 상세([API-REVIEW-004](API-REVIEW-004.md) 응답과 같은 형식)

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 880,
    "rating": 4.5,
    "content": "두 번째 방문도 만족",
    "menus": ["시오라멘"],
    "photos": [
      { "photoId": 7002, "url": "https://cdn.bite.example/reviews/2026/12/8b71d0aa.png", "sortOrder": 1 },
      { "photoId": 7001, "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", "sortOrder": 2 },
      { "photoId": 7105, "url": "https://cdn.bite.example/reviews/2026/12/c0de7781.webp", "sortOrder": 3 }
    ],
    "createdAt": "2026-12-10T14:20:00+09:00",
    "reviewer": { "memberId": 7, "nickname": "라멘러버", "profileImageUrl": null, "expertCategories": ["일식"] },
    "store": { "storeId": 1024, "name": "멘야하나비 홍대점" },
    "specialtyCategoryId": 21,
    "specialtyCategoryName": "라멘",
    "locationVerifiedBy": "GPS",
    "status": "VISIBLE",
    "updatedAt": "2026-12-11T09:02:00+09:00",
    "weight": 2.150,
    "bookmarked": false,
    "mine": true
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 필수 필드 누락, 별점 범위·단위, 본문 길이, 메뉴 개수·길이, 잘못된 `specialtyCategoryId`
- `REVIEW_NOT_FOUND`: 없는 리뷰, 다른 회원의 숨김 리뷰, 탈퇴 회원 리뷰
- `FORBIDDEN`: 다른 회원의 공개 리뷰(공개 자료라 403)
- `PHOTO_NOT_FOUND`: 다른 회원 사진, 다른 가게 사진, 다른 리뷰에 연결된 사진
- `PHOTO_LIMIT_EXCEEDED`: `photoIds` 11개 이상
- `MEMBER_SANCTIONED`: 제재 중인 회원

## 비고
- 한 트랜잭션: `review` UPDATE(`rating`, `content`, `specialty_category_id`) → `review_menu` 전체 삭제 후 다시 INSERT → `photoIds`에서 빠진 기존 사진 행 삭제 → 남은·새 사진의 `review_id`·`sort_order`를 1부터 다시 채움. `sort_order` UNIQUE 충돌을 피하려고 기존 사진의 `sort_order`를 먼저 NULL로 비운 뒤 채운다.
- 빠진 사진의 S3 객체는 커밋 후 지운다. 실패하면 로그만 남기고 응답은 성공이다.
- 숨김 리뷰도 작성자는 수정할 수 있지만 `status`는 `HIDDEN` 그대로다.
- `location_verified_by`와 `created_at`은 바뀌지 않는다. 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다.
