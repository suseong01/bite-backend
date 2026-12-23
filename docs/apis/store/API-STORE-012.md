# API-STORE-012 내 최근 검색어를 모두 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/search-histories` |
| Method | DELETE |
| 도메인 | STORE |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-016](../../features/store/FUNC-STORE-016.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 최근 검색어를 모두 지운다 |
| 쓰는 곳 | 검색 화면(S02) 최근 검색어 영역의 "전체 삭제" |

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

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `deletedCount` | Number | O | 지운 기록 수. 원래 없었으면 `0` | `search_history` |

### 예시
기록이 있었을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "deletedCount": 7
  }
}
```

기록이 없었을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "deletedCount": 0
  }
}
```

## 에러 응답
- 이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 멱등이다. 기록이 없어도 성공이다.
- 로그인 회원의 기록만 지운다(`WHERE member_id = 로그인 회원`).
- 확인 창은 프론트에서 띄운다.
