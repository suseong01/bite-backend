# API-AUTH-016 프로필 사진을 삭제하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/profile-image` |
| Method | DELETE |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-013](../../features/auth/FUNC-AUTH-013.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 내 프로필 사진을 지워 기본 이미지로 되돌린다. `member.profile_image_key`를 `NULL`로 바꾸고 S3 객체를 지운다 |
| 쓰는 곳 | MY 회원 정보 수정 화면(S09)의 프로필 사진 영역 "기본 이미지로" |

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
없음 (`data: null`). DB: `member.profile_image_key = NULL`

### 예시
사진이 있었을 때 / 이미 없을 때 (같은 응답)

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null
}
```

## 에러 응답
- `MEMBER_NOT_FOUND`: 없거나 탈퇴한 회원

## 비고
- 멱등이다. 사진이 이미 없어도 성공으로 응답한다.
- DB를 먼저 커밋하고 S3 객체를 지운다. S3 삭제가 실패해도 응답은 성공이고 남은 키는 로그로 남긴다.
- 기본 이미지는 프론트가 `profileImageUrl=null`을 보고 보여 준다.
