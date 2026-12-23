# API-STORE-008 홈 아이콘 메뉴에 쓰는 테마 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/themes` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-014](../../features/store/FUNC-STORE-014.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 사용 중인 테마(혼밥, 데이트, 노포 등)를 표시 순서대로 돌려준다. 테마 구성은 관리 데이터(`theme`)로 둔다 |
| 쓰는 곳 | 홈(S01) 테마 아이콘 메뉴. 아이콘을 누르면 [API-STORE-009](API-STORE-009.md)로 테마 가게 목록을 연다 |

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
| `items` | Array | O | 테마 목록. 없으면 `[]` |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `themeId` | Number | O | 테마 ID | `theme.id` |
| `name` | String | O | 테마 이름 | `theme.name` |
| `icon` | String | X | 아이콘 이름(프론트 아이콘 세트 키). 없으면 기본 아이콘 | `theme.icon` |
| `storeCount` | Number | O | 이 테마의 영업 중(휴업 포함) 가게 수 | `theme_store` 개수 |

정렬: `theme.sort_order` 오름차순, 같으면 `themeId` 오름차순.

### 예시
테마가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "themeId": 1, "name": "혼밥", "icon": "solo", "storeCount": 42 },
      { "themeId": 2, "name": "노포", "icon": "old", "storeCount": 18 }
    ]
  }
}
```

테마가 없을 때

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
- 활성(`theme.is_active=true`) 테마만 준다.
- 테마 등록·수정 화면은 MVP에 없고 DB 시드 데이터로 관리한다.
- 바뀌는 일이 드물어 응답을 짧게 캐시할 수 있다(10분).
