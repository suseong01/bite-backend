# API-AUTH-009 로그인한 사용자의 MY 프로필(닉네임, 리뷰 수, 팔로워·팔로잉 수)을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me` |
| Method | GET |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-008](../../features/auth/FUNC-AUTH-008.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 본인의 MY 프로필(프로필 사진, 닉네임, 리뷰 수, 팔로워·팔로잉 수)과 계정 정보(이메일, 권한, 비밀번호 보유 여부)를 조회한다 |
| 쓰는 곳 | MY 화면(S09) 상단 프로필 영역, 회원 정보 수정 화면 초기값, 상단 내비게이션의 로그인 상태 표시 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |

## Request
### Path / Query Parameter
없음. 토큰의 회원 본인 정보만 돌려주며 다른 회원 ID를 지정하는 방법은 없다.

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `memberId` | Number | O | 회원 ID | `member.id` |
| `email` | String | O | 이메일 | `member.email` |
| `nickname` | String | O | 닉네임 | `member.nickname` |
| `profileImageUrl` | String | X | 프로필 사진 URL(설정 도메인 + key). 없으면 `null`이고 화면이 기본 아바타를 표시 | `member.profile_image_key` |
| `role` | String (Enum) | O | `USER`, `ADMIN`. `ADMIN`이면 관리자 메뉴를 보여 준다 | `member.role` |
| `hasPassword` | Boolean | O | 비밀번호가 있으면 `true`. 구글로만 가입한 회원은 `false`(비밀번호 설정 버튼, 탈퇴 재확인 방식 결정에 사용) | `member.password_hash` |
| `hasGoogle` | Boolean | O | 구글 계정이 연결돼 있으면 `true` | `social_account` |
| `reviewCount` | Number | O | 내가 쓴 리뷰 중 공개(`VISIBLE`) 리뷰 수 | `review` 개수 |
| `followerCount` | Number | O | 나를 팔로우하는 활성 회원 수 | `member_follow.following_id` |
| `followingCount` | Number | O | 내가 팔로우하는 활성 회원 수 | `member_follow.follower_id` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "memberId": 7,
    "email": "bite@example.com",
    "nickname": "라멘러버",
    "profileImageUrl": null,
    "role": "USER",
    "hasPassword": true,
    "hasGoogle": false,
    "reviewCount": 23,
    "followerCount": 12,
    "followingCount": 5
  }
}
```

## 에러 응답
- `MEMBER_NOT_FOUND`: 토큰은 유효하지만 그 사이 탈퇴한 회원

## 비고
- 리뷰 수·팔로워 수는 조회 시점에 바로 센다(배치 값이 아님). 탈퇴 회원과의 팔로우 관계는 세지 않는다.
- 제재 중인 회원도 조회는 할 수 있다(제재는 로그인·작성만 막음).
- 회원 식별은 Access Token에서만 하며 요청 값으로 memberId를 받지 않는다.
