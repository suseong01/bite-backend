# API-STORE-013 내가 최근 본 가게 목록(최신 20개)을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/recent-views` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-016](../../features/store/FUNC-STORE-016.md), [FUNC-COMMON-004](../../features/common/FUNC-COMMON-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 회원이 최근 상세를 본 가게를 최신순으로 최대 20개 돌려준다. 기록은 [API-STORE-005](API-STORE-005.md) 조회 때 쌓인다 |
| 쓰는 곳 | 검색 화면(S02) 하단 "최근 본 가게", MY 화면의 최근 본 가게 |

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

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 최근 본 가게, 최신순 최대 20개. 없으면 `[]` |

응답 `items[]`: storeCard 전체 필드([API-STORE-001](API-STORE-001.md) 표와 같음) + 아래 필드

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `viewedAt` | String (DateTime) | O | 마지막으로 본 시각(+09:00) | `recent_view.viewed_at` |

### 예시
기록이 있을 때 (폐업 가게 포함)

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
        "viewedAt": "2026-12-10T13:40:12+09:00"
      },
      {
        "storeId": 3001,
        "name": "옛날분식",
        "categoryName": "분식",
        "specialtyName": null,
        "regionName": "종로구",
        "areaName": null,
        "roadAddress": "서울 종로구 종로 00",
        "thumbnailUrl": null,
        "thumbnailSource": null,
        "weightedScore": null,
        "reviewCount": 0,
        "status": "CLOSED",
        "badges": { "ranking": null, "bite100": [], "awards": [] },
        "viewedAt": "2026-12-08T09:15:00+09:00"
      }
    ]
  }
}
```

기록이 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": []
  }
}
```

## 에러 응답
- 이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 폐업한 가게도 목록에 남기고 `status=CLOSED`로 보여 준다. 화면은 "폐업" 표시를 붙인다.
- 같은 가게를 다시 보면 새 행 대신 `viewed_at`만 갱신한다(`UNIQUE(member_id, store_id)`).
- 비회원의 최근 본 가게는 서버에 저장하지 않는다.
- 개별·전체 삭제 API는 MVP에 없다. 필요 여부는 [FUNC-STORE-016](../../features/store/FUNC-STORE-016.md)의 미확정 사항에서 다룬다.
