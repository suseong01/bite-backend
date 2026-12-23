# API-MYP-008 리뷰 북마크를 해제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-bookmarks/{reviewId}` |
| Method | DELETE |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-005](../../features/myp/FUNC-MYP-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 리뷰 북마크를 해제한다. 북마크가 없어도 그대로 성공한다(멱등) |
| 쓰는 곳 | 리뷰 카드의 북마크 버튼 해제, MY(S09) "북마크한 리뷰" 항목 해제 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `reviewId` | Path | Number | O | 1 이상 정수 | 북마크를 해제할 리뷰 ID |

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `reviewId` | Number | O | 리뷰 ID |
| `bookmarked` | Boolean | O | 항상 `false` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reviewId": 880,
    "bookmarked": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `reviewId`가 숫자가 아님

## 비고
- `DELETE FROM review_bookmark WHERE member_id = 로그인 회원 AND review_id = ?`. 지운 행이 없어도 성공이다.
- 리뷰가 숨김·삭제된 뒤에도 남은 북마크를 해제할 수 있도록 리뷰 존재 여부를 확인하지 않는다.
