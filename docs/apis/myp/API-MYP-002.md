# API-MYP-002 저장한 가게 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wishes` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-003](../../features/myp/FUNC-MYP-003.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내가 저장한 가고 싶은 곳을 기본 카테고리로 거르고 가게 이름으로 검색해 저장일 또는 평점순으로 페이지 단위로 돌려준다. 지도 핀을 찍을 좌표를 함께 준다. 폐업 가게도 기록으로 남겨 보여 준다 |
| 쓰는 곳 | MY(S09) "가고 싶은 곳" 탭, 저장 화면의 "전체 저장"(지도 + 목록) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `categoryId` | Query | Number | X | `type=BASE`인 카테고리 ID | 기본 카테고리 필터 |
| `keyword` | Query | String | X | 앞뒤 공백 제거 후 최대 50자. 빈 문자열이면 검색 안 함 | 가게 이름에 포함된 글자(부분 일치) |
| `sort` | Query | String | X | `createdAt`, `weightedScore`  • `,asc`/`,desc`. 기본 `createdAt,desc` | 정렬. 같으면 `wishId` 내림차순 |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

### Body
없음

## Response
### 응답 필드
응답 `data`: 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`)

응답 `items[]`: storeCard 전체 필드([API-STORE-001](../store/API-STORE-001.md) 표와 같음) + 아래 필드

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `lat` | Number | X | 위도(WGS84, 소수 7자리). 좌표가 없는 가게는 `null`(지도 핀 제외) | `store.lat` |
| `lng` | Number | X | 경도. 좌표가 없는 가게는 `null` | `store.lng` |
| `wishId` | Number | O | 저장 ID | `wish.id` |
| `reason` | String | X | 메모. 없으면 `null` | `wish.reason` |
| `wishedAt` | String (DateTime) | O | 저장 시각(+09:00) | `wish.created_at` |

### 예시
저장한 가게가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "storeId": 1024,
        "name": "멘야하나비 홍대점",
        "categoryName": "일식",
        "specialtyName": "라멘",
        "regionName": "마포구",
        "areaName": "홍대",
        "roadAddress": "서울 마포구 와우산로 00",
        "thumbnailUrl": "https://cdn.bite.example/reviews/880/1.webp",
        "thumbnailSource": "REVIEW",
        "weightedScore": 4.312,
        "reviewCount": 57,
        "status": "OPEN",
        "badges": { "ranking": null, "bite100": [], "awards": [] },
        "lat": 37.5563000,
        "lng": 126.9236000,
        "wishId": 55,
        "reason": "친구가 추천한 라멘집",
        "wishedAt": "2026-12-10T14:10:00+09:00"
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

저장한 가게가 없을 때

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
- `INVALID_INPUT`: 형식·범위 오류, 없는 `categoryId`, `keyword`가 50자 초과
- `INVALID_SORT`: 허용하지 않는 정렬

## 비고
- 본인 저장 목록만 돌려준다. 다른 회원의 저장 목록 조회 API는 없다.
- 폐업 가게는 `status=CLOSED`로 함께 나온다.
- `keyword`는 `LOCATE(#{keyword}, store.name) > 0`으로 부분 일치를 찾는다(`%`, `_`도 글자 그대로 찾는다). `categoryId`와 함께 쓰면 둘 다 만족하는 가게만 나오고, `totalCount`는 검색 결과 개수다.
- `lat`·`lng`는 [API-MYP-015](API-MYP-015.md)와 같은 형식이다. `storeCard`에는 없는 필드라 이 API에서만 덧붙인다.
- 평점 정렬에서 `null`(리뷰 없음)은 맨 뒤에 둔다.
