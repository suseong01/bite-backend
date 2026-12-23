# API-ADMIN-001 일일 배치(가게 동기화·평점·랭킹)와 BITE 100 선정을 관리자가 수동 실행하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/batch-jobs` |
| Method | POST |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-004](../../features/admin/FUNC-ADMIN-004.md), [FUNC-ADMIN-005](../../features/admin/FUNC-ADMIN-005.md), [FUNC-AWARD-001](../../features/award/FUNC-AWARD-001.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 관리자가 일일 배치 작업이나 BITE 100 선정을 즉시 실행한다. 요청은 실행 이력을 RUNNING으로 남기고 바로 응답하며, 실제 처리는 비동기로 진행된다. 진행·결과는 배치 이력 조회 API로 확인한다 |
| 쓰는 곳 | 관리자 화면(S12) 배치 관리 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |
| Content-Type | `application/json` | O |  |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `jobName` | String (Enum) | O | `STORE_SYNC`, `REVIEWER_WEIGHT`, `STORE_SCORE`, `RANKING`, `BITE100` | 실행할 작업 |
| `year` | Number | 조건부 | `BITE100`일 때만 필수. 실행 시점(KST) 연도 또는 직전 연도. 다른 작업에 보내면 오류 | BITE 100 선정 연도 |

작업별 실행 범위

| jobName | 실제로 실행되는 작업(순서대로) | 하는 일 |
| --- | --- | --- |
| `STORE_SYNC` | STORE_SYNC | 공공데이터 가게 동기화(배치 1단계) |
| `REVIEWER_WEIGHT` | REVIEWER_WEIGHT → STORE_SCORE → RANKING | 리뷰어 가중치·BITE 평균·리뷰 반영도부터 랭킹까지 다시 계산(2~5단계) |
| `STORE_SCORE` | STORE_SCORE → RANKING | 가게 평점부터 랭킹까지(4~5단계) |
| `RANKING` | RANKING | 실시간 랭킹·트렌드·트렌드 키워드(5단계) |
| `BITE100` | BITE100 | BITE 100 선정(연 1회). 평소에는 매년 정해진 날 스케줄러가 자동 실행하며, 이 API는 자동 실행 실패 또는 선정일 전 선정에 쓴다 |

예시

평점·랭킹 다시 계산

```json
{
  "jobName": "REVIEWER_WEIGHT"
}
```

BITE 100 선정

```json
{
  "jobName": "BITE100",
  "year": 2026
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `jobId` | Number | 첫 작업의 실행 이력 ID | `batch_job_history.id` |
| `jobName` | String (Enum) | 요청한 작업 | `batch_job_history.job_name` |
| `status` | String (Enum) | 항상 `RUNNING` | `batch_job_history.status` |
| `chain` | Array<String> | 이어서 실행될 작업 이름 목록(요청 작업 포함, 순서대로) | - |
| `startedAt` | String (DateTime) | 시작 시각(+09:00) | `batch_job_history.started_at` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "jobId": 91,
    "jobName": "REVIEWER_WEIGHT",
    "status": "RUNNING",
    "chain": ["REVIEWER_WEIGHT", "STORE_SCORE", "RANKING"],
    "startedAt": "2026-12-10T15:02:11+09:00"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `jobName` 누락·허용 값 아님, `BITE100`인데 `year` 누락·범위 밖, 다른 작업에 `year`를 보냄
- `BITE100_ALREADY_SELECTED`: 이미 선정 결과가 있는 연도로 `BITE100` 요청
- `BATCH_RUNNING`: 실행 범위(`chain`)의 작업 중 하나라도 RUNNING

## 비고
- 성공은 공통 규칙대로 200이며, 비동기임은 `status: RUNNING`으로 알린다.
- 중복 실행 방지: 같은 `job_name`의 RUNNING 행이 있으면 거절한다. 서버가 비정상 종료되어 RUNNING이 남은 경우를 위해 `started_at`이 설정 시간(기본 3시간)보다 오래된 RUNNING 행은 시작 전에 FAILED(`message`: 시간 초과)로 바꾼다.
- 체인 작업은 앞 작업이 SUCCESS일 때만 다음 작업을 시작하며, 작업마다 이력 행이 따로 생긴다(`triggered_by=ADMIN`). 앞 작업이 실패하면 뒤 작업은 시작하지 않는다.
- BITE100 자동 실행(기본 매년 1월 2일 04:00 KST, 직전 연도)은 이 API를 거치지 않고 같은 처리 로직을 `triggered_by=SCHEDULER`로 실행한다. 관리자가 먼저 선정한 연도는 자동 실행이 건너뛴다.
- 스케줄러의 새벽 배치와 겹치면 먼저 시작한 쪽이 RUNNING을 잡고, 뒤쪽은 거절(관리자) 또는 건너뜀(스케줄러)이다.
