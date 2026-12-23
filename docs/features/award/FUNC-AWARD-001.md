# FUNC-AWARD-001 BITE 100 선정 실행

| 항목 | 내용 |
| --- | --- |
| 도메인 | AWARD |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System(매년 정해진 날 자동 실행), 관리자(수동 실행 요청) |
| 기능 목적 | 연 1회 정해진 날 스케줄러가 자동으로 실행하거나 관리자가 선정 연도를 지정해 수동으로 실행하면, 그 시점의 최신 실시간 랭킹(REALTIME)을 기준으로 지역 × 분야 조합마다 상위 100곳을 BITE 100으로 지명해 `bite100_award`에 저장한다. 선정 결과는 1년 동안 바꾸지 않으며, 랭킹이 매일 바뀌어도 BITE 100 명단과 배지는 그대로 유지된다. 직전 연도에도 같은 조합에 선정된 가게는 연속 선정 횟수를 함께 기록한다. |
| 연결 API | [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md) |

## 실행 조건
- 시작 조건(자동): 설정된 선정일·시각(`bite100.schedule`, 기본값 매년 1월 2일 04:00 KST)에 스케줄러가 `year = 실행 연도 - 1`로 실행한다. 일 배치(02:00 시작)가 끝난 뒤가 되도록 시각을 정한다.
- 시작 조건(수동): 관리자가 배치 수동 실행 API에 `{ "jobName": "BITE100", "year": 2026 }`을 보낸다([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)). 자동 실행이 실패했거나 정해진 날 전에 먼저 선정해야 할 때 쓴다.
- 업무 입력: 선정 연도 `year`, 최신 기준일 `ranking(REALTIME)`, 직전 연도 `bite100_award`, `store.status`
- 선행 조건: 수동 실행은 관리자 권한이 필요하다. `year`는 실행 시점(KST) 연도 또는 직전 연도이고, 그 연도의 선정 행이 아직 없다. BITE100 작업이 RUNNING이 아니다.
- 종료 조건: 선정 연도의 모든 조합 행이 한 트랜잭션으로 저장되고 배치 이력이 SUCCESS가 된다.

## 기본 처리 흐름
1. 입력과 중복을 확인하고 `batch_job_history`에 (BITE100, RUNNING, `triggered_by`=SCHEDULER 또는 ADMIN)을 기록한다. 수동 실행이면 `jobId`를 바로 돌려주고 이후는 비동기로 처리한다.
2. REALTIME의 가장 최근 `ranking_date`를 선정 기준일로 정한다.
3. 기준일의 모든 (지역, 카테고리) 조합에서 `rank_no` 1~100 행을 읽고, 그사이 폐업(`store.status=CLOSED`)한 가게는 뺀다.
4. 가게마다 연속 선정 횟수를 정한다: `(year-1, 같은 region_id, 같은 category_id, 같은 store_id)` 행이 있으면 그 `consecutive_years + 1`, 없으면 `1`.
5. `bite100_award(award_year, region_id, category_id, store_id, consecutive_years, selected_at)`로 한 트랜잭션에 넣는다.
6. 배치 이력을 SUCCESS로 바꾸고 `processed_cnt`(넣은 행 수), `message`(선정 기준일)를 기록한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| `year` 누락, 4자리 정수 아님, 올해·작년이 아님 | 요청 거절 | `INVALID_INPUT` |
| 그 연도 선정 행이 이미 있음(1년 고정) | 요청 거절. 다시 선정하지 않는다 | `BITE100_ALREADY_SELECTED` |
| BITE100 작업이 이미 RUNNING | 요청 거절 | `BATCH_RUNNING` |
| 자동 실행 시점에 그 연도 선정 행이 이미 있음(관리자가 먼저 수동 선정) | 선정하지 않고 이력에 SUCCESS, `processed_cnt=0`, `message`: 이미 선정됨 | 없음(배치 이력 기록) |
| 자동 실행 시점에 BITE100이 RUNNING | 새로 시작하지 않고 애플리케이션 로그만 남긴다. 관리자가 결과를 보고 필요하면 수동 실행한다 | 없음 |
| 관리자 아님 | 공통 권한 처리 | `FORBIDDEN`(공통 제외 코드) |
| REALTIME 랭킹이 한 번도 없음 | 비동기 처리에서 행을 넣지 않고 FAILED(`message`: 랭킹 결과 없음) | 없음(배치 이력 기록) |
| 조합의 후보가 100개 미만 | 있는 만큼만 선정 | 없음 |
| 저장 중 예외(UNIQUE 위반 포함) | 트랜잭션 롤백, 행이 하나도 남지 않음, FAILED 기록. 관리자는 원인 확인 후 다시 실행할 수 있다 | 없음(배치 이력 기록) |

