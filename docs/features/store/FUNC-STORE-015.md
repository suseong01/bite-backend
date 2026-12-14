# FUNC-STORE-015 수상 태그

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원, 관리자 |
| 기능 목적 | 미쉐린·블루리본 같은 외부 가이드 수상 이력을 관리자가 등록하고, 가게 카드와 상세에 태그로 보여 주며, 가게 목록에서 수상 가게만 모아 볼 수 있게 한다. |
| 연결 API | [API-STORE-001](../../apis/store/API-STORE-001.md), [API-ADMIN-007](../../apis/admin/API-ADMIN-007.md), [API-ADMIN-008](../../apis/admin/API-ADMIN-008.md) |

## 실행 조건
- 시작 조건: 관리자의 수상 등록·삭제, 사용자의 가게 목록·상세 조회, 목록의 수상 필터 선택
- 업무 입력: 등록: 가게 ID, 종류(`MICHELIN`, `BLUE_RIBBON`), 등급, 연도. 조회: `award` 필터
- 선행 조건: 등록은 관리자 권한
- 종료 조건: 수상 이력이 저장·삭제되거나, 태그가 붙은 목록·상세가 반환된다.

## 기본 처리 흐름
1. 관리자가 가게를 찾아 종류·등급·연도를 입력해 등록한다.
2. 같은 가게·종류·연도 중복이 없으면 `store_award`에 저장한다.
3. 가게 카드·상세의 `badges.awards`에 최신 연도순으로 넣는다.
4. 목록에서 `award=MICHELIN` 또는 `BLUE_RIBBON`을 주면 그 종류 이력이 있는 영업 중(휴업 포함) 가게만 보여 준다.

## 대체 및 예외 흐름
- 중복 등록: `AWARD_ALREADY_EXISTS`
- 없는 가게: `STORE_NOT_FOUND`
- 잘못된 종류·등급 조합: `INVALID_INPUT`
- 없는 이력 삭제: `AWARD_NOT_FOUND`
- 일반 회원이 관리자 API 호출: `FORBIDDEN`

## 데이터 및 상태 처리
- 저장: `store_award`(`store_id`, `award_type`, `grade`, `award_year`), UNIQUE(`store_id`, `award_type`, `award_year`)
- 이력은 수정하지 않고 삭제 후 다시 등록한다.

## 권한 및 UI 처리
- 태그 조회는 누구나 한다. 등록·삭제는 관리자만 한다.
- 태그 문구 예: "블루리본 2개 · 2026", "미쉐린 1스타 · 2026", "빕 구르망 · 2026".
- 홈(S01)에 "수상 맛집" 바로가기를 두면 목록의 수상 필터로 연다.

## 연관 기능
- 연계: [FUNC-STORE-004](FUNC-STORE-004.md) 가게 목록 조회, [FUNC-STORE-008](FUNC-STORE-008.md) 가게 상세 조회
- 결합 API: [API-STORE-001](../../apis/store/API-STORE-001.md)(`award` 필터), [API-ADMIN-007](../../apis/admin/API-ADMIN-007.md), [API-ADMIN-008](../../apis/admin/API-ADMIN-008.md)
- 다른 기능의 책임:
  - BITE 100 선정: AWARD 도메인

## 수용 기준
- AC-STORE-015-01: 관리자가 수상을 등록하면 그 가게 카드와 상세에 태그가 바로 보인다.
- AC-STORE-015-02: 같은 가게·종류·연도를 다시 등록하면 `AWARD_ALREADY_EXISTS`를 받는다.
- AC-STORE-015-03: 목록에서 `award=BLUE_RIBBON`을 주면 블루리본 이력이 있는 영업 중(휴업 포함) 가게만 나온다.
- AC-STORE-015-04: 일반 회원은 등록·삭제 API에서 `FORBIDDEN`을 받는다.
- AC-STORE-015-05: 이력을 삭제하면 태그가 바로 사라진다.

## 제외 범위
- 외부 가이드 데이터 자동 수집, 수상 이력 수정, 다른 가이드(예: 기타 매체 선정)

## 비고
- 외부 수상은 관리자가 손으로 등록한다(가이드 데이터 자동 수집 없음).
- 외부 수상(`store_award`)과 BITE 자체 선정(`bite100_award`)은 분리한다.
- 미쉐린·블루리본 외 수상 종류 추가 여부 확정 필요
- 태그에 최신 1건만 보일지 전체를 보일지 화면 정책 확정 필요
