# API-AUTH-014 회원 탈퇴 API (soft delete, 리뷰 비공개, 이메일·닉네임 익명화)

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me` |
| Method | DELETE |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-011](../../features/auth/FUNC-AUTH-011.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 본인 확인(비밀번호 재입력 또는 구글 재인증 토큰)을 마친 회원을 탈퇴 처리한다. 회원 상태를 `WITHDRAWN`으로 바꾸고 이메일·닉네임을 익명 값으로 바꿔 같은 이메일·닉네임으로 다시 가입할 수 있게 한다. 구글 연결과 Refresh Token, 프로필 사진을 지운다 |
| 쓰는 곳 | MY 회원 정보 수정 화면(S09) 하단 "탈퇴하기" → 경고 확인 → 비밀번호 입력 또는 구글 본인 확인 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `password` | String | 조건부 | `password`와 `reauthToken` 중 하나는 필수. 비밀번호가 없는 회원은 보낼 수 없음 | 현재 비밀번호 |
| `reauthToken` | String | 조건부 | [API-AUTH-013](API-AUTH-013.md)에서 받은 토큰, 발급 후 5분 이내 | 구글 재인증 토큰 |

둘 다 오면 `reauthToken`을 먼저 검증한다.

비밀번호가 있는 회원 예시

```json
{
  "password": "bite1234"
}
```

구글로만 가입한 회원 예시

```json
{
  "reauthToken": "eyJhbGciOiJIUzI1NiJ9.eyJtZW1iZXJJZCI6NDIsInB1cnBvc2UiOiJXSVRIRFJBVyJ9.xxxx"
}
```

## Response
### 응답 필드
없음 (`data: null`). 응답에 Refresh 쿠키 삭제(`Set-Cookie: refreshToken=; Max-Age=0; Path=/api/auth`)를 싣는다.

### 한 트랜잭션에서 바뀌는 데이터
| 테이블 | 처리 |
| --- | --- |
| `member` | `status=WITHDRAWN`, `withdrawn_at=NOW()`, `email=withdrawn_{id}@deleted.bite`, `nickname=탈퇴회원_{id}`, `password_hash=NULL`, `profile_image_key=NULL` |
| `social_account` | 이 회원의 행 삭제 (같은 구글 계정으로 새로 가입 가능) |
| `refresh_token` | 이 회원의 행 모두 삭제 |
| `member_follow`, `review`, `wish` 등 | 행은 남김. 조회할 때 `member.status=ACTIVE` 조건으로 빠진다 |

커밋 후 S3 프로필 객체를 삭제한다. S3 삭제가 실패해도 탈퇴는 성공으로 두고 실패 키를 로그로 남긴다.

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
- `INVALID_INPUT`: `password`와 `reauthToken`이 둘 다 없음, 비밀번호가 없는 회원이 `password`만 보냄
- `LOGIN_FAILED`: 비밀번호가 맞지 않음
- `REAUTH_REQUIRED`: 재인증 토큰 서명이 틀림, 만료됨, 토큰의 `memberId`가 로그인 회원과 다름, `purpose`가 `WITHDRAW`가 아님

## 비고
- 탈퇴는 되돌릴 수 없다. 본인 확인 없이는 처리하지 않는다.
- 탈퇴 회원의 리뷰·좋아요·팔로우는 즉시 화면과 목록, 개수에서 빠진다. 가게 평점은 다음 평점 배치([FUNC-RANKING-007](../../features/ranking/FUNC-RANKING-007.md))부터 탈퇴 회원 리뷰를 제외하고 다시 계산한다.
- 이미 발급된 Access Token은 최대 30분 남지만, 인증 필터가 매 요청 `member.status`를 확인하므로 탈퇴 직후 요청은 `UNAUTHORIZED`가 된다.
- 프론트는 성공 후 Pinia의 Access Token을 지우고 홈으로 이동한다.
- 익명 이메일은 `@deleted.bite` 도메인이라 실제 메일과 겹치지 않는다.
