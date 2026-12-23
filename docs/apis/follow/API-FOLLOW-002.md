# API-FOLLOW-002 회원을 언팔로우하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/followings/{memberId}` |
| Method | DELETE |
| 도메인 | FOLLOW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-001](../../features/follow/FUNC-FOLLOW-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 회원이 팔로우를 취소한다. 팔로우 중이 아니어도 같은 결과(성공)를 돌려준다(멱등). 탈퇴한 회원에 대한 남은 팔로우도 이 API로 지울 수 있다 |
| 쓰는 곳 | 팔로우 목록 화면(S14)의 팔로워·팔로잉 목록과 닉네임 검색 결과 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 필수 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `memberId` | Path | Number | O | 1 이상 정수 | 팔로우를 취소할 회원 ID |

예시

```javascript
DELETE /api/me/followings/7
Authorization: Bearer eyJhbGciOi...
```

### Body
없음

## Response
### 응답 필드
없음 (`data: null`)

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
- `INVALID_INPUT`: `memberId`가 1 이상 정수가 아님

## 비고
- 처리: `DELETE FROM member_follow WHERE follower_id = 나 AND following_id = ?`. 지운 행이 0개여도 성공이다.
- 대상의 존재·상태를 확인하지 않는다(멱등). 본인 ID로 요청해도 지울 행이 없으므로 성공이다.
- 팔로워 수 변화는 다음 날 배치부터 리뷰어 가중치에 반영된다(작성 리뷰가 1건 이상인 팔로워만 센다).
