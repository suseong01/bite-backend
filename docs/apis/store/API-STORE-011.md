# API-STORE-011 최근 검색어 하나를 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/search-histories/{historyId}` |
| Method | DELETE |
| 도메인 | STORE |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-016](../../features/store/FUNC-STORE-016.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 최근 검색어 하나를 지운다 |
| 쓰는 곳 | 검색 화면(S02) 최근 검색어 항목의 "×" 버튼 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `historyId` | Path | Number | O | 1 이상 정수 | 지울 검색 기록 ID |

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `search_history` 행 삭제

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null
}
```

## 에러 응답
- `INVALID_INPUT`: `historyId`가 숫자가 아님
- `HISTORY_NOT_FOUND`: 없는 기록, 이미 지운 기록, 다른 회원의 기록(존재를 숨김)

## 비고
- `DELETE ... WHERE id = ? AND member_id = 로그인 회원`으로 지워, 다른 회원의 기록은 지울 수 없다. 지운 행이 0이면 `HISTORY_NOT_FOUND`.
- 프론트는 `HISTORY_NOT_FOUND`를 받아도 목록에서 그 항목을 지운다.
