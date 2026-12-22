# API-FOLLOW-007 리뷰어의 리뷰 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members/{memberId}/reviews` |
| Method | GET |
| 도메인 | FOLLOW |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-003](../../features/follow/FUNC-FOLLOW-003.md) |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | X | 있으면 `bookmarked`·`mine`를 채움 |

## Request
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `memberId` | Path | Number | O | 1 이상 정수, ACTIVE 회원 | 리뷰어 회원 ID |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

## Response
`data` = 공통 페이지 응답. `items[]` = reviewCard + `bookmarked`, `mine`([API-REVIEW-007](../review/API-REVIEW-007.md)과 같은 구조). 비회원은 둘 다 `false`.
정렬은 작성 시각 내림차순, 같으면 `reviewId` 내림차순이다.

## 에러 응답
- `INVALID_INPUT`: `memberId`·`page`·`size` 형식·범위 오류
- `MEMBER_NOT_FOUND`: 없는 회원 또는 탈퇴 회원

## 비고
- 컨트롤러는 review 도메인에 둔다(reviewCard 조립이 review 도메인에 있다).
- 숨김 리뷰는 본인 요청에도 나오지 않는다.
