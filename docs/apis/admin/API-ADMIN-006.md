# API-ADMIN-006 가게 좌표를 수동 보정하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/stores/{storeId}/location` |
| Method | PATCH |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-006](../../features/admin/FUNC-ADMIN-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 관리자가 좌표가 없거나 잘못된 가게의 위도·경도를 직접 입력해 고치고, 필요하면 카카오 장소 ID를 함께 연결한다. 보정한 가게는 지도·내 주변 검색과 리뷰 위치 인증 대상이 된다 |
| 쓰는 곳 | 관리자 화면(S12) 가게 위치 보정 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |
| Content-Type | `application/json` | O |  |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 1 이상 | 보정할 가게 ID |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `lat` | Number | O | 33.0~39.0, 소수 7자리 이하 | 위도(WGS84) |
| `lng` | Number | O | 124.0~132.0, 소수 7자리 이하 | 경도(WGS84) |
| `kakaoPlaceId` | String | X | 숫자만, 1~30자 | 카카오 장소 ID. 보내면 매칭 완료로 바꾼다. 생략하면 매칭 정보는 그대로 둔다 |

예시

좌표만 보정

```json
{
  "lat": 37.5701234,
  "lng": 126.9912345
}
```

좌표와 카카오 장소 함께 연결

```json
{
  "lat": 37.5627302,
  "lng": 126.9856214,
  "kakaoPlaceId": "10332413"
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `storeId` | Number | 가게 ID | `store.id` |
| `lat` | Number | 저장된 위도 | `store.lat` |
| `lng` | Number | 저장된 경도 | `store.lng` |
| `geocodeStatus` | String (Enum) | 항상 `OK` | `store.geocode_status` |
| `kakaoPlaceId` | String \| null | 카카오 장소 ID | `store.kakao_place_id` |
| `kakaoPlaceUrl` | String \| null | 카카오 장소 URL | `store.kakao_place_url` |
| `kakaoMatchStatus` | String (Enum) | `MATCHED`, `PENDING`, `NONE` | `store.kakao_match_status` |

### 예시
좌표만 보정

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "storeId": 5531,
    "lat": 37.5701234,
    "lng": 126.9912345,
    "geocodeStatus": "OK",
    "kakaoPlaceId": null,
    "kakaoPlaceUrl": null,
    "kakaoMatchStatus": "NONE"
  }
}
```

카카오 장소 함께 연결

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "storeId": 812,
    "lat": 37.5627302,
    "lng": 126.9856214,
    "geocodeStatus": "OK",
    "kakaoPlaceId": "10332413",
    "kakaoPlaceUrl": "https://place.map.kakao.com/10332413",
    "kakaoMatchStatus": "MATCHED"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `lat`·`lng` 누락, 범위 밖, 소수 7자리 초과, `kakaoPlaceId` 형식 위반
- `STORE_NOT_FOUND`: 없는 가게 ID

## 비고
- 저장 값: `lat`, `lng`, `geocode_status=OK`, `location_fixed_at`=처리 시각. `kakaoPlaceId`를 보내면 `kakao_place_id`, `kakao_place_url`(`https://place.map.kakao.com/{id}`), `kakao_match_status=MATCHED`도 함께 바꾼다.
- 범위(위도 33~39, 경도 124~132)는 대한민국 영역을 넉넉히 감싼 값으로, 위경도를 뒤바꿔 넣는 실수를 막는다.
- `location_fixed_at`이 있는 가게는 다음 STORE_SYNC에서 좌표·`geocode_status`를 덮어쓰지 않는다([FUNC-STORE-001](../../features/store/FUNC-STORE-001.md) 4항, ERD 15항). 공공데이터 원본 좌표 `src_x`, `src_y`는 그대로 둔다.
- 이미 작성된 리뷰의 `location_verified_by`(예: EXEMPT)는 바꾸지 않는다. 보정 이후 작성하는 리뷰부터 위치 인증을 받는다.
- 폐업 가게도 보정할 수 있다(지도에는 OPEN만 나오므로 화면 영향은 없음).
- 같은 값으로 다시 보내도 에러 없이 같은 결과를 돌려준다.
