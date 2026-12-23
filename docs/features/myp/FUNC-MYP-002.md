# FUNC-MYP-002 저장 해제·메모 수정

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 회원이 저장한 가고 싶은 곳을 해제(삭제)하거나 이유 메모를 바꾸거나 지운다. 본인 기록만 다룰 수 있고, 다른 회원의 기록은 존재 자체를 드러내지 않는다. |
| 연결 API | [API-MYP-003](../../apis/myp/API-MYP-003.md), [API-MYP-004](../../apis/myp/API-MYP-004.md) |

## 실행 조건
- 시작 조건: 회원이 가게 상세(S04)에서 저장(하트)을 다시 누르거나, MY(S09) "가고 싶은 곳" 항목에서 삭제·메모 편집을 누른다.
- 업무 입력: wishId(경로), 메모 수정 시 reason(String 또는 null, 최대 200자)
- 선행 조건: 로그인 상태. 해당 wish가 로그인 회원의 것이다.
- 종료 조건: 해제는 wish 행이 삭제되고, 수정은 reason이 갱신된다.

## 기본 처리 흐름
**해제**

1. 인증된 회원 ID와 wishId를 받는다.
2. `DELETE FROM wish WHERE id = ? AND member_id = ?`를 실행한다.
3. 지운 행이 1이면 data:null로 성공 응답한다. 0이면 WISH_NOT_FOUND.
4. 프론트는 가게 상세 my.wished=false, my.wishId=null로 바꾸고 목록·지도에서 항목을 뺀다.

**메모 수정**

1. reason 필드 존재와 길이(앞뒤 공백 제거 후 200자)를 검증한다. null 또는 빈 문자열이면 메모 삭제로 본다.
2. `UPDATE wish SET reason = ? WHERE id = ? AND member_id = ?`를 실행한다.
3. 바뀐 행이 0이면 WISH_NOT_FOUND. 성공하면 {wishId, reason}을 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| wishId 형식 오류, reason 필드 없음, 200자 초과 | 변경하지 않음 | INVALID_INPUT |
| 없거나 이미 지운 wish | 변경하지 않음 | WISH_NOT_FOUND |
| 다른 회원의 wish | 존재를 숨기고 같은 응답 | WISH_NOT_FOUND |
| 해제 버튼 연속 클릭 | 두 번째 요청은 WISH_NOT_FOUND. 프론트는 해제 상태로 표시 | WISH_NOT_FOUND |
| 폐업 가게의 wish | 해제·메모 수정 모두 허용 | - |

## 데이터 및 상태 처리
- 삭제: wish 행(물리 삭제). 복구 기능은 없다.
- 갱신: wish.reason (wish에는 updated_at 컬럼이 없다)
- 해제는 리뷰(review)와 무관하다. 리뷰를 쓴 가게도 저장을 해제할 수 있고 리뷰는 그대로 남는다.

## 권한 및 UI 처리
- 본인만 실행한다. 소유 확인은 SQL 조건(member_id)으로 하며 요청 body로 memberId를 받지 않는다.
- 제재 중인 회원도 해제·메모 수정은 허용한다(자기 기록 정리이므로 MEMBER_SANCTIONED 대상 아님).
- MY 목록에서 삭제는 확인 없이 바로 처리하고 "되돌리기" 없이 토스트만 보여 준다.

## 연관 기능
- 선행: [FUNC-MYP-001](FUNC-MYP-001.md) 가게 저장 (wishId 발급)
- 후행: [FUNC-MYP-003](FUNC-MYP-003.md) 저장 목록, [FUNC-MYP-004](FUNC-MYP-004.md) 저장 지도 핀 표시 결과에 반영
- 결합 API:
  - 메모 수정: [API-MYP-003](../../apis/myp/API-MYP-003.md) (PATCH /api/me/wishes/{wishId})
  - 해제: [API-MYP-004](../../apis/myp/API-MYP-004.md) (DELETE /api/me/wishes/{wishId})
  - wishId는 가게 상세 my.wishId 또는 저장 목록 items[].wishId에서 얻는다.
- 다른 기능의 책임:
  - 저장 생성과 중복 방지는 [FUNC-MYP-001](FUNC-MYP-001.md)가 맡는다.

## 수용 기준
- AC-MYP-002-01: 본인 wish를 해제하면 행이 삭제되고 저장 목록·저장 지도에서 사라진다.
- AC-MYP-002-02: 다른 회원의 wishId로 해제·수정하면 WISH_NOT_FOUND이고 데이터는 바뀌지 않는다.
- AC-MYP-002-03: reason:null 또는 빈 문자열이면 메모가 null로 지워진다.
- AC-MYP-002-04: reason이 200자를 넘거나 필드가 없으면 INVALID_INPUT이다.
- AC-MYP-002-05: 같은 wish 해제를 두 번 요청하면 두 번째는 WISH_NOT_FOUND다.
- AC-MYP-002-06: 폐업 가게의 wish도 해제·수정할 수 있다.

## 제외 범위
- 일괄 해제, 해제 되돌리기
- 저장 가게 변경(다른 가게로 옮기기)

## 비고
- 타인 기록 접근은 403이 아니라 404 WISH_NOT_FOUND로 숨긴다.
- 메모 삭제는 별도 API 없이 reason:null로 처리한다.
- 제재는 새 기록 작성만 막고, 기존 기록 삭제·수정은 막지 않는다.
