# API-STORE-007 가게의 폐업 신고 또는 정보 수정 제안을 접수하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/stores/{storeId}/reports` |
| Method | POST |
| 도메인 | STORE |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-013](../../features/store/FUNC-STORE-013.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 회원이 가게의 폐업 신고(`CLOSED`) 또는 정보 수정 제안(`INFO_EDIT`)을 접수한다. 관리자가 처리하기 전에는 가게 정보·상태를 바꾸지 않는다 |
| 쓰는 곳 | 가게 상세 화면(S04) 하단 "정보 수정 제안 / 폐업 신고" → 신고 시트 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰. 신고자는 토큰에서 정한다 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `storeId` | Path | Number | O | 1 이상 정수 | 가게 ID |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `type` | String (Enum) | O | `CLOSED`, `INFO_EDIT` | 신고 종류 |
| `content` | String | 조건부 | 최대 500자. `INFO_EDIT`이면 필수(무엇이 틀렸는지 설명) | 신고 내용 |

예시

폐업 신고

```json
{
  "type": "CLOSED",
  "content": "11월 말에 문을 닫았어요."
}
```

정보 수정 제안

```json
{
  "type": "INFO_EDIT",
  "content": "전화번호가 02-111-2222로 바뀌었어요."
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `reportId` | Number | O | 신고 ID | `store_report.id` |
| `type` | String (Enum) | O | `CLOSED`, `INFO_EDIT` | `store_report.report_type` |
| `status` | String (Enum) | O | 접수 직후 항상 `PENDING`. 이후 관리자가 `ACCEPTED`, `REJECTED`로 처리 | `store_report.status` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reportId": 15,
    "type": "CLOSED",
    "status": "PENDING"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `type` 누락·허용값 아님, `content` 500자 초과, `INFO_EDIT`인데 `content` 없음
- `STORE_NOT_FOUND`: 없는 가게
- `STORE_CLOSED`: 이미 폐업 처리된 가게에 폐업 신고
- `REPORT_ALREADY_EXISTS`: 같은 회원이 같은 가게·같은 종류로 처리 대기(`PENDING`) 중인 신고가 있음
- `MEMBER_SANCTIONED`: 제재 기간 중인 회원

## 비고
- 처리된 신고(`ACCEPTED`, `REJECTED`)가 있어도 새로 신고할 수 있다.
- 중복 판단은 (회원, 가게, 종류, `PENDING`) 기준이다. 동시 요청은 트랜잭션 안에서 다시 확인해 한 건만 저장한다.
- 관리자 처리: [API-ADMIN-003](../admin/API-ADMIN-003.md), [API-ADMIN-004](../admin/API-ADMIN-004.md). 폐업 신고가 `ACCEPTED`되면 `store.status=CLOSED`, `closed_at`이 기록된다.
- 정보 수정 제안은 자유 서술로 받는다(`payload`는 MVP에서 쓰지 않음). 관리자가 확정해도 신고 상태만 바뀌며 가게 정보는 자동으로 바뀌지 않는다. 좌표 문제는 관리자가 [API-ADMIN-006](../admin/API-ADMIN-006.md)로 고친다.
