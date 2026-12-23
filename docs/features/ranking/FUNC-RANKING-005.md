# FUNC-RANKING-005 내 방문 표시

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | UI 표시·상호작용 |
| 실행 주체 | 회원 |
| 기능 목적 | 로그인한 회원이 랭킹 목록을 볼 때 자신이 리뷰를 쓴 가게에 "다녀옴" 표시를 붙인다. 다녀온 곳 기록(visit) 테이블은 없으므로(ERD 12/07 결정) "내가 이 가게에 리뷰를 썼는가"로 판단한다. MVP에서는 구현하지 않는다. |

## 실행 조건
- 시작 조건: 로그인 상태에서 랭킹 조회([FUNC-RANKING-003](FUNC-RANKING-003.md))
- 업무 입력: 인증된 회원 ID, 랭킹 응답의 가게 ID 목록(최대 100개)
- 선행 조건: 랭킹 조회 결과가 만들어져 있다.
- 종료 조건: 항목마다 `reviewedByMe`가 채워진다.

## 기본 처리 흐름
MVP 구현 없음. 확장 시 아래 흐름을 기준으로 한다.

1. 토큰이 있으면 회원 ID를 얻는다. 없으면 모든 항목 `reviewedByMe=null`로 끝낸다.
2. `review`에서 `member_id = 회원 ID AND store_id IN (랭킹 가게들)`을 한 번에 조회한다(`uk_review_member_store`).
3. 결과에 있는 가게는 `true`, 없으면 `false`로 담는다. 내 HIDDEN 리뷰도 내가 쓴 리뷰이므로 `true`다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 비회원 | `reviewedByMe: null` | 없음 |
| 만료·위조 토큰 | 인증 불필요 API이므로 비회원처럼 처리할지, 공통 인증 오류를 줄지는 공통 필터 규칙을 따른다 | 공통 제외 코드 |
| 리뷰 삭제 후 재조회 | 삭제는 물리 삭제이므로 `false` | 없음 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `review`(member_id, store_id)
- 확장 시 [API-RANKING-001](../../apis/ranking/API-RANKING-001.md) 응답 `items[]`에 `reviewedByMe: Boolean | null`을 추가한다.

## 권한 및 UI 처리
- 회원 본인의 리뷰 여부만 보여 준다. 다른 회원의 방문 여부는 노출하지 않는다.
- 화면: 랭킹 항목 우측에 "다녀옴" 칩.

## 연관 기능
- 선행: [FUNC-RANKING-003](FUNC-RANKING-003.md) 랭킹 조회
- 연계: [FUNC-REVIEW-001](../review/FUNC-REVIEW-001.md)
- 결합 계약: 확장 시 필드명 `reviewedByMe`, 비회원 `null`.
- 다른 기능의 책임:
  - 리뷰 작성·삭제는 REVIEW 도메인의 책임이다.

## 수용 기준
- AC-RANKING-005-01: MVP에서는 랭킹 응답에 내 방문 표시가 노출되지 않는다.
- AC-RANKING-005-02: (확장) 회원이 리뷰를 쓴 가게만 `reviewedByMe=true`, 비회원은 `null`이다.

## 제외 범위
- MVP 구현 전체
- 다른 회원의 방문 여부 표시

## 비고
- MVP 제외. [API-RANKING-001](../../apis/ranking/API-RANKING-001.md)에는 현재 이 필드가 없다.
- 판단 기준은 visit이 아니라 review 존재 여부다.
- 확장 시점(MVP 이후 우선순위)
