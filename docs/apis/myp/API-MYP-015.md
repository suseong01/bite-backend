# API-MYP-015 저장 목록 상세를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wish-lists/{listId}` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-012](../../features/myp/FUNC-MYP-012.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장 목록의 이름·메모·가게 수와 담긴 가게를 담은 순서(최근 먼저)로 페이지 단위로 돌려준다. 카테고리로 거르고 가게 이름으로 검색할 수 있다. 지도 핀을 찍을 좌표와 평점·썸네일을 함께 준다 |
| 쓰는 곳 | 저장 목록 상세(저장목록 지도) 화면 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `listId` | Path | Number | O | 1 이상 정수 | 저장 목록 ID |
| `categoryId` | Query | Number | X | 1 이상 정수 | 기본 카테고리 필터. 기본 카테고리가 아닌 ID는 담긴 가게가 없어 빈 목록이 나온다 |
| `keyword` | Query | String | X | 앞뒤 공백 제거 후 최대 50자. 빈 문자열이면 검색 안 함 | "목록 안에서 검색". 가게 이름에 포함된 글자(부분 일치) |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `listId` | Number | O | 목록 ID | `wish_list.id` |
| `name` | String | O | 목록 이름 | `wish_list.name` |
| `memo` | String | X | 목록 메모. 없으면 `null` | `wish_list.memo` |
| `storeCount` | Number | O | 목록에 담긴 전체 가게 수. `categoryId`·`keyword`와 관계없다 | `wish_list_item` 개수 |
| `stores` | Object | O | 담긴 가게. 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`) | |

응답 `stores.items[]` (가게 카드 간소판)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 식별자 | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `categoryName` | String | O | 기본 카테고리 이름 | `category.name` |
| `regionName` | String | O | 지역 이름. 규칙은 공통 `storeCard`의 `regionName`과 같다 | `region.name` |
| `areaName` | String | X | 동네 이름([FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null` | `store.jibun_address`, `store.road_address` |
| `roadAddress` | String | X | 도로명 주소 | `store.road_address` |
| `lat` | Number | X | 위도(WGS84, 소수 7자리). 좌표가 없는 가게는 `null`(지도 핀 제외) | `store.lat` |
| `lng` | Number | X | 경도. 좌표가 없는 가게는 `null` | `store.lng` |
| `weightedScore` | Number | X | 가중 평점. 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `thumbnailUrl` | String | X | 대표 사진. 가게의 공개(VISIBLE) 리뷰 사진 중 가장 최근 것, 없으면 저장된 TourAPI 대표사진, 둘 다 없으면 `null`. 이 API는 TourAPI를 새로 부르지 않는다 | `review_photo.image_key`, `store.image_url` |
| `thumbnailSource` | String (Enum) | X | `thumbnailUrl`의 출처. `REVIEW`, `TOUR_API`. `thumbnailUrl`이 `null`이면 `null`. | - |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`, `CLOSED` | `store.status` |
| `wishId` | Number | O | 저장 ID | `wish.id` |
| `reason` | String | X | 저장 메모. 없으면 `null` | `wish.reason` |
| `addedAt` | String (DateTime) | O | 이 목록에 담은 시각(+09:00) | `wish_list_item.created_at` |

정렬: `addedAt` 내림차순, 같으면 `wishId` 내림차순. 정렬 파라미터는 받지 않는다.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "listId": 7,
    "name": "주말 브런치",
    "memo": "홍대·연남 위주",
    "storeCount": 3,
    "stores": {
      "items": [
        {
          "storeId": 1024,
          "name": "멘야하나비 홍대점",
          "categoryName": "일식",
          "regionName": "마포구",
          "areaName": "홍대",
          "roadAddress": "서울 마포구 와우산로 00",
          "lat": 37.5563000,
          "lng": 126.9236000,
          "weightedScore": 4.312,
          "thumbnailUrl": "https://cdn.bite.example/reviews/880/1.webp",
          "thumbnailSource": "REVIEW",
          "status": "OPEN",
          "wishId": 55,
          "reason": "친구가 추천한 라멘집",
          "addedAt": "2026-12-20T15:20:00+09:00"
        }
      ],
      "page": 0,
      "size": 20,
      "totalCount": 1,
      "hasNext": false
    }
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `listId`가 숫자가 아님, `page`·`size` 범위 오류, `categoryId`가 1 미만, `keyword`가 50자 초과
- `WISH_LIST_NOT_FOUND`: 없는 목록, 다른 회원의 목록(존재를 숨김)

## 비고
- `WHERE id = ? AND member_id = 로그인 회원`으로 목록을 먼저 확인하고, 없으면 `WISH_LIST_NOT_FOUND`.
- 가게 항목은 `wish_list_item`과 `wish`, `store`, `category`, `region`을 조인해 한 번의 쿼리로 읽는다(타 도메인 테이블은 읽기 전용 조인).
- 이 응답의 가게 항목은 지도 화면에 필요한 값만 담은 간소판이다. `badges`·`rawAvg`·`reviewCount`는 주지 않는다. 저장 목록 [API-MYP-002](API-MYP-002.md)가 구현될 때 공통 `storeCard`로 맞출지 함께 정한다.
- `keyword`는 `LOCATE(#{keyword}, store.name) > 0`으로 부분 일치를 찾는다(`%`, `_`도 글자 그대로 찾는다). `#{}`만 쓴다. `categoryId`와 함께 쓰면 둘 다 만족하는 가게만 나온다.
- `storeCount`는 필터와 무관한 목록 전체 개수라서 `totalCount`(필터 적용 개수)와 다를 수 있다.
- `thumbnailUrl`·`weightedScore`는 `review_photo`·`store_score`를 `LEFT JOIN`해 한 번의 쿼리로 읽는다(N+1 방지). 타 도메인 테이블은 읽기 전용 조인이다.
- 폐업 가게도 기록으로 남겨 `status: CLOSED`로 보여 준다.
