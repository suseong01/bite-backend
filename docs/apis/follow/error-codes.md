# follow 에러 코드

> follow 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/follow/exception/FollowErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `MEMBER_NOT_FOUND` | 404 | 회원을 찾을 수 없습니다. | 없거나 탈퇴한 회원 | [API-FOLLOW-001](API-FOLLOW-001.md), [API-FOLLOW-003](API-FOLLOW-003.md), [API-FOLLOW-004](API-FOLLOW-004.md), [API-FOLLOW-006](API-FOLLOW-006.md), [API-FOLLOW-007](API-FOLLOW-007.md) |
| `SELF_FOLLOW` | 400 | 자기 자신은 팔로우할 수 없습니다. | 본인 ID로 팔로우 요청 | [API-FOLLOW-001](API-FOLLOW-001.md) |
