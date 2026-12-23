# API-MYP-014 내 저장 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 만든 저장 목록을 목록별 담긴 가게 수·대표 사진과 함께 돌려주고, "전체 저장" 개수와 대표 사진도 같이 준다 |
| 쓰는 곳 | 저장 화면 목록 탭, 가게를 담을 목록 고르기 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `totalWishCount` | Number | O | "전체 저장" 카드의 개수. 내가 저장(wish)한 가게 전체 수. 실제 목록이 아니다 | `wish` 개수 |
| `totalThumbnails` | Array<String> | O | "전체 저장" 카드의 대표 사진(전체 URL), 최대 4장. 없으면 `[]` | `review_photo.image_key` |
| `items` | Array | O | 내 저장 목록. 없으면 `[]` |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `listId` | Number | O | 목록 ID | `wish_list.id` |
| `name` | String | O | 목록 이름 | `wish_list.name` |
| `memo` | String | X | 목록 메모. 없으면 `null` | `wish_list.memo` |
| `storeCount` | Number | O | 담긴 가게 수 | `wish_list_item` 개수 |
| `thumbnails` | Array<String> | O | 목록 카드의 대표 사진(전체 URL), 최대 4장. 없으면 `[]` | `review_photo.image_key` |
| `createdAt` | String (DateTime) | O | 만든 시각(+09:00) | `wish_list.created_at` |
| `updatedAt` | String (DateTime) | O | 수정 시각(+09:00) | `wish_list.updated_at` |

`thumbnails`: 목록에 담은 가게를 담은 시각 최근 순으로 보고, 가게마다 공개(VISIBLE) 리뷰 사진 중 가장 최근 1장을 모은다. 사진이 없는 가게는 건너뛰고 4장이 차면 멈춘다.

`totalThumbnails`: 내가 저장한 가게를 저장 시각 최근 순(같으면 `wishId` 내림차순)으로 보고, 사진 고르는 규칙은 `thumbnails`와 같다. 저장 목록이 하나도 없어도 저장한 가게가 있으면 채운다.

정렬: `createdAt` 내림차순, 같으면 `listId` 내림차순. 페이징은 하지 않는다.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "totalWishCount": 12,
    "totalThumbnails": ["https://cdn.bite.example/reviews/880/1.webp"],
    "items": [
      {
        "listId": 7,
        "name": "주말 브런치",
        "memo": "홍대·연남 위주",
        "storeCount": 3,
        "thumbnails": ["https://cdn.bite.example/reviews/880/1.webp"],
        "createdAt": "2026-12-20T15:10:00+09:00",
        "updatedAt": "2026-12-20T15:10:00+09:00"
      }
    ]
  }
}
```

## 에러 응답
공통 코드만 발생한다.

## 비고
- 담긴 가게 수는 `wish_list_item`을 `LEFT JOIN ... GROUP BY`로 한 번에 센다(목록마다 따로 세지 않는다).
- 탈퇴·폐업 여부와 관계없이 담긴 항목은 모두 센다.
- `thumbnails`는 목록마다 따로 조회하지 않고 회원의 전체 목록을 한 번에 읽어 가게별 최신 사진 1장을 `ROW_NUMBER()`로 고른 뒤 목록당 4장으로 자른다(N+1 방지). 타 도메인 테이블(`review_photo`)은 읽기 전용 조인이다.
- `totalWishCount`는 `SELECT COUNT(*) FROM wish WHERE member_id = 로그인 회원`이다. 읽기만 한다.
- `totalThumbnails`는 `wish`에서 내 저장만 읽어 가게별 최신 사진 1장을 고르고 4장으로 자른다(쿼리 1번).
