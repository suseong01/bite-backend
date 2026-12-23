# FUNC-ADMIN-004 배치 수동 실행 및 실행 이력 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | ADMIN |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 관리자(요청), System(비동기 처리) |
| 기능 목적 | 일일 배치는 매일 새벽 스케줄러가 자동으로 돌지만, 실패했거나 데이터를 고친 뒤 바로 다시 계산해야 할 때 관리자가 평점·랭킹 배치를 즉시 실행할 수 있게 한다. BITE 100 선정도 매년 정해진 날 자동으로 실행되지만, 자동 실행이 실패했거나 선정일 전에 먼저 선정해야 할 때 같은 경로로 수동 실행한다. 모든 실행(자동·수동)의 결과는 배치 이력으로 남고, 관리자는 이력 목록에서 진행 상태와 실패 원인을 확인한다. 가게 데이터 동기화(STORE_SYNC)의 수동 실행은 같은 API를 쓰지만 [FUNC-ADMIN-005](FUNC-ADMIN-005.md)에서 다룬다. |
| 연결 API | [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md), [API-ADMIN-002](../../apis/admin/API-ADMIN-002.md) |

## 실행 조건
- 시작 조건: 관리자가 배치 관리 화면(S12)에서 작업을 골라 실행하거나, 이력 목록을 연다.
- 업무 입력: `jobName`(`REVIEWER_WEIGHT`, `STORE_SCORE`, `RANKING`, `BITE100`), `BITE100`이면 `year`. 이력 조회는 `jobName`·`status` 필터와 페이지.
- 선행 조건: 관리자 권한. 실행 범위의 작업 중 RUNNING인 것이 없다.
- 종료 조건: 실행 요청은 이력 행이 RUNNING으로 생기고 `jobId`가 응답되면 끝난다. 실제 처리 결과는 이력의 SUCCESS·FAILED로 확인한다.

## 기본 처리 흐름
**실행**
1. 관리자가 작업을 고르고 실행을 누른다. `BITE100`이면 선정 연도를 고른다.
2. 서버는 입력을 확인하고 작업별 실행 범위(chain)를 정한다.

| jobName | 실행 범위 |
| --- | --- |
| `REVIEWER_WEIGHT` | REVIEWER_WEIGHT → STORE_SCORE → RANKING |
| `STORE_SCORE` | STORE_SCORE → RANKING |
| `RANKING` | RANKING(실시간·트렌드·트렌드 키워드) |
| `BITE100` | BITE100 |

3. 시작 시각이 설정 시간(기본 3시간)보다 오래된 RUNNING 행은 FAILED(`message`: 시간 초과)로 정리한다.
4. 실행 범위의 작업 중 RUNNING이 있으면 거절한다. 없으면 첫 작업을 `batch_job_history`에 (RUNNING, `triggered_by=ADMIN`)로 기록하고 `{ jobId, jobName, status: RUNNING, chain, startedAt }`를 응답한다.
5. 비동기로 첫 작업을 처리하고, SUCCESS면 다음 작업의 이력 행을 새로 만들어 이어서 처리한다. 하나라도 FAILED면 뒤 작업은 시작하지 않는다.

**이력 조회**
1. 관리자가 이력 목록을 열면 `batch_job_history`를 `started_at` 최신순으로 페이지 조회한다.
2. 각 행의 작업명, 상태, 실행 주체(SCHEDULER·ADMIN), 시작·종료 시각, 처리·실패 건수, 메시지를 보여 준다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| `jobName` 누락·허용 값 아님 | 요청 거절 | `INVALID_INPUT` |
| `BITE100`인데 `year` 누락·올해/작년이 아님, 다른 작업에 `year`를 보냄 | 요청 거절 | `INVALID_INPUT` |
| 이미 선정된 연도로 `BITE100` 요청 | 요청 거절(1년 고정) | `BITE100_ALREADY_SELECTED` |
| 실행 범위의 작업 중 RUNNING이 있음(스케줄러 실행 포함) | 요청 거절 | `BATCH_RUNNING` |
| 두 관리자가 동시에 실행 | 먼저 RUNNING을 기록한 쪽만 시작, 다른 쪽은 거절 | `BATCH_RUNNING` |
| 처리 중 예외 | 해당 작업 FAILED(`message`에 원인 요약), 뒤 작업 미실행. 계산 결과 반영 규칙은 각 배치 기능을 따른다 | 없음(배치 이력 기록) |
| 이력 조회 필터 값 오류 | 요청 거절 | `INVALID_INPUT` |
| 관리자 아님 | 공통 권한 처리 | `FORBIDDEN`(공통 제외 코드) |

