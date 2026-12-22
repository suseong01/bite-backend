# API-REVIEW-009 내 리뷰 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/reviews` |
| Method | GET |
| 도메인 | REVIEW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-009](../../features/review/FUNC-REVIEW-009.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 쓴 리뷰를 연도·음식 종류·별점 구간으로 거르고 최신순 또는 별점순으로 페이지 단위로 돌려준다. 내 리뷰 지도와 같은 `year`·`categoryId` 조건을 쓴다. 숨김 처리된 내 리뷰도 상태와 함께 보여 준다 |
| 쓰는 곳 | 내 리뷰 목록, S09 MY 별점 분포 막대 클릭, S13 내 리뷰 지도 목록 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 회원만 호출 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `year` | Integer | X | 2000 이상, 올해 이하 | 작성 연도(KST) |
| `categoryId` | Integer | X | `kind=BASE` | 가게 기본 카테고리 |
| `ratingMin` | Number | X | 1.0~5.0, 0.1 단위 | 별점 하한(포함) |
| `ratingMax` | Number | X | 1.0~5.0, 0.1 단위, `ratingMin` 이상 | 별점 상한(포함) |
| `sort` | String | X | `createdAt`, `rating` 뒤에 `,asc`/`,desc`를 붙임. 기본 `createdAt,desc` | 정렬. 같으면 `reviewId` 내림차순 |
| `page` | Integer | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Integer | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/me/reviews?year=2026&ratingMin=3.5&ratingMax=3.9&sort=createdAt,desc
```

## Response
### 응답 필드
`data` = 공통 페이지 응답. `items[]` = reviewCard + 아래 필드. `store` 객체는 reviewCard의 `{storeId, name}`에 지도 연동용 필드를 더한다.

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `status` | String | `VISIBLE`, `HIDDEN`. `HIDDEN`이면 "관리자에 의해 숨겨진 리뷰" 표시 | `review.status` |
| `store.categoryName` | String | 기본 카테고리 이름 | `category.name` |
| `store.regionName` | String | 지역 이름. 서울은 구, 그 외는 상위 시도([공통 규약](../conventions.md)의 `regionName`과 같은 규칙) | `region.name` (서울은 `store.region_id`의 행, 그 외는 그 행의 `parent_id`가 가리키는 시도 행) |
| `store.areaName` | String \| null | 동네 이름([FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null`이고 화면은 `regionName`을 보여 준다 | `store.jibun_address`, `store.road_address`에서 계산 |
| `store.status` | String | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `store.lat` | Number \| null | 위도(소수 7자리). 좌표 없으면 `null`(지도 보기 버튼 비활성) | `store.lat` |
| `store.lng` | Number \| null | 경도(소수 7자리) | `store.lng` |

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
        "rating": 3.8,
        "content": "국물이 진하고 면이 쫄깃했다",
        "menus": ["시오라멘"],
        "photos": [ { "photoId": 7001, "url": "https://cdn.bite.example/reviews/2026/12/3f2a9c1e.jpg", "sortOrder": 1 } ],
        "createdAt": "2026-12-10T14:20:00+09:00",
        "reviewer": { "memberId": 7, "nickname": "라멘러버", "profileImageUrl": null, "expertCategories": ["일식"] },
        "store": {
          "storeId": 1024,
          "name": "멘야하나비 홍대점",
          "categoryName": "일식",
          "regionName": "마포구",
          "areaName": "홍대",
          "status": "OPEN",
          "lat": 37.5563120,
          "lng": 126.9236410
        },
        "status": "VISIBLE"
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
- `INVALID_INPUT`: `year`·별점 범위·단위 오류, `ratingMin > ratingMax`, 잘못된 `categoryId`, `page`·`size` 범위 오류
- `INVALID_SORT`: 허용하지 않는 정렬

## 비고
- 조건: `review.member_id` = 로그인 회원. 인덱스 `idx_review_member_time`.
- 숨김 리뷰는 목록에는 나오지만 지도·요약·MY 통계에는 빠진다(작성자가 수정·삭제할 수 있게 하려는 것).
- MY 분포 막대 연동: 마지막 구간은 `ratingMin=4.5&ratingMax=5.0`, 나머지는 `from`~`from+0.4`.
- 지도 연동: `store.lat`·`lng`로 지도를 이동하고 [API-MYP-010](../myp/API-MYP-010.md)를 화면 영역으로 호출한다.
