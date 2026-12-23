# FUNC-ADMIN-001 리뷰 신고 목록·처리 (확장)

| 항목 | 내용 |
| --- | --- |
| 도메인 | ADMIN |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 관리자 |
| 기능 목적 | 회원이 신고한 리뷰를 관리자가 모아 보고, 신고 사유가 맞으면 리뷰를 숨기고(HIDDEN) 아니면 기각(REJECTED)한다. 리뷰 신고 기능([FUNC-REVIEW-010](../review/FUNC-REVIEW-010.md))이 MVP에서 제외되어 있으므로 이 기능도 MVP에서는 구현하지 않으며, 확장 시 아래 기준을 따른다. |

## 실행 조건
- 시작 조건: (확장) 관리자가 리뷰 신고 관리 화면에 들어간다.
- 업무 입력: 상태 필터(`PENDING`·`HIDDEN`·`REJECTED`), 사유 필터(`SPAM`·`ABUSE`·`FAKE`·`OTHER`), 신고 ID, 처리 결과
- 선행 조건: 관리자 권한. 처리할 신고가 PENDING이다.
- 종료 조건: 신고 상태와 처리자·처리 시각이 저장되고, 숨김이면 리뷰가 HIDDEN이 된다.

## 기본 처리 흐름
MVP 구현 없음. 확장 시 아래 흐름을 기준으로 한다.

1. 관리자가 PENDING 신고 목록을 오래된 순으로 본다. 리뷰 본문·사진·작성자, 신고 사유·상세, 같은 리뷰의 신고 수를 함께 보여 준다.
2. 숨김을 고르면 한 트랜잭션에서 `review.status=HIDDEN`으로 바꾸고, 같은 리뷰의 PENDING 신고를 모두 HIDDEN으로 처리한다([FUNC-ADMIN-002](FUNC-ADMIN-002.md)와 같은 처리).
3. 기각을 고르면 해당 신고만 REJECTED로 바꾼다.
4. 상태 변경은 `WHERE status='PENDING'` 조건부로 하여 동시 처리를 막는다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 없는 신고 ID | 요청 거절 | `REPORT_NOT_FOUND` |
| 이미 처리된 신고 | 요청 거절, 기존 결과 유지 | `REPORT_ALREADY_HANDLED` |
| 신고 대상 리뷰가 작성자에 의해 삭제됨 | 리뷰 물리 삭제 시 신고도 CASCADE로 함께 삭제되어 목록에서 사라진다 | 없음 |
| 처리 결과 값 오류 | 요청 거절 | `INVALID_INPUT` |
| 관리자 아님 | 공통 권한 처리 | `FORBIDDEN`(공통 제외 코드) |

## 데이터 및 상태 처리
- `review_report`: `status` PENDING → HIDDEN 또는 REJECTED, `handled_by`, `handled_at`
- 숨김 시 `review.status=HIDDEN`. 숨긴 리뷰는 목록에서 빠지고 다음 평점 배치부터 계산에서 제외된다.
- MVP에서는 신고 행이 생기지 않으므로 HIDDEN 경로가 없다.

## 권한 및 UI 처리
- 관리자만 접근한다(`/api/admin/**`).
- (확장) 관리자 화면(S12)에 리뷰 신고 탭을 둔다. MVP 화면에는 노출하지 않는다.

## 연관 기능
- 선행: [FUNC-REVIEW-010](../review/FUNC-REVIEW-010.md)(리뷰 신고, 확장)
- 후행: [FUNC-ADMIN-002](FUNC-ADMIN-002.md) 리뷰 숨김·해제 (확장), [FUNC-ADMIN-003](FUNC-ADMIN-003.md) 회원 기간 제재 (확장)
- 결합 API: 확장 시 API를 새로 정의한다(현재 API 명세 없음).
- 다른 기능의 책임:
  - 신고 접수와 중복 신고 방지는 REVIEW 도메인의 책임이다.

## 수용 기준
- AC-ADMIN-001-01: MVP에서는 리뷰 신고 관리 화면과 API가 노출되지 않는다.
- AC-ADMIN-001-02: (확장) 숨김 처리하면 리뷰가 HIDDEN이 되고 같은 리뷰의 대기 신고가 모두 HIDDEN이 된다.
- AC-ADMIN-001-03: (확장) 이미 처리된 신고를 다시 처리하면 `REPORT_ALREADY_HANDLED`이다.

## 제외 범위
- MVP 구현 전체
- 신고자에게 처리 결과 알림

## 비고
- 리뷰 신고와 함께 확장으로 미룬다(MVP에서 HIDDEN 경로 없음).
- 숨김은 삭제가 아니라 상태 변경이며, 같은 리뷰의 대기 신고는 한 번에 처리한다.
- 확장 시 API 경로와 응답 형식을 정의해야 한다.
- 숨김 해제 시 이미 HIDDEN 처리된 신고 상태를 어떻게 둘지 정해야 한다.
