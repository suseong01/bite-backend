# FUNC-ADMIN-005 가게 데이터 수동 동기화

| 항목 | 내용 |
| --- | --- |
| 도메인 | ADMIN |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 관리자(요청), System(비동기 처리) |
| 기능 목적 | 가게 데이터는 매일 새벽 공공데이터 동기화 배치([FUNC-STORE-001](../store/FUNC-STORE-001.md))로 반영되지만, 새벽 배치가 실패했거나 공공데이터 쪽 수정이 확인되어 다음 날까지 기다릴 수 없을 때 관리자가 같은 동기화를 즉시 실행한다. 동기화 로직은 새벽 배치와 완전히 같고, 실행 주체만 관리자로 기록된다. 동기화는 가게 원본만 바꾸므로 평점·랭킹에 반영하려면 관리자가 이어서 평점 배치를 실행한다([FUNC-ADMIN-004](FUNC-ADMIN-004.md)). |
| 연결 API | [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md) |

## 실행 조건
- 시작 조건: 관리자가 배치 관리 화면(S12)에서 "가게 데이터 동기화"를 실행한다.
- 업무 입력: `{ "jobName": "STORE_SYNC" }`
- 선행 조건: 관리자 권한. STORE_SYNC가 RUNNING이 아니다.
- 종료 조건: 이력 행이 RUNNING으로 생기고 `jobId`가 응답된다. 동기화 결과는 이력의 SUCCESS·FAILED와 `processed_cnt`·`failed_cnt`로 확인한다.

## 기본 처리 흐름
1. 관리자가 동기화 실행을 누른다.
2. 서버는 오래된 RUNNING 행(기본 3시간 초과)을 FAILED로 정리한 뒤 STORE_SYNC RUNNING 여부를 확인한다.
3. `batch_job_history`에 (STORE_SYNC, RUNNING, `triggered_by=ADMIN`)을 기록하고 `{ jobId, jobName: "STORE_SYNC", status: "RUNNING", chain: ["STORE_SYNC"], startedAt }`를 응답한다.
4. 비동기로 [FUNC-STORE-001](../store/FUNC-STORE-001.md)과 같은 처리를 한다: 공공데이터 변경분 수신 → `source_key` 기준 upsert → 좌표 변환·기본 카테고리·지역 지정 → 폐업 반영(`status=CLOSED`, `closed_at`) → 카카오 매칭 대상 표시.
5. 끝나면 이력을 SUCCESS(또는 FAILED)로 바꾸고 처리·실패 건수를 기록한다. 평점·랭킹 배치는 자동으로 이어서 실행하지 않는다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| STORE_SYNC가 이미 RUNNING(새벽 배치 포함) | 요청 거절 | `BATCH_RUNNING` |
| `year` 등 불필요한 필드를 보냄 | 요청 거절 | `INVALID_INPUT` |
| 공공데이터 API 호출 실패 | 이력 FAILED(`message`에 원인), 이미 반영한 건은 유지(건 단위 upsert) | 없음(배치 이력 기록) |
| 일부 건 변환 실패(좌표·카테고리) | 해당 건만 `failed_cnt`에 더하고 계속 진행. 좌표 실패는 `geocode_status=FAILED` | 없음 |
| 관리자 아님 | 공통 권한 처리 | `FORBIDDEN`(공통 제외 코드) |

## 데이터 및 상태 처리
- 쓰기: `store`(upsert, `synced_at`), `batch_job_history`
- 가게는 삭제하지 않는다. 폐업은 `status=CLOSED`와 `closed_at`만 기록한다.
- `location_fixed_at`이 있는 가게([FUNC-ADMIN-006](FUNC-ADMIN-006.md)에서 보정)의 좌표는 덮어쓰지 않는다([FUNC-STORE-001](../store/FUNC-STORE-001.md) 규칙).
- 결과 테이블(`store_score`, `ranking` 등)은 이 기능에서 바뀌지 않는다.

## 권한 및 UI 처리
- 관리자만 실행한다(`/api/admin/**`).
- 배치 관리 화면(S12)의 작업 목록에 "가게 데이터 동기화"로 표시한다. 실행 후 "평점·랭킹 다시 계산" 실행을 안내할 수 있다.

## 연관 기능
- 실행 로직: [FUNC-STORE-001](../store/FUNC-STORE-001.md)
- 폐업 반영: [FUNC-STORE-002](../store/FUNC-STORE-002.md)
- 후행(선택): [FUNC-ADMIN-004](FUNC-ADMIN-004.md) 배치 수동 실행 및 실행 이력 조회
- 결합 API:
  - [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md) `POST /api/admin/batch-jobs` `{ "jobName": "STORE_SYNC" }`
  - 이력 조회는 [API-ADMIN-002](../../apis/admin/API-ADMIN-002.md)를 쓴다.
- 다른 기능의 책임:
  - 동기화 세부 규칙(변경분 판단, 좌표 변환, 카테고리·지역 매핑, 카카오 매칭)은 [FUNC-STORE-001](../store/FUNC-STORE-001.md)의 책임이다.

## 수용 기준
- AC-ADMIN-005-01: 실행하면 STORE_SYNC 이력이 `triggered_by=ADMIN`으로 생기고 끝나면 SUCCESS 또는 FAILED가 된다.
- AC-ADMIN-005-02: STORE_SYNC가 RUNNING이면 `BATCH_RUNNING`으로 거절된다.
- AC-ADMIN-005-03: 공공데이터에서 폐업으로 바뀐 가게는 삭제되지 않고 `status=CLOSED`가 된다.
- AC-ADMIN-005-04: 관리자가 보정한 좌표는 동기화 후에도 유지된다.
- AC-ADMIN-005-05: 동기화만으로는 `store_score`·`ranking`이 바뀌지 않는다.

## 제외 범위
- 동기화 스케줄 변경 화면
- 특정 가게만 골라 동기화
- 동기화 후 평점·랭킹 자동 연쇄 실행

## 비고
- 배치 수동 실행은 MVP에 포함한다(사용자 결정, 12/10).
- STORE_SYNC는 단독 실행이다. 동기화 뒤 평점·랭킹 재계산은 관리자가 따로 판단해 실행한다(동기화만 필요한 경우가 많고, 랭킹 기준일이 하루에 여러 번 바뀌는 것을 피한다).
- 공공데이터 API 일일 호출 한도에 따라 하루 수동 실행 횟수 제한이 필요할 수 있다.
