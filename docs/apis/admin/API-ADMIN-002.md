# API-ADMIN-002 배치 실행 이력을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/batch-jobs` |
| Method | GET |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-004](../../features/admin/FUNC-ADMIN-004.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 스케줄러와 관리자가 실행한 배치 작업 이력을 최신순으로 페이지 단위로 돌려준다. 수동 실행 후 진행 상태(RUNNING → SUCCESS/FAILED)를 확인하는 데 쓴다 |
| 쓰는 곳 | 관리자 화면(S12) 배치 관리 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `jobName` | Query | String (Enum) | X | `STORE_SYNC`, `REVIEWER_WEIGHT`, `STORE_SCORE`, `RANKING`, `BITE100`, `PHOTO_CLEANUP`, `SPECIALTY_CATEGORY`, `SPECIALTY_BACKFILL` | 작업 종류 필터 |
| `status` | Query | String (Enum) | X | `RUNNING`, `SUCCESS`, `FAILED` | 상태 필터 |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/admin/batch-jobs?jobName=RANKING&page=0&size=20
```

### Body
없음

## Response
### 응답 필드
응답 `data` (공통 문서 2.3 페이지 응답)

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | 이력. `started_at` 내림차순, 같으면 ID 내림차순. 없으면 `[]` | `batch_job_history` |
| `page`, `size`, `totalCount`, `hasNext` | Number, Number, Number, Boolean | 페이지 정보 | - |

응답 `items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `jobId` | Number | 이력 ID | `id` |
| `jobName` | String (Enum) | 작업 이름(요청 필터와 같은 값) | `job_name` |
| `status` | String (Enum) | `RUNNING`, `SUCCESS`, `FAILED` | `status` |
| `triggeredBy` | String (Enum) | `SCHEDULER`, `ADMIN` | `triggered_by` |
| `startedAt` | String (DateTime) | 시작 시각(+09:00) | `started_at` |
| `finishedAt` | String (DateTime) \| null | 종료 시각. RUNNING이면 `null` | `finished_at` |
| `processedCnt` | Number | 처리 건수 | `processed_cnt` |
| `failedCnt` | Number | 실패 건수 | `failed_cnt` |
| `message` | String \| null | 실패 원인·요약(500자 이하) | `message` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "jobId": 93,
        "jobName": "RANKING",
        "status": "RUNNING",
        "triggeredBy": "ADMIN",
        "startedAt": "2026-12-10T15:04:40+09:00",
        "finishedAt": null,
        "processedCnt": 0,
        "failedCnt": 0,
        "message": null
      },
      {
        "jobId": 88,
        "jobName": "RANKING",
        "status": "FAILED",
        "triggeredBy": "SCHEDULER",
        "startedAt": "2026-12-10T04:30:00+09:00",
        "finishedAt": "2026-12-10T04:31:05+09:00",
        "processedCnt": 0,
        "failedCnt": 0,
        "message": "DB 연결 시간 초과. 기준일 2026-12-10 행 삭제 후 종료"
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 2,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `jobName`·`status`가 허용 값 아님, `page`·`size` 범위 오류

## 비고
- `PHOTO_CLEANUP`(미연결 사진 정리, 배치 5-0)와 `SPECIALTY_CATEGORY`(특화 카테고리 보정, 배치 6)는 스케줄러만 실행하며 이력 조회에만 나온다.
- `SPECIALTY_BACKFILL`(특화 카테고리 일괄 분류, [FUNC-COMMON-002](../../features/common/FUNC-COMMON-002.md))은 운영자가 서버 실행 옵션으로 돌리는 1회성 작업이며 이력 조회에만 나온다(`triggeredBy=ADMIN`).
- 화면은 RUNNING 행이 있으면 10초 간격으로 다시 조회한다(프론트).
