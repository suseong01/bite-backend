# API-MYP-004 가고 싶은 곳을 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/wishes/{wishId}` |
| Method | DELETE |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-002](../../features/myp/FUNC-MYP-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 저장한 가고 싶은 곳을 지운다(저장 해제) |
| 쓰는 곳 | 가게 상세(S04)의 저장(하트) 버튼 해제, MY(S09) "가고 싶은 곳" 항목 삭제 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `wishId` | Path | Number | O | 1 이상 정수 | 저장 ID(가게 상세 `my.wishId` 또는 목록 `wishId`) |

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). DB: `wish` 행 삭제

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
- `INVALID_INPUT`: `wishId`가 숫자가 아님
- `WISH_NOT_FOUND`: 없거나 이미 지운 저장, 다른 회원의 저장(존재를 숨김)

## 비고
- `DELETE ... WHERE id = ? AND member_id = 로그인 회원`. 지운 행이 0이면 `WISH_NOT_FOUND`.
- 프론트는 `WISH_NOT_FOUND`를 받아도 저장 해제 상태로 표시한다(연속 클릭 대비).
- 저장을 지우면 내 맛집 지도([API-MYP-005](API-MYP-005.md))에서도 핀이 사라진다.
