# FUNC-REVIEW-010 리뷰 신고

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 부적절한 리뷰를 사유(SPAM·ABUSE·FAKE·OTHER)와 함께 신고하고, 관리자 처리([FUNC-ADMIN-001](../admin/FUNC-ADMIN-001.md))를 기다린다. **확장 기능으로 MVP 범위에서 제외**한다. 관리자 신고 처리도 함께 제외되어 있으므로 MVP에서는 리뷰가 HIDDEN이 되는 경로가 없다. 다른 기능 명세의 HIDDEN 처리 규칙은 확장 대비 방어 규칙이다. |

## 실행 조건
- 시작 조건: (확장) 회원이 리뷰 카드(S04, S07)의 신고를 누르고 사유를 고른다.
- 업무 입력: reviewId, reason(SPAM·ABUSE·FAKE·OTHER), detail(선택, 500자 이하)
- 선행 조건: 로그인 상태. 본인 리뷰가 아니다.
- 종료 조건: (확장) review_report가 PENDING으로 생긴다. MVP에서는 구현하지 않는다.

## 기본 처리 흐름
MVP 구현 없음. 확장 시 아래 흐름을 기준으로 한다.

1. 리뷰가 VISIBLE인지 확인한다.
2. 같은 회원이 같은 리뷰를 이미 신고했는지 UNIQUE(review_id, reporter_id)로 막는다.
3. review_report(status=PENDING)를 저장한다.
4. 관리자가 HIDDEN(리뷰 숨김) 또는 REJECTED(기각)로 처리한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| (확장) 없거나 숨김 리뷰 | 거부 | REVIEW_NOT_FOUND |
| (확장) 같은 리뷰 중복 신고 | 거부. 리뷰용 중복 코드는 확장 착수 시 공통 에러 코드 표에 추가(현재 REPORT_ALREADY_EXISTS는 가게 신고 의미) | 미정 |
| (확장) 제재 중인 회원 | 거부 | MEMBER_SANCTIONED |

## 데이터 및 상태 처리
- (확장) review_report(review_id, reporter_id, reason, detail, status PENDING·HIDDEN·REJECTED, handled_by, handled_at)
- 리뷰 삭제 시 CASCADE로 신고도 지워진다.

## 권한 및 UI 처리
- (확장) 회원만, 본인 리뷰 제외.
- MVP 화면에는 신고 버튼을 노출하지 않는다.

## 연관 기능
- 후행(확장): [FUNC-ADMIN-001](../admin/FUNC-ADMIN-001.md)
- 결합 API: MVP API 없음.
- 다른 기능의 책임: 리뷰 숨김 처리와 신고자 제재는 ADMIN 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-010-01: MVP 화면과 API에 리뷰 신고가 노출되지 않는다.

## 제외 범위
- MVP 전체(API, 화면, 관리자 처리)

## 비고
- MVP 범위에서 제외한다. 관리자 처리([FUNC-ADMIN-001](../admin/FUNC-ADMIN-001.md))와 함께 후속으로 진행한다.
- 기존 REPORT_ALREADY_EXISTS(가게 신고 중복)를 리뷰 신고에 재사용하지 않는다.
- 확장 착수 시 API 경로와 중복 신고 에러 코드를 정한다.
