# FUNC-MYP-001 가게 저장

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 회원이 가고 싶은 가게를 "가고 싶은 곳"에 저장하고, 왜 가고 싶은지 이유 메모를 남긴다. 저장 목록은 간 곳·안 간 곳으로 나누지 않는 하나의 목록이다. 저장 결과는 저장 목록, 저장 지도 핀, 가게 상세의 저장 상태 표시에 쓰인다. |
| 연결 API | [API-MYP-001](../../apis/myp/API-MYP-001.md) |

## 실행 조건
- 시작 조건: 회원이 가게 상세(S04) 또는 가게 카드의 저장(하트) 버튼을 누른다.
- 업무 입력: storeId(필수), reason(선택, 앞뒤 공백 제거 후 최대 200자)
- 선행 조건: 로그인 상태이고 제재 중이 아니다. 대상 가게가 존재하고 폐업이 아니다(OPEN 또는 휴업 SUSPENDED).
- 종료 조건: wish 행이 1건 생성되고 wishId가 반환된다. 실패하면 아무것도 저장되지 않는다.

## 기본 처리 흐름
1. 공통 처리에서 인증된 회원 ID를 받고 제재 여부를 확인한다.
2. storeId 형식과 reason 길이(200자)를 검증한다. reason이 빈 문자열이면 null로 바꾼다.
3. 가게 존재와 상태를 확인한다. 없으면 STORE_NOT_FOUND, CLOSED면 STORE_CLOSED.
4. wish(member_id, store_id, reason)를 저장한다. UNIQUE(member_id, store_id)로 중복을 막는다.
5. wishId, storeId, reason, createdAt을 반환한다.
6. 프론트는 가게 상세의 my.wished를 true, my.wishId를 받은 값으로 바꾼다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| storeId 누락·형식 오류, reason 200자 초과 | 저장하지 않음 | INVALID_INPUT |
| 없는 가게 | 저장하지 않음 | STORE_NOT_FOUND |
| 폐업 가게 | 새 저장 불가 | STORE_CLOSED |
| 이미 저장한 가게(동시 요청 포함) | UNIQUE 위반을 잡아 변환. 프론트는 저장된 상태로 표시 | WISH_ALREADY_EXISTS |
| 제재 중인 회원 | 저장하지 않음 | MEMBER_SANCTIONED |

## 데이터 및 상태 처리
- 생성: wish(id, member_id, store_id, reason, created_at)
- 제약: UNIQUE(member_id, store_id). 회원·가게당 1건.
- 이미 저장한 가게가 나중에 폐업하면 저장 기록은 그대로 남는다([FUNC-MYP-003](FUNC-MYP-003.md)에서 폐업 표시).
- 탈퇴 회원의 wish는 지우지 않고 member.status=ACTIVE 조건으로 모든 조회에서 제외한다.

## 권한 및 UI 처리
- 회원만 실행한다. 비회원이 버튼을 누르면 로그인 화면(S10)으로 보낸 뒤 원래 가게로 돌아온다.
- 저장 직후 메모 입력 시트를 띄우고, 건너뛰면 메모 없이 저장된 상태를 유지한다.
- 폐업 가게 상세에서는 저장 버튼을 비활성화한다. 이미 저장한 경우에는 해제만 가능하다.

## 연관 기능
- 선행: STORE 도메인 가게 상세 조회(my.wished·my.wishId 확인)
- 후행: [FUNC-MYP-002](FUNC-MYP-002.md) 저장 해제·메모 수정, [FUNC-MYP-003](FUNC-MYP-003.md) 저장 목록, [FUNC-MYP-004](FUNC-MYP-004.md) 저장 지도 핀 표시
- 결합 API: [API-MYP-001](../../apis/myp/API-MYP-001.md) (POST /api/me/wishes). 응답 wishId는 해제([API-MYP-004](../../apis/myp/API-MYP-004.md))와 메모 수정([API-MYP-003](../../apis/myp/API-MYP-003.md))의 경로 값이다.
- 다른 기능의 책임:
  - 가게 상세의 저장 상태(my) 계산은 STORE 도메인 가게 상세 조회가 맡는다.
  - 제재 판정은 공통 처리(제재 확인)가 맡는다.

## 수용 기준
- AC-MYP-001-01: 영업 중(휴업 포함)인 가게를 저장하면 wish 1건이 생기고 wishId가 반환된다.
- AC-MYP-001-02: 같은 가게를 다시 저장하거나 동시에 두 번 요청하면 1건만 남고 나머지는 WISH_ALREADY_EXISTS다.
- AC-MYP-001-03: 폐업 가게는 STORE_CLOSED, 없는 가게는 STORE_NOT_FOUND이며 아무것도 저장되지 않는다.
- AC-MYP-001-04: reason이 200자를 넘으면 INVALID_INPUT, 빈 문자열이면 null로 저장된다.
- AC-MYP-001-05: 제재 중인 회원은 MEMBER_SANCTIONED를 받는다.

## 제외 범위
- 간 곳·안 간 곳 구분, 폴더·태그 분류
- 다른 회원의 저장 목록 공개
- 저장 개수 상한

## 비고
- 간 곳·안 간 곳 구분을 두지 않는다. 방문 여부는 리뷰 작성 여부로 판단한다.
- 메모 최대 200자, 빈 문자열은 null로 저장한다.
- 중복은 409 WISH_ALREADY_EXISTS로 알리고, 멱등 처리하지 않는다(wishId를 확실히 받기 위해 가게 상세 재조회로 동기화).
- 저장 개수 상한이 필요한지(현재 없음) 운영 후 판단한다.
