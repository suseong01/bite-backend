# API-STORE-004 현재 위치 기준 반경 안 영업 중 가게를 거리순으로 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/nearby` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-007](../../features/store/FUNC-STORE-007.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 보낸 현재 위치를 기준으로 반경(500m, 1km, 3km) 안의 영업 중(휴업 포함) 가게를 가까운 순으로 페이지 단위로 돌려준다. 위치는 저장하지 않는다 |
| 쓰는 곳 | 탐색 화면(S03)의 "내 주변" 모드. 위치 권한을 허용한 경우에만 호출 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `lat` | Query | Number | O | -90~90 | 현재 위치 위도 |
| `lng` | Query | Number | O | -180~180 | 현재 위치 경도 |
| `radius` | Query | Number | O | `500`, `1000`, `3000` 중 하나 | 반경(m) |
| `categoryId` | Query | Number | X | `type=BASE`인 카테고리 ID | 기본 카테고리 필터 |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

### Body
없음

## Response
### 응답 필드
응답 `data`: 공통 페이지 응답(`items`, `page`, `size`, `totalCount`, `hasNext`)

응답 `items[]`: storeCard 전체 필드([API-STORE-001](API-STORE-001.md) 표와 같음) + 아래 필드

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `distanceM` | Number | O | 현재 위치에서 가게까지 직선거리(m, 정수, 반올림) | `store.lat`, `store.lng`로 계산 |

정렬: `distanceM` 오름차순, 같으면 `storeId` 내림차순. `sort` 파라미터는 받지 않는다.

### 예시
주변에 가게가 있을 때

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
        "thumbnailUrl": null,
        "thumbnailSource": null,
        "weightedScore": 4.312,
        "reviewCount": 57,
        "status": "OPEN",
        "badges": { "ranking": null, "bite100": [], "awards": [] },
        "distanceM": 180
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 31,
    "hasNext": true
  }
}
```

주변에 가게가 없을 때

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
- `INVALID_INPUT`: 좌표 누락·범위 밖, `radius`가 허용값이 아님, `size` 범위 오류, 없는 `categoryId`

## 비고
- 폐업 가게와 좌표가 없는 가게(`geocode_status`가 `OK`가 아님)는 뺀다.
- 반경을 감싸는 사각형으로 먼저 거른 뒤 Haversine 거리로 반경 밖을 빼고 정렬한다.
- 받은 좌표는 저장하거나 로그에 남기지 않는다.
- 위치 권한을 거부하면 프론트가 지역 선택 목록([API-STORE-001](API-STORE-001.md))으로 대신 보여 준다.
