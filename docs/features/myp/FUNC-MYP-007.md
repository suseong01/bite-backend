# FUNC-MYP-007 핀 색 설정

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 회원이 지도 핀의 기본 카테고리별 색을 직접 바꾼다. **확장 기능으로 MVP 범위에서 제외**한다. MVP에서는 카테고리별 기본색만 쓰고, 이 문서는 확장 시 기준을 남긴다. |

## 실행 조건
- 시작 조건: (확장) 회원이 MY(S09) 설정에서 핀 색 설정을 연다.
- 업무 입력: categoryId(BASE), color(#RRGGBB)
- 선행 조건: 로그인 상태
- 종료 조건: (확장) member_pin_color가 저장되고 이후 지도 핀 응답에 반영된다. MVP에서는 구현하지 않는다.

## 기본 처리 흐름
MVP 구현 없음. 확장 시 아래 흐름을 기준으로 한다.

1. categoryId가 BASE 카테고리인지, color가 #RRGGBB 형식인지 검증한다.
2. member_pin_color(member_id, category_id, color)를 upsert한다.
3. 기본색으로 되돌리면 해당 행을 삭제한다.
4. 저장 지도 핀·리뷰 지도 핀 응답에 회원 색을 덧붙인다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| (확장) 잘못된 categoryId, color 형식 오류 | 저장하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- (확장) member_pin_color(member_id, category_id, color). UNIQUE(member_id, category_id). ERD에는 확장 테이블로 표기되어 있다.
- MVP에서는 이 테이블을 만들지 않아도 된다.

## 권한 및 UI 처리
- 본인만 설정한다.
- MVP 화면에는 설정 메뉴를 노출하지 않는다.

## 연관 기능
- 후행(확장): [FUNC-MYP-004](FUNC-MYP-004.md) 저장 지도 핀 표시, [FUNC-MYP-006](FUNC-MYP-006.md) 내 리뷰 지도 조회
- 결합 API: MVP API 없음.
- 다른 기능의 책임: 카테고리별 기본색 정의는 프론트 상수가 맡는다.

## 수용 기준
- AC-MYP-007-01: MVP 화면과 API에 핀 색 설정이 노출되지 않는다.
- AC-MYP-007-02: MVP 지도 핀은 카테고리별 기본색으로 표시된다.

## 제외 범위
- MVP 전체(설정 화면, API, 테이블)

## 비고
- MVP 범위에서 제외한다. 저장 지도 핀 API([API-MYP-005](../../apis/myp/API-MYP-005.md)) 응답에도 색 필드를 넣지 않는다.
- 확장 착수 시 API 경로와 응답 필드를 정한다.
