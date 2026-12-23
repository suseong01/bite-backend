# API-COMMON-002 전국 > 시도 > 시군구 지역을 트리로 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/regions` |
| Method | GET |
| 도메인 | COMMON |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-COMMON-003](../../features/common/FUNC-COMMON-003.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 전국(`COUNTRY`) → 시도(`SIDO`) → 시군구(`SIGUNGU`)로 이어지는 지역 트리를 돌려준다. MVP 데이터는 전국 시도와 시군구(시 단위)다 |
| 쓰는 곳 | 가게 목록 지역 필터, 랭킹·BITE 100 지역 탭, 테마 가게 지역 필터, 내 리뷰 지도 |

## Headers
없음

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 최상위 지역 목록. 항상 전국 1개 |

응답 지역 노드 (`items[]`, `children[]` 공통)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `regionId` | Number | O | 지역 ID. 전국은 `1` | `region.id` |
| `name` | String | O | 이름 | `region.name` |
| `level` | String (Enum) | O | `COUNTRY`, `SIDO`, `SIGUNGU` | `region.level` |
| `children` | Array | O | 하위 지역. 없으면 `[]` | `region.parent_id` |

정렬: 각 단계에서 이름 가나다순.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "regionId": 1,
        "name": "전국",
        "level": "COUNTRY",
        "children": [
          {
            "regionId": 2,
            "name": "서울특별시",
            "level": "SIDO",
            "children": [
              { "regionId": 3, "name": "강남구", "level": "SIGUNGU", "children": [] },
              { "regionId": 10, "name": "마포구", "level": "SIGUNGU", "children": [] }
            ]
          },
          {
            "regionId": 30,
            "name": "부산광역시",
            "level": "SIDO",
            "children": [
              { "regionId": 31, "name": "해운대구", "level": "SIGUNGU", "children": [] }
            ]
          }
        ]
      }
    ]
  }
}
```

## 에러 응답
- 이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 전국(`regionId=1`)이 목록·랭킹의 기본 지역이다. 상위 지역을 고르면 그 아래 모든 지역의 가게를 포함한다.
- 가게는 항상 시군구(`SIGUNGU`)에 연결된다(`store.region_id`). 시 아래 일반구는 두지 않고 시 단위까지만 저장한다(예: 수원시). 시군구가 없는 세종특별자치시는 같은 이름의 시군구 행 하나를 둔다.
- 이 응답은 저장 단위를 그대로 보여 준다. 화면 표시(서울은 구, 그 외는 시도 단위로 묶기)는 응답을 받은 쪽이 한다.
- 거의 바뀌지 않아 서버는 메모리 캐시, 프론트는 앱 실행 동안 캐시한다.
