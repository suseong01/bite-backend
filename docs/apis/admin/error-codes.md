# admin 에러 코드

> admin 도메인이 정의한 에러 코드다. 다른 도메인의 API에서도 쓸 수 있다. 공통 코드와 이름·사용 규칙은 `docs/apis/conventions.md`를 따른다.
> 표를 고치면 같은 PR에서 `domain/admin/exception/AdminErrorCode` enum도 고친다.

| 코드 | HTTP | 메시지 | 언제 | 쓰는 API |
| --- | --- | --- | --- | --- |
| `STORE_NOT_FOUND` | 404 | 가게를 찾을 수 없습니다. | 없는 가게 | [API-ADMIN-006](API-ADMIN-006.md), [API-ADMIN-007](API-ADMIN-007.md) |
| `REPORT_NOT_FOUND` | 404 | 신고를 찾을 수 없습니다. | 없는 신고 ID | [API-ADMIN-004](API-ADMIN-004.md) |
| `AWARD_NOT_FOUND` | 404 | 수상 정보를 찾을 수 없습니다. | 없는 수상 태그 ID | [API-ADMIN-008](API-ADMIN-008.md) |
| `REPORT_ALREADY_HANDLED` | 409 | 이미 처리된 신고입니다. | 처리 끝난 신고를 다시 처리 | [API-ADMIN-004](API-ADMIN-004.md) |
| `AWARD_ALREADY_EXISTS` | 409 | 이미 등록된 수상 정보입니다. | 같은 가게·종류·연도 중복 | [API-ADMIN-007](API-ADMIN-007.md) |
| `BITE100_ALREADY_SELECTED` | 409 | 이미 BITE 100을 선정한 연도입니다. | 선정 결과가 있는 연도로 BITE 100 선정 실행을 요청. 선정 결과는 1년 고정이다. | [API-ADMIN-001](API-ADMIN-001.md) |
| `BATCH_RUNNING` | 409 | 같은 작업이 이미 실행 중입니다. | 실행 중인 배치를 다시 실행 | [API-ADMIN-001](API-ADMIN-001.md) |
