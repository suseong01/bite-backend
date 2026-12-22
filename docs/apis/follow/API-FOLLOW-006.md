# API-FOLLOW-006 리뷰어 프로필을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members/{memberId}` |
| Method | GET |
| 도메인 | FOLLOW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-003](../../features/follow/FUNC-FOLLOW-003.md) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `followedByMe`·`isMe`를 채움 |

## Request
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `memberId` | Path | Number | O | 1 이상 정수, ACTIVE 회원 | 프로필을 볼 회원 ID |

## Response
| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `memberId` | Number | 회원 ID |
| `nickname` | String | 닉네임 |
| `profileImageUrl` | String \| null | 프로필 사진 전체 URL |
| `reviewCount` | Number | 공개(`VISIBLE`) 리뷰 수 |
| `categoryReviewCounts` | Array | `{ categoryId, categoryName, reviewCount }`. 가게 기본 카테고리별 공개 리뷰 수, 많은 순. 없으면 `[]` |
| `expertCategories` | Array<String> | 전문 분야 이름, 리뷰 수 많은 순. 없으면 `[]` |
| `followerCount` | Number | ACTIVE 팔로워 수 |
| `followingCount` | Number | ACTIVE 팔로잉 수 |
| `followedByMe` | Boolean \| null | 내가 팔로우 중인지. 비회원은 `null`, 본인이면 `false` |
| `isMe` | Boolean | 내 프로필인지. 비회원은 `false` |

## 에러 응답
- `INVALID_INPUT`: `memberId`가 1 이상 정수가 아님
- `MEMBER_NOT_FOUND`: 없는 회원 또는 탈퇴 회원

## 비고
- 이메일 등 개인정보는 내려주지 않는다.
- `member`, `review`, `store`, `category`, `reviewer_expertise`는 읽기 전용으로 조회한다.
