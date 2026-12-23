# API-ADMIN-005 좌표 변환 실패·매칭 대기 가게를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/stores/unmatched` |
| Method | GET |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-006](../../features/admin/FUNC-ADMIN-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 좌표가 없거나 좌표 변환에 실패한 가게, 카카오 장소 매칭이 대기·실패인 가게를 관리자가 모아 본다. 이 가게들은 지도·내 주변 검색에 나오지 않으므로, 관리자가 목록을 보고 좌표 보정 API([API-ADMIN-006](API-ADMIN-006.md))로 고친다 |
| 쓰는 곳 | 관리자 화면(S12) 가게 위치 보정 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |

## Request
### Path / Query Parameter
Path Parameter

없음

Query Parameter

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `geocodeStatus` | String (Enum) | X | `MISSING`, `FAILED` | 좌표 상태 필터 |
| `kakaoMatchStatus` | String (Enum) | X | `PENDING`, `NONE` | 카카오 매칭 상태 필터 |
| `regionId` | Number | X | 존재하는 지역 ID | 지역 필터(하위 지역 포함) |
| `keyword` | String | X | 앞뒤 공백 제거 후 1~50자 | 가게명 부분 일치 |
| `page` | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Number | X | 1~50, 기본 20 | 페이지 크기 |

- 두 상태 필터를 모두 생략하면 `geocode_status IN (MISSING, FAILED) OR kakao_match_status IN (PENDING, NONE)`인 가게 전체가 대상이다.
- 하나만 주면 그 조건만, 둘 다 주면 두 조건을 모두 만족하는(AND) 가게만 돌려준다.
- 폐업 가게도 포함한다(`status`로 구분).
- 정렬은 `store.id` 오름차순 고정이다.

예시

```txt
GET /api/admin/stores/unmatched?geocodeStatus=FAILED&page=0&size=20
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array<Object> | 보정 대상 가게 목록 | - |
| `page` | Number | 현재 페이지 | - |
| `size` | Number | 페이지 크기 | - |
| `totalCount` | Number | 전체 건수 | - |
| `hasNext` | Boolean | 다음 페이지 여부 | - |

`items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `storeId` | Number | 가게 ID | `store.id` |
| `name` | String | 가게명 | `store.name` |
| `categoryName` | String | 카테고리명 | `category.name` |
| `regionName` | String | 지역명 | `region.name` |
| `roadAddress` | String \| null | 도로명 주소 | `store.road_address` |
| `jibunAddress` | String \| null | 지번 주소 | `store.jibun_address` |
| `status` | String (Enum) | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `geocodeStatus` | String (Enum) | `OK`, `MISSING`, `FAILED` | `store.geocode_status` |
| `kakaoMatchStatus` | String (Enum) | `MATCHED`, `PENDING`, `NONE` | `store.kakao_match_status` |
| `lat` | Number \| null | 위도(소수 7자리). 좌표가 없으면 null | `store.lat` |
| `lng` | Number \| null | 경도(소수 7자리). 좌표가 없으면 null | `store.lng` |
| `kakaoPlaceId` | String \| null | 카카오 장소 ID | `store.kakao_place_id` |
| `syncedAt` | String (DateTime) | 마지막 공공데이터 동기화 시각(+09:00) | `store.synced_at` |

### 예시
좌표 변환 실패 가게

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "storeId": 5531,
        "name": "골목칼국수",
        "categoryName": "한식",
        "regionName": "종로구",
        "roadAddress": null,
        "jibunAddress": "서울특별시 종로구 관수동 125-3",
        "status": "OPEN",
        "geocodeStatus": "FAILED",
        "kakaoMatchStatus": "NONE",
        "lat": null,
        "lng": null,
        "kakaoPlaceId": null,
        "syncedAt": "2026-12-10T02:41:17+09:00"
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

좌표는 있으나 카카오 매칭 대기

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "storeId": 812,
        "name": "명동교자 2호점",
        "categoryName": "한식",
        "regionName": "중구",
        "roadAddress": "서울특별시 중구 명동10길 10",
        "jibunAddress": "서울특별시 중구 명동2가 25-2",
        "status": "OPEN",
        "geocodeStatus": "OK",
        "kakaoMatchStatus": "PENDING",
        "lat": 37.5627302,
        "lng": 126.9856214,
        "kakaoPlaceId": null,
        "syncedAt": "2026-12-10T02:40:05+09:00"
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 상태 필터가 허용 값이 아님(`OK`, `MATCHED` 포함), 없는 `regionId`, `keyword` 길이 위반, `page`·`size` 범위 밖

## 비고
- 카카오 장소 후보 목록은 ERD에 저장하지 않으므로 이 API는 후보를 주지 않는다. 관리자는 `kakao_place_url` 또는 카카오맵에서 직접 확인한 장소 ID를 [API-ADMIN-006](API-ADMIN-006.md)에 넣는다.
- 컬럼명 `road_address`, `jibun_address`, `lat`, `lng`, `synced_at`은 ERD의 store 테이블 기준이며, 공공데이터 원본 좌표(`src_x`, `src_y`)는 응답에 넣지 않는다.