## 데이터 및 상태 처리
- 쓰기: `batch_job_history`(`job_name`, `status` RUNNING→SUCCESS/FAILED, `triggered_by` ADMIN, `started_at`, `finished_at`, `processed_cnt`, `failed_cnt`, `message`)
- 각 작업이 쓰는 결과 테이블은 해당 배치 기능을 따른다(REVIEWER_WEIGHT: `reviewer_stat`·`reviewer_expertise`·`review_weight`, STORE_SCORE: `store_score`, RANKING: `ranking`·`trend_keyword`, BITE100: `bite100_award`).
- 미연결 사진 정리, 특화 카테고리 보정은 스케줄러 전용이며 이력에는 나타나지만 수동 실행 대상이 아니다.
- 이력은 삭제하지 않는다.

## 권한 및 UI 처리
- 관리자만 접근한다(`/api/admin/**`).
- 배치 관리 화면(S12): 작업 선택, BITE 100 선정 연도 선택, 실행 버튼, 이력 목록(필터·페이지).
- 실행 직후 응답의 `chain`으로 이어서 돌 작업을 안내하고, 이력 목록에서 상태를 새로고침해 확인한다.
- RUNNING 작업이 있으면 실행 버튼을 비활성화해도 되지만, 최종 판단은 서버의 `BATCH_RUNNING`이다.

## 연관 기능
- 실행 대상: [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md), [FUNC-RANKING-002](../ranking/FUNC-RANKING-002.md), [FUNC-AWARD-001](../award/FUNC-AWARD-001.md)
- 같은 API를 쓰는 기능: [FUNC-ADMIN-005](FUNC-ADMIN-005.md) 가게 데이터 수동 동기화
- 결합 API:
  - 실행: [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md) `POST /api/admin/batch-jobs` `{ jobName, year? }` → `{ jobId, jobName, status, chain, startedAt }`
  - 이력: [API-ADMIN-002](../../apis/admin/API-ADMIN-002.md) `GET /api/admin/batch-jobs?jobName&status&page&size`
- 결합 계약: `job_name` 값: `STORE_SYNC`, `REVIEWER_WEIGHT`, `STORE_SCORE`, `RANKING`, `BITE100`(수동 실행 가능), 그 외 스케줄러 전용 작업명은 이력에만 나타난다.
- 다른 기능의 책임:
  - 각 작업의 계산 규칙과 실패 시 결과 처리(예: 랭킹 기준일 행 삭제, BITE 100 롤백)는 RANKING·AWARD 기능의 책임이다.
  - 스케줄러 시각과 자동 실행은 각 배치 기능의 책임이다.

## 수용 기준
- AC-ADMIN-004-01: `REVIEWER_WEIGHT`를 실행하면 REVIEWER_WEIGHT, STORE_SCORE, RANKING 이력이 순서대로 생기고 모두 SUCCESS가 된다.
- AC-ADMIN-004-02: 체인 중간 작업이 FAILED면 뒤 작업의 이력 행이 생기지 않는다.
- AC-ADMIN-004-03: 실행 범위의 작업이 RUNNING이면 `BATCH_RUNNING`으로 거절된다.
- AC-ADMIN-004-04: 3시간보다 오래된 RUNNING 행은 새 실행 전에 FAILED로 바뀌고 새 실행이 시작된다.
- AC-ADMIN-004-05: `BITE100`에 `year`가 없으면 `INVALID_INPUT`, 이미 선정된 연도면 `BITE100_ALREADY_SELECTED`다.
- AC-ADMIN-004-06: 이력 목록은 최신순이며, 스케줄러 실행은 `triggeredBy=SCHEDULER`, 수동 실행은 `ADMIN`으로 보인다.
- AC-ADMIN-004-07: 관리자가 아니면 두 API 모두 접근할 수 없다.

## 제외 범위
- 스케줄 시각 변경 화면(설정 파일로 관리)
- 실행 중인 작업 취소
- 미연결 사진 정리·특화 카테고리 보정의 수동 실행
- 가게 데이터 동기화 수동 실행([FUNC-ADMIN-005](FUNC-ADMIN-005.md))

## 비고
- 배치 수동 실행은 MVP에 포함한다(사용자 결정, 12/10). BITE 100은 매년 정해진 날 자동 실행 + 관리자 수동 실행을 모두 둔다.
- 앞 단계 결과에 의존하는 작업은 뒤 단계까지 자동으로 이어서 실행해 결과가 어긋나지 않게 한다.
- 중복 실행 방지는 `batch_job_history`의 RUNNING 행으로 한다. 비정상 종료로 남은 RUNNING은 시간 초과 규칙으로 정리한다.
- 요청은 바로 응답하고 처리는 비동기로 한다(공통 규칙상 성공은 200, 상태는 `RUNNING`).
