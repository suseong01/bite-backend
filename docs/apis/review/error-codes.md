# review 에러 코드

> review 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/review/exception/ReviewErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `STORE_NOT_FOUND` | 404 | 가게를 찾을 수 없습니다. | 없는 가게 | [API-REVIEW-001](API-REVIEW-001.md), [API-REVIEW-002](API-REVIEW-002.md), [API-REVIEW-003](API-REVIEW-003.md) |
| `STORE_CLOSED` | 409 | 폐업한 가게입니다. | 폐업 가게에 리뷰·저장을 새로 기록, 이미 폐업한 가게에 폐업 신고 | [API-REVIEW-001](API-REVIEW-001.md), [API-REVIEW-002](API-REVIEW-002.md) |
| `PHOTO_LIMIT_EXCEEDED` | 400 | 사진은 리뷰당 최대 10장까지 올릴 수 있습니다. | 사진이 10장을 넘음 | [API-REVIEW-001](API-REVIEW-001.md), [API-REVIEW-002](API-REVIEW-002.md), [API-REVIEW-005](API-REVIEW-005.md) |
| `LOCATION_NOT_VERIFIED` | 403 | 가게 근처에서만 리뷰를 쓸 수 있어요. 현재 위치를 확인하거나 이 가게에서 찍은 사진을 첨부해 주세요. | 현재 위치와 사진 위치 모두 가게 반경 500m 밖. 좌표 없는 가게는 면제한다. | [API-REVIEW-002](API-REVIEW-002.md) |
| `REVIEW_NOT_FOUND` | 404 | 리뷰를 찾을 수 없습니다. | 없거나 숨김 처리된 리뷰 | [API-REVIEW-004](API-REVIEW-004.md), [API-REVIEW-005](API-REVIEW-005.md), [API-REVIEW-006](API-REVIEW-006.md) |
| `MEMBER_NOT_FOUND` | 404 | 회원을 찾을 수 없습니다. | 없거나 탈퇴한 회원 | [API-FOLLOW-007](../follow/API-FOLLOW-007.md) |
| `PHOTO_NOT_FOUND` | 404 | 사진을 찾을 수 없습니다. | 없는 사진 ID, 다른 사용자가 올린 사진 | [API-REVIEW-002](API-REVIEW-002.md), [API-REVIEW-005](API-REVIEW-005.md) |
| `REVIEW_ALREADY_EXISTS` | 409 | 이미 이 가게에 리뷰를 작성했습니다. | 1인 1가게 1리뷰 위반 | [API-REVIEW-002](API-REVIEW-002.md) |