## 데이터 및 상태 처리
- 쓰기: `bite100_award`(UNIQUE `award_year, region_id, category_id, store_id`), `batch_job_history`
- 읽기: `ranking`(REALTIME 최신 기준일), `store`(status), 직전 연도 `bite100_award`
- `category_id=0`은 전체(FK 없음), `region_id=1`은 전국.
- 선정 후 수정·삭제 API는 없다(1년 고정).

## 권한 및 UI 처리
- 자동 실행은 사용자 요청 없이 스케줄러가 한다. 수동 실행은 관리자만 할 수 있다(`/api/admin/**`).
- 관리자 배치 화면(S12)에서 연도를 고르고 실행한다. 실행 후 배치 이력 목록에서 진행 상태를 본다.
- 사용자 화면에는 선정 결과가 BITE 100 화면(S06)과 배지로 나타난다.

## 연관 기능
- 선행: [FUNC-RANKING-002](../ranking/FUNC-RANKING-002.md)
- 실행 경로: 스케줄러(자동), [FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md)(수동)
- 후행: [FUNC-AWARD-002](FUNC-AWARD-002.md) 연도별 선정 명단 조회, [FUNC-AWARD-003](FUNC-AWARD-003.md) 선정 뱃지
- 결합 API: [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md) 요청 `jobName=BITE100`, `year` 필수. 응답 `{ jobId, jobName, status: "RUNNING" }`.
- 결합 계약: 배치 이력 `job_name`은 `BITE100`이다.
- 다른 기능의 책임:
  - 실행 API의 권한·중복 실행 확인 응답은 ADMIN 도메인([FUNC-ADMIN-004](../admin/FUNC-ADMIN-004.md))의 책임이다.
  - 랭킹 계산은 RANKING 도메인의 책임이다.

## 수용 기준
- AC-AWARD-001-01: 실행하면 최신 기준일 REALTIME 조합마다 최대 100곳이 선정 연도로 저장된다.
- AC-AWARD-001-02: 같은 연도를 다시 실행하면 `BITE100_ALREADY_SELECTED`로 거절되고 기존 결과는 바뀌지 않는다.
- AC-AWARD-001-03: 2025년에 서울특별시·일식으로 선정된 가게가 2026년에도 같은 조합으로 선정되면 `consecutive_years=2`다.
- AC-AWARD-001-04: 기준일 이후 폐업한 가게는 선정되지 않는다.
- AC-AWARD-001-05: 저장 중 실패하면 그 연도 행이 하나도 남지 않는다.
- AC-AWARD-001-06: 실행 중 다시 요청하면 `BATCH_RUNNING`이다.
- AC-AWARD-001-07: 설정된 선정일에 스케줄러가 직전 연도로 실행하고 이력의 `triggered_by`가 SCHEDULER다.
- AC-AWARD-001-08: 관리자가 먼저 선정한 연도는 자동 실행 때 다시 선정되지 않고 기존 결과가 유지된다.

## 제외 범위
- 선정 결과의 수동 추가·수정·삭제
- 관리자 화면에서 선정일 설정 변경(설정 파일로 관리)
- 선정 공식(평점 외 요소) 별도 정의

## 비고
- 선정 기준 = 실행 시점의 최신 REALTIME Top100(조합별). 별도 선정 공식은 두지 않는다.
- 매년 정해진 날 스케줄러가 자동 선정하고, 관리자도 수동으로 실행할 수 있다(사용자 결정). 선정일은 설정값으로 두며 기본값은 1월 2일 04:00 KST, 선정 연도는 직전 연도다.
- 자동·수동 모두 같은 처리 로직과 같은 중복 규칙(연도당 1회)을 쓴다.
- 이미 선정된 연도는 다시 실행할 수 없으며 전용 코드 `BITE100_ALREADY_SELECTED`(409)를 쓴다.
- 연속 선정은 같은 지역·같은 분야 조합에서 직전 연도에 선정되었는지로 판단한다.
