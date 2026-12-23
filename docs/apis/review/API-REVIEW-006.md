# API-REVIEW-006 리뷰를 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/reviews/{reviewId}` |
| Method | DELETE |
| 도메인 | REVIEW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-REVIEW-004](../../features/review/FUNC-REVIEW-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 리뷰를 실제로 삭제한다. 메뉴·사진·북마크·반영도 행이 함께 지워지고, 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다 |
| 쓰는 곳 | 내 리뷰 목록, 리뷰 상세·수정 화면 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 회원만 호출 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `reviewId` | Long | O | 1 이상 정수 | 삭제할 리뷰 |

예시

```javascript
DELETE /api/reviews/880
```

## Response
### 응답 필드
`data`: `null`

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
- `INVALID_INPUT`: `reviewId` 형식 오류
- `REVIEW_NOT_FOUND`: 없거나 이미 지운 리뷰, 다른 회원의 숨김 리뷰
- `FORBIDDEN`: 다른 회원의 공개 리뷰

## 비고
- 트랜잭션 안에서 사진 S3 키 목록을 먼저 읽고 `DELETE FROM review WHERE id = ? AND member_id = ?`를 실행한다. FK ON DELETE CASCADE로 `review_menu`, `review_photo`, `review_bookmark`, `review_report`, `review_weight`가 함께 지워진다.
- 커밋 후 사진 S3 객체를 지운다. 실패하면 로그만 남긴다.
- 제재 중인 회원도 자기 리뷰는 지울 수 있다(`MEMBER_SANCTIONED` 대상 아님). 숨김 리뷰도 작성자는 지울 수 있다.
- 같은 가게에 다시 리뷰를 쓸 수 있다(UNIQUE 행이 사라짐). 다시 쓸 때는 위치 인증을 다시 한다.
