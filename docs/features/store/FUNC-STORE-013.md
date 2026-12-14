# FUNC-STORE-013 폐업 신고

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원, 관리자 |
| 기능 목적 | 공공데이터 반영이 늦어 폐업한 가게가 계속 보이는 문제를 줄이기 위해, 회원이 폐업 의심 가게를 신고하거나 틀린 정보를 제안하게 한다. 관리자가 확인해 받아들이면 폐업 처리한다. 정보 수정 제안은 MVP에서 상태만 관리한다. 신고만으로는 가게 상태를 바꾸지 않는다. |
| 연결 API | [API-STORE-007](../../apis/store/API-STORE-007.md) |

## 실행 조건
- 시작 조건: 가게 상세(S04) 하단 "정보 수정 제안 / 폐업 신고"를 누른다.
- 업무 입력: 신고 종류(`CLOSED`, `INFO_EDIT`), 내용(최대 500자, 정보 수정 제안은 필수)
- 선행 조건: 로그인, 제재 중이 아님
- 종료 조건: `store_report`가 `PENDING`으로 저장되고, 관리자가 `ACCEPTED` 또는 `REJECTED`로 처리한다.

## 기본 처리 흐름
**A. 회원 신고**

1. 가게가 있는지, 폐업 신고라면 아직 영업 중(휴업 포함)인지 확인한다.
2. 같은 회원·가게·종류의 `PENDING` 신고가 없는지 확인한다.
3. `store_report`(`report_type`, `content`, `status=PENDING`, 신고자)를 저장한다.
4. 화면에 "신고가 접수되었어요. 확인 후 반영할게요"를 보여 준다.

**B. 관리자 처리**

1. 관리자 화면(S12)에서 `PENDING` 신고 목록을 본다.
2. 폐업 신고를 받아들이면 [FUNC-STORE-002](FUNC-STORE-002.md) 규칙으로 가게를 `CLOSED`로 바꾸고 같은 가게의 다른 대기 폐업 신고도 함께 닫는다.
3. 정보 수정 제안을 받아들이면 `ACCEPTED`로만 둔다. 가게 정보는 자동으로 바뀌지 않으며, 좌표 문제는 [FUNC-ADMIN-006](../admin/FUNC-ADMIN-006.md)의 좌표 보정으로 고친다.
4. 받아들이지 않으면 `REJECTED`로 둔다.

## 대체 및 예외 흐름
- 중복 신고: `REPORT_ALREADY_EXISTS`
- 이미 폐업한 가게에 폐업 신고: `STORE_CLOSED`
- 없는 가게: `STORE_NOT_FOUND`
- 제재 중: `MEMBER_SANCTIONED`
- 입력 오류: `INVALID_INPUT`
- 이미 처리된 신고를 관리자가 다시 처리: `REPORT_ALREADY_HANDLED`

## 데이터 및 상태 처리
- 저장: `store_report`(`store_id`, `member_id`, `report_type`, `content`, `status`, 처리 관리자, 처리 시각)
- 상태 전이: `PENDING → ACCEPTED` 또는 `PENDING → REJECTED`. 처리 후 되돌리지 않는다.
- 폐업 확정 시 `store.status`, `closed_at` 변경

## 권한 및 UI 처리
- 신고는 로그인 회원만 한다. 비회원이 누르면 로그인으로 보낸다.
- 처리 결과를 신고자에게 알리지 않는다(MVP).
- 처리는 관리자만 한다.

## 연관 기능
- 선행: [FUNC-STORE-008](FUNC-STORE-008.md) 가게 상세 조회
- 후행: [FUNC-STORE-002](FUNC-STORE-002.md) 폐업 가게 처리
- 결합 API: [API-STORE-007](../../apis/store/API-STORE-007.md), [API-ADMIN-003](../../apis/admin/API-ADMIN-003.md), [API-ADMIN-004](../../apis/admin/API-ADMIN-004.md)
- 다른 기능의 책임:
  - 신고 처리 화면: ADMIN 도메인
  - 리뷰 신고: REVIEW 도메인(`review_report`)

## 수용 기준
- AC-STORE-013-01: 로그인 회원이 폐업 신고하면 `PENDING`으로 저장되고 가게 상태는 그대로다.
- AC-STORE-013-02: 처리 대기 중에 같은 종류로 다시 신고하면 `REPORT_ALREADY_EXISTS`를 받는다.
- AC-STORE-013-03: 관리자가 폐업 신고를 받아들이면 가게가 `CLOSED`가 되고 목록에서 사라진다.
- AC-STORE-013-04: 이미 처리한 신고를 다시 처리하면 `REPORT_ALREADY_HANDLED`를 받는다.
- AC-STORE-013-05: 정보 수정 제안에 내용이 없으면 `INVALID_INPUT`을 받는다.

## 제외 범위
- 신고 처리 결과 알림, 신고 사진 첨부, 신고 수 기반 자동 폐업

## 비고
- 신고 수가 많아도 자동 폐업 처리하지 않는다. 관리자 확인이 필수다.
- 같은 회원의 중복 신고는 처리 대기 중일 때만 막는다.
- 정보 수정 제안을 실제 가게 정보에 반영하는 기능은 확장 시 정의한다(동기화에서 덮이지 않게 하는 방법 포함)
- 신고자에게 결과를 알릴지 확정 필요
