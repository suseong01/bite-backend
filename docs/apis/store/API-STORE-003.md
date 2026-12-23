# API-STORE-003 지도 화면 범위(남서·북동 좌표) 안의 영업 중 가게를 마커용으로 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/map` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-006](../../features/store/FUNC-STORE-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 지도 화면에 보이는 사각형(남서·북동 좌표) 안의 영업 중(휴업 포함) 가게를 마커에 필요한 값만 가볍게 돌려준다. 지도를 움직이거나 확대·축소가 끝날 때마다 다시 호출한다 |
| 쓰는 곳 | 지도 탐색 화면(S03). 마커를 누르면 하단 카드에 가게 요약을 띄우고 상세로 이동 |

## Headers
없음

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `swLat` | Query | Number | O | -90~90, `neLat`보다 작음 | 남서쪽 위도 |
| `swLng` | Query | Number | O | -180~180, `neLng`보다 작음 | 남서쪽 경도 |
| `neLat` | Query | Number | O | -90~90 | 북동쪽 위도 |
| `neLng` | Query | Number | O | -180~180 | 북동쪽 경도 |
| `categoryId` | Query | Number | X | `type=BASE`인 카테고리 ID | 기본 카테고리 필터 |
| `limit` | Query | Number | X | 1~500, 기본 200 | 최대 마커 수 |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 마커 목록. 없으면 `[]` |
| `truncated` | Boolean | O | 범위 안 가게가 `limit`보다 많아 일부만 줬으면 `true`. 화면은 "지도를 확대해 보세요"를 안내 |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 ID | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `lat` | Number | O | 위도, 소수 7자리 | `store.lat` |
| `lng` | Number | O | 경도, 소수 7자리 | `store.lng` |
| `categoryId` | Number | O | 기본 카테고리 ID(마커 아이콘 결정) | `store.category_id` |
| `weightedScore` | Number | X | 가중 평점, 소수 셋째 자리. 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `rankBadge` | Boolean | O | 최신 `REALTIME` 랭킹 Top 100에 한 번이라도 들었으면 `true` | `ranking` |

`limit`를 넘으면 `weightedScore` 높은 순(`null`은 뒤)으로 자른다.

### 예시
범위 안 가게가 적을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "storeId": 1024, "name": "멘야하나비 홍대점", "lat": 37.5563120, "lng": 126.9236410, "categoryId": 3, "weightedScore": 4.312, "rankBadge": true },
      { "storeId": 1311, "name": "연남동 국밥집", "lat": 37.5601550, "lng": 126.9250030, "categoryId": 1, "weightedScore": null, "rankBadge": false }
    ],
    "truncated": false
  }
}
```

개수 제한에 걸렸을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "storeId": 1024, "name": "멘야하나비 홍대점", "lat": 37.5563120, "lng": 126.9236410, "categoryId": 3, "weightedScore": 4.312, "rankBadge": true }
    ],
    "truncated": true
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 좌표 누락, 숫자가 아님, 범위 밖, 남서가 북동보다 크거나 같음, `limit` 범위 오류, 없는 `categoryId`

## 비고
- 폐업 가게와 좌표가 없는 가게(`geocode_status`가 `OK`가 아님)는 뺀다.
- 가까운 마커 묶기(클러스터)는 프론트가 카카오 지도 기능으로 한다.
- `(lat, lng)` 인덱스로 사각형 범위를 먼저 거른다.
- 페이징하지 않는다.
