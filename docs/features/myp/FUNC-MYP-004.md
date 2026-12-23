# FUNC-MYP-004 저장 지도 핀 표시

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내가 저장한 가고 싶은 곳을 지도 위 핀으로 보여 준다(내 맛집 지도). 핀은 기본 카테고리별 아이콘으로 구분하고, 핀을 누르면 가게 이름과 내 저장 메모를 보여 준다. 좌표가 없는 가게는 핀에서 빼고 그 수를 안내한다. |
| 연결 API | [API-MYP-005](../../apis/myp/API-MYP-005.md) |

## 실행 조건
- 시작 조건: 회원이 MY(S09) "가고 싶은 곳" 탭에서 지도 보기로 전환하거나 카테고리 필터를 바꾼다.
- 업무 입력: categoryId(선택, BASE 카테고리)
- 선행 조건: 로그인 상태
- 종료 조건: 핀 목록(items)과 좌표 없어 제외된 수(excludedCount)를 반환한다.

## 기본 처리 흐름
1. 인증된 회원 ID를 받고 categoryId를 검증한다.
2. wish ⋈ store를 member_id = 로그인 회원(그리고 categoryId 조건)으로 조회한다.
3. `store.geocode_status = OK`인 가게는 핀(items)으로, 아닌 가게는 excludedCount로 센다.
4. 핀마다 wishId, storeId, name, lat, lng, categoryId, status, reason을 담는다.
5. 저장 시각 내림차순으로 정렬해 페이징 없이 반환한다.
6. 프론트는 카카오 JS SDK로 핀을 그리고, 화면 축소 시 클러스터링은 프론트에서 처리한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 저장이 없음 | items:[], excludedCount:0. 빈 지도와 안내 문구 | - |
| 좌표 없는 가게 | 핀에서 빼고 excludedCount에 포함 | - |
| 폐업 가게 | 핀에 포함, status=CLOSED로 흐린 핀 | - |
| categoryId 형식 오류·없는 카테고리·BASE 아님 | 조회하지 않음 | INVALID_INPUT |

## 데이터 및 상태 처리
- 조회: wish(id, store_id, reason, created_at), store(name, lat, lng, category_id, status, geocode_status)
- 상태 변경 없음.
- 저장 해제([FUNC-MYP-002](FUNC-MYP-002.md)) 후 다시 조회하면 핀이 사라진다.

## 권한 및 UI 처리
- 본인만 조회한다.
- 핀 말풍선: 가게 이름, 메모(없으면 "메모 없음"), 가게 상세 이동 버튼.
- excludedCount가 1 이상이면 "지도에 표시할 수 없는 가게 N곳" 안내를 지도 아래에 보여 준다.
- 핀 색은 카테고리별 기본색을 쓴다. 회원이 색을 바꾸는 기능은 [FUNC-MYP-007](FUNC-MYP-007.md)(확장, MVP 제외)이다.

## 연관 기능
- 선행: [FUNC-MYP-001](FUNC-MYP-001.md) 가게 저장
- 후행: 가게 상세 이동, [FUNC-MYP-002](FUNC-MYP-002.md) 저장 해제·메모 수정
- 결합 API: [API-MYP-005](../../apis/myp/API-MYP-005.md) (GET /api/me/pins). 응답 {items[], excludedCount}
- 다른 기능의 책임:
  - 가게 좌표 확보(지오코딩)는 STORE 도메인 가게 동기화가 맡는다.
  - 내가 리뷰한 가게 지도는 [FUNC-MYP-006](FUNC-MYP-006.md) 내 리뷰 지도 조회가 맡는다.

## 수용 기준
- AC-MYP-004-01: 본인이 저장한 가게 중 좌표가 있는 가게만 핀으로 나온다.
- AC-MYP-004-02: 좌표 없는 저장 가게 수가 excludedCount와 같다.
- AC-MYP-004-03: 폐업 가게 핀은 status=CLOSED다.
- AC-MYP-004-04: categoryId로 거르면 해당 기본 카테고리 핀만 나온다.
- AC-MYP-004-05: 저장 해제 후 다시 조회하면 해당 핀이 없다.

## 제외 범위
- 서버 측 클러스터링(프론트 처리)
- 회원별 핀 색 설정(확장)
- 다른 회원의 저장 지도

## 비고
- 회원별 저장 수가 많지 않아 페이징·화면 영역 조회를 하지 않고 전체를 한 번에 내려준다.
- 좌표 없는 가게는 숨기지 않고 개수로 알린다.
- member_pin_color는 확장 기능으로 두고 MVP 응답에 넣지 않는다.
- 저장 수가 많은 회원(수백 곳 이상)이 생기면 화면 영역 조회로 바꿀지 운영 후 판단한다.
