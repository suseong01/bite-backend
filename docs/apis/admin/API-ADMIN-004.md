# API-ADMIN-004 가게 신고를 확정·기각하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/store-reports/{reportId}` |
| Method | PATCH |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-006](../../features/admin/FUNC-ADMIN-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 관리자가 처리 대기(PENDING) 가게 신고를 확정(ACCEPTED)하거나 기각(REJECTED)한다. 폐업 신고를 확정하면 가게를 폐업(CLOSED) 처리하고, 같은 가게의 다른 대기 중 폐업 신고도 함께 확정한다. 정보 수정 요청은 상태만 바꾸며 가게 정보는 자동으로 바꾸지 않는다 |
| 쓰는 곳 | 관리자 화면(S12) 가게 신고 관리 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |
| Content-Type | `application/json` | O |  |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `reportId` | Number | O | 1 이상 | 처리할 신고 ID |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `status` | String (Enum) | O | `ACCEPTED`, `REJECTED` | 처리 결과. `PENDING`으로 되돌릴 수 없다 |

예시

폐업 신고 확정

```json
{
  "status": "ACCEPTED"
}
```

기각

```json
{
  "status": "REJECTED"
}
```

## Response
### 응답 필드
응답 `data`

[API-ADMIN-003](API-ADMIN-003.md) `items[]` 한 건과 같은 필드에 아래 필드가 더해진다.

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `reportId` … `handledBy` | - | [API-ADMIN-003](API-ADMIN-003.md) `items[]`와 같음. 처리 직후 값(`store.status`는 반영 후 값) | `store_report.*` |
| `acceptedTogetherCount` | Number | 함께 확정된 같은 가게의 다른 PENDING 폐업 신고 수. 폐업 신고 확정이 아니면 0 | - |

### 예시
폐업 신고 확정(같은 가게 대기 신고 2건 함께 확정)

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reportId": 301,
    "type": "CLOSED",
    "status": "ACCEPTED",
    "content": "11월 말에 문 닫았어요. 간판도 내려갔습니다.",
    "store": {
      "storeId": 1024,
      "name": "을지면옥",
      "status": "CLOSED",
      "roadAddress": "서울특별시 중구 충무로14길 2-1"
    },
    "reporter": {
      "memberId": 17,
      "nickname": "냉면러버"
    },
    "createdAt": "2026-12-09T21:14:03+09:00",
    "handledAt": "2026-12-10T15:20:00+09:00",
    "handledBy": {
      "memberId": 1,
      "nickname": "관리자"
    },
    "acceptedTogetherCount": 2
  }
}
```

정보 수정 요청 기각

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reportId": 288,
    "type": "INFO_EDIT",
    "status": "REJECTED",
    "content": "전화번호가 02-000-0000으로 바뀌었어요.",
    "store": {
      "storeId": 77,
      "name": "하동관",
      "status": "OPEN",
      "roadAddress": "서울특별시 중구 명동9길 12"
    },
    "reporter": {
      "memberId": 5,
      "nickname": "곰탕한그릇"
    },
    "createdAt": "2026-12-01T12:00:00+09:00",
    "handledAt": "2026-12-10T15:21:00+09:00",
    "handledBy": {
      "memberId": 1,
      "nickname": "관리자"
    },
    "acceptedTogetherCount": 0
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `status` 누락 또는 `ACCEPTED`·`REJECTED`가 아님(`PENDING` 포함), `reportId` 형식 오류
- `REPORT_NOT_FOUND`: 없는 신고 ID
- `REPORT_ALREADY_HANDLED`: 이미 ACCEPTED·REJECTED인 신고(다른 관리자가 먼저 처리했거나 함께 확정된 경우 포함)

## 비고
- 한 트랜잭션에서 처리한다.
  1. `UPDATE store_report SET status=?, handled_by=?, handled_at=NOW() WHERE id=? AND status='PENDING'`. 바뀐 행이 0이면 신고가 없으면 `REPORT_NOT_FOUND`, 있으면 `REPORT_ALREADY_HANDLED`.
  2. `CLOSED` + `ACCEPTED`이면 `store.status=CLOSED`, `store.closed_at`=처리일(KST)로 바꾸고, 같은 가게의 다른 PENDING `CLOSED` 신고를 같은 관리자·시각으로 ACCEPTED 처리한다. 이미 CLOSED인 가게면 가게 값은 그대로 둔다.
- `INFO_EDIT` + `ACCEPTED`는 신고 상태만 바꾼다. 실제 정보 수정은 MVP 범위 밖이며, 좌표 문제는 [API-ADMIN-006](API-ADMIN-006.md)으로 고친다.
- 폐업 처리된 가게는 이후 리뷰 작성·찜 추가에서 `STORE_CLOSED`가 되고, 다음 랭킹 계산부터 후보에서 빠진다. 기존 리뷰·찜·BITE 100 이력은 지우지 않는다.
- 폐업 확정을 되돌리는 API는 없다. 공공데이터 동기화에서 영업 상태가 다시 들어오면 STORE_SYNC 규칙을 따른다.
