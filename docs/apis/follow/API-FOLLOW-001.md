# API-FOLLOW-001 회원을 팔로우하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/followings/{memberId}` |
| Method | PUT |
| 도메인 | FOLLOW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-001](../../features/follow/FUNC-FOLLOW-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 회원이 다른 회원을 팔로우한다. PUT이므로 이미 팔로우 중이어도 같은 결과(성공)를 돌려준다(멱등). 팔로워 수는 다음 날 배치부터 리뷰어 가중치에 반영된다(작성 리뷰가 1건 이상인 팔로워만 센다) |
| 쓰는 곳 | 팔로우 목록 화면(S14)의 팔로워·팔로잉 목록과 닉네임 검색 결과 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 필수 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `memberId` | Path | Number | O | 1 이상 정수, 본인 ID 아님 | 팔로우할 회원 ID |

예시

```javascript
PUT /api/me/followings/7
Authorization: Bearer eyJhbGciOi...
```

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). 새로 팔로우했는지, 이미 팔로우 중이었는지 구분하지 않는다.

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
- `SELF_FOLLOW`: 본인 ID로 요청
- `MEMBER_NOT_FOUND`: 없는 회원 또는 탈퇴(`WITHDRAWN`) 회원

## 비고
- 저장: `INSERT IGNORE INTO member_follow(follower_id, following_id)` 형태로 PK `(follower_id, following_id)` 중복을 DB가 막는다. 동시에 두 번 눌러도 한 행만 남는다.
- 검사 순서: 본인 여부(`SELF_FOLLOW`) → 대상 존재·ACTIVE(`MEMBER_NOT_FOUND`) → 저장. DB에도 `ck_follow_not_self` CHECK가 있다.
- 팔로우는 공개 콘텐츠를 쓰는 기능이 아니라서 제재 확인(`MEMBER_SANCTIONED`) 대상이 아니다.
- 알림은 보내지 않는다.
