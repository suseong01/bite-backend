# store 에러 코드

> store 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/store/exception/StoreErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `STORE_NOT_FOUND` | 404 | 가게를 찾을 수 없습니다. | 없는 가게 | [API-STORE-005](API-STORE-005.md), [API-STORE-006](API-STORE-006.md), [API-STORE-007](API-STORE-007.md) |
| `THEME_NOT_FOUND` | 404 | 테마를 찾을 수 없습니다. | 없는 테마 | [API-STORE-009](API-STORE-009.md) |
| `HISTORY_NOT_FOUND` | 404 | 검색 기록을 찾을 수 없습니다. | 없거나 다른 사용자의 기록 | [API-STORE-011](API-STORE-011.md) |
| `STORE_CLOSED` | 409 | 폐업한 가게입니다. | 폐업 가게에 리뷰·저장을 새로 기록, 이미 폐업한 가게에 폐업 신고 | [API-STORE-007](API-STORE-007.md) |
| `REPORT_ALREADY_EXISTS` | 409 | 이미 신고한 가게입니다. | 같은 회원이 같은 가게·유형으로 처리 대기(PENDING) 중인 신고가 있음. 처리가 끝난 뒤에는 다시 신고할 수 있다. | [API-STORE-007](API-STORE-007.md) |
