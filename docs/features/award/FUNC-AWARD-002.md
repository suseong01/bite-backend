# FUNC-AWARD-002 연도별 선정 명단 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | AWARD |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | BITE 100 화면에서 사용자가 연도 탭을 고르고, 지역 × 분야 카드 중 하나를 눌러 그 조합의 선정 가게 명단을 본다. 명단은 순위 없이 가게 이름 가나다순으로 보여 주어 "100곳 안에 들었다"는 의미만 전달하고, 각 가게에 연속 선정 횟수를 표시한다. 연도 목록, 카드 목록, 명단 세 API로 구성된다. |
| 연결 API | [API-AWARD-001](../../apis/award/API-AWARD-001.md), [API-AWARD-002](../../apis/award/API-AWARD-002.md), [API-AWARD-003](../../apis/award/API-AWARD-003.md) |

## 실행 조건
- 시작 조건: BITE 100 화면(S06) 진입, 연도 탭·카드 선택, 홈(S01) BITE 100 카드 표시
- 업무 입력: 연도, 지역(기본 전국), 분야(기본 전체), 페이지
- 선행 조건: 없음. 선정 이력이 없으면 빈 목록이다.
- 종료 조건: 연도 목록·카드 목록·명단이 반환된다.

## 기본 처리 흐름
1. 화면 진입 시 연도 목록(`GET /api/bite100/years`)을 받아 첫 연도(최신)를 기본 탭으로 연다.
2. 선택 연도의 카드 목록(`GET /api/bite100/groups?year=`)을 받아 지역 → 분야 순으로 카드를 그린다.
3. 카드를 누르면 명단(`GET /api/bite100/selections?year=&regionId=&categoryId=`)을 페이지 단위로 받는다.
4. 명단은 `store.name` 오름차순(같으면 가게 ID 내림차순)이며 항목마다 storeCard와 `consecutiveYears`를 보여 준다.
5. 항목을 누르면 가게 상세로 간다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 선정 이력이 전혀 없음 | 연도 목록 `[]`. 화면은 "BITE 100은 매년 초 발표돼요" 안내 | 없음 |
| 이력이 없는 연도·조합 | 카드·명단 `[]` | 없음 |
| `year` 누락·형식 오류, 없는 지역·분야 ID, 페이지 범위 오류 | 400 응답 | `INVALID_INPUT` |
| 선정 후 폐업한 가게 | 명단에 남고 `store.status=CLOSED`로 표시 | 없음 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `bite100_award`(uk_bite100), `store`, `store_score`, `region`, `category`
- 명단의 가게 정보(평점·상태·배지)는 선정 당시 값이 아니라 현재 값이다. 선정 사실과 `consecutiveYears`만 고정 값이다.

## 권한 및 UI 처리
- 전체 공개. 로그인 여부와 무관하다.
- 순위 숫자를 표시하지 않는다. 연속 선정이 2 이상이면 "n년 연속" 표기.
- 카드 표기: "{지역} · {분야}" + "{count}곳".

## 연관 기능
- 선행: [FUNC-AWARD-001](FUNC-AWARD-001.md) BITE 100 선정 실행
- 후행: 가게 상세 [FUNC-STORE-008](../store/FUNC-STORE-008.md)
- 결합 API: [API-AWARD-001](../../apis/award/API-AWARD-001.md), [API-AWARD-002](../../apis/award/API-AWARD-002.md), [API-AWARD-003](../../apis/award/API-AWARD-003.md)
- 결합 계약: 카드의 `region.regionId`·`category.categoryId`를 명단 API에 그대로 넘긴다.
- 다른 기능의 책임:
  - 선정 실행은 [FUNC-AWARD-001](FUNC-AWARD-001.md), 가게 카드의 BITE 100 배지는 [FUNC-AWARD-003](FUNC-AWARD-003.md)의 책임이다.

## 수용 기준
- AC-AWARD-002-01: 연도 목록은 선정 연도가 최신순으로 반환된다.
- AC-AWARD-002-02: 명단은 가게 이름 가나다순으로 반환되고 순위 정보가 없다.
- AC-AWARD-002-03: 이력이 없는 연도·조합은 빈 목록으로 성공 응답한다.
- AC-AWARD-002-04: `year`가 없으면 `INVALID_INPUT`이다.
- AC-AWARD-002-05: 카드의 `count`와 명단 `totalCount`가 같다.

## 제외 범위
- 선정 순위 표시
- 명단 내 정렬 변경·검색

## 비고
- 명단은 가나다순 고정이며 `sort`를 받지 않는다.
- 공통 페이징 규칙을 따른다(size 최대 50). 100곳은 여러 페이지로 나눠 받는다.
- 응답 목록은 `data.items`로 감싼다.
