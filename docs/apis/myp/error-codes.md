# myp 에러 코드

> myp 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/myp/exception/MypErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `STORE_NOT_FOUND` | 404 | 가게를 찾을 수 없습니다. | 없는 가게 | [API-MYP-001](API-MYP-001.md) |
| `STORE_CLOSED` | 409 | 폐업한 가게입니다. | 폐업 가게에 리뷰·저장을 새로 기록, 이미 폐업한 가게에 폐업 신고 | [API-MYP-001](API-MYP-001.md) |
| `WISH_NOT_FOUND` | 404 | 저장한 가게를 찾을 수 없습니다. | 없거나 다른 사용자의 기록. 저장 목록에 담으려는 가게가 내 저장(wish)에 없음 | [API-MYP-003](API-MYP-003.md), [API-MYP-004](API-MYP-004.md), [API-MYP-018](API-MYP-018.md) |
| `WISH_ALREADY_EXISTS` | 409 | 이미 저장한 가게입니다. | 같은 가게를 다시 저장 | [API-MYP-001](API-MYP-001.md) |
| `REVIEW_NOT_FOUND` | 404 | 리뷰를 찾을 수 없습니다. | 없거나 숨김 처리된 리뷰 | [API-MYP-007](API-MYP-007.md) |
| `WISH_LIST_NOT_FOUND` | 404 | 저장 목록을 찾을 수 없습니다. | 없거나 다른 사용자의 저장 목록 | [API-MYP-015](API-MYP-015.md), [API-MYP-016](API-MYP-016.md), [API-MYP-017](API-MYP-017.md), [API-MYP-018](API-MYP-018.md), [API-MYP-019](API-MYP-019.md) |
| `WISH_LIST_NAME_DUPLICATE` | 409 | 이미 같은 이름의 저장 목록이 있습니다. | 내 다른 목록과 같은 이름으로 만들거나 바꿈 | [API-MYP-013](API-MYP-013.md), [API-MYP-016](API-MYP-016.md) |
