# API-ADMIN-008 가게 수상 태그를 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/store-awards/{awardId}` |
| Method | DELETE |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-015](../../features/store/FUNC-STORE-015.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 관리자가 잘못 등록했거나 취소된 외부 수상 이력을 지운다 |
| 쓰는 곳 | 관리자 가게 관리 화면(S12) 수상 목록의 "삭제" |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `awardId` | Path | Number | O | 1 이상 정수 | 수상 이력 ID(`store_award.id`) |

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `store_award` 행 삭제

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
- `INVALID_INPUT`: `awardId`가 숫자가 아님
- `AWARD_NOT_FOUND`: 없거나 이미 지운 이력

## 비고
- 물리 삭제한다. 화면 반영은 즉시다.
- 경로는 `/api/admin/store-awards/{awardId}`다. 등록([API-ADMIN-007](API-ADMIN-007.md)) 응답의 `awardId`를 쓴다.
