# API-FOLLOW-003 팔로워 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members/{memberId}/followers` |
| Method | GET |
| 도메인 | FOLLOW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-002](../../features/follow/FUNC-FOLLOW-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 회원의 팔로워(그 회원을 팔로우하는 사람) 목록을 최근 팔로우순으로 페이지 단위로 돌려준다. 탈퇴 회원은 빠진다. MY의 팔로워 탭은 `memberId`에 내 ID를 넣는다 |
| 쓰는 곳 | 팔로우 목록 화면(S14, MY에서 진입. 웹은 팝업, 모바일은 전체 화면)의 팔로워 탭 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 필수. `followedByMe`·`isMe` 계산에 쓴다 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `memberId` | Path | Number | O | 1 이상 정수, ACTIVE 회원 | 목록을 볼 회원 ID |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/members/12/followers?page=0&size=20
Authorization: Bearer eyJhbGciOi...
```

### Body
없음

## Response
### 응답 필드
응답 `data` (공통 문서 2.3 페이지 응답)

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | 팔로워. `member_follow.created_at` 내림차순, 같으면 회원 ID 내림차순. 없으면 `[]` | `member_follow` JOIN `member` |
| `page` | Number | 현재 페이지 | - |
| `size` | Number | 요청 크기 | - |
| `totalCount` | Number | ACTIVE 팔로워 수 | - |
| `hasNext` | Boolean | 다음 페이지 여부 | - |

응답 `items[]` (회원 요약, [API-FOLLOW-004](API-FOLLOW-004.md)·[API-FOLLOW-005](API-FOLLOW-005.md)와 같은 구조)

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `memberId` | Number | 회원 ID | `member.id` |
| `nickname` | String | 닉네임 | `member.nickname` |
| `profileImageUrl` | String \| null | 프로필 사진 전체 URL. 없으면 `null`(기본 아바타) | `member.profile_image_key` |
| `reviewCount` | Number | 공개(`VISIBLE`) 리뷰 수, 실시간 | `review` COUNT |
| `followedByMe` | Boolean | 요청한 내가 이 회원을 팔로우 중인지. `isMe`면 `false` | `member_follow` |
| `isMe` | Boolean | 이 항목이 나인지(화면이 팔로우 버튼을 숨김) | - |

### 예시
내 팔로워 탭

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "memberId": 7, "nickname": "라멘장인", "profileImageUrl": "https://cdn.bite.example/profiles/7/5b1f.webp", "reviewCount": 32, "followedByMe": true, "isMe": false },
      { "memberId": 31, "nickname": "국밥러", "profileImageUrl": null, "reviewCount": 4, "followedByMe": false, "isMe": false }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 2,
    "hasNext": false
  }
}
```

팔로워가 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `memberId`·`page`·`size` 형식·범위 오류
- `MEMBER_NOT_FOUND`: 없는 회원 또는 탈퇴 회원

## 비고
- 쿼리: `member_follow WHERE following_id = :memberId`(`idx_follow_following`) JOIN `member`(follower) `status='ACTIVE'`.
- 팔로우 관계는 공개 정보로 보고 다른 회원의 목록도 로그인 회원이면 볼 수 있다. MVP 화면은 MY에서 내 목록만 연다.
- 탈퇴 회원의 팔로우 행은 지우지 않고 조회에서 뺀다([FUNC-AUTH-011](../../features/auth/FUNC-AUTH-011.md)).
