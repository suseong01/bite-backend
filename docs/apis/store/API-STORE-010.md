# API-STORE-010 내 최근 검색어 목록(최신 10개)을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/search-histories` |
| Method | GET |
| 도메인 | STORE |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-016](../../features/store/FUNC-STORE-016.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 회원의 최근 검색어를 최신순으로 최대 10개 돌려준다. 비회원의 최근 검색어는 서버에 저장하지 않고 브라우저 localStorage로 화면에서만 관리한다 |
| 쓰는 곳 | 검색 화면(S02) 입력창을 눌렀을 때 "최근 검색어" 목록 |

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
| `items` | Array | O | 최근 검색어, 최신순 최대 10개. 없으면 `[]` |

응답 `items[]`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `historyId` | Number | O | 기록 ID(개별 삭제에 사용) | `search_history.id` |
| `keyword` | String | O | 검색어 | `search_history.keyword` |
| `searchedAt` | String (DateTime) | O | 마지막 검색 시각(+09:00) | `search_history.searched_at` |

### 예시
기록이 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "historyId": 41, "keyword": "라멘", "searchedAt": "2026-12-10T13:20:00+09:00" },
      { "historyId": 37, "keyword": "을지로 노포", "searchedAt": "2026-12-09T19:02:11+09:00" }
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
- 저장은 [API-STORE-001](API-STORE-001.md)가 한다. 같은 검색어는 새 행 대신 시각만 갱신한다(`UNIQUE(member_id, keyword)`).
- 저장할 때 11번째 이후 오래된 기록을 지워 회원별 10개를 넘지 않게 한다.
- 로그인 후에도 브라우저의 비회원 기록을 서버로 옮기지 않는다.
