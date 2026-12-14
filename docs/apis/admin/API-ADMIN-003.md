# API-ADMIN-003 폐업 신고·정보 수정 제안 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/store-reports` |
| Method | GET |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-ADMIN-006](../../features/admin/FUNC-ADMIN-006.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 회원이 보낸 가게 신고(폐업 신고, 정보 수정 요청)를 관리자가 유형·상태별로 모아 본다. 처리 대기(PENDING) 건을 먼저 확인하고 처리 API로 넘어가는 진입점이다 |
| 쓰는 곳 | 관리자 화면(S12) 가게 신고 관리 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 |

## Request
### Path / Query Parameter
Path Parameter

없음

Query Parameter

| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `type` | String (Enum) | X | `CLOSED`, `INFO_EDIT`. 없으면 전체 | 신고 유형 |
| `status` | String (Enum) | X | `PENDING`, `ACCEPTED`, `REJECTED`. 기본값 `PENDING` | 처리 상태 |
| `storeId` | Number | X | 1 이상 | 특정 가게의 신고만 |
| `sort` | String | X | `createdAt,asc`(기본) 또는 `createdAt,desc` | 정렬. 동률은 `id desc` |
| `page` | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```txt
GET /api/admin/store-reports?type=CLOSED&status=PENDING&page=0&size=20
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array<Object> | 신고 목록 | - |
| `page` | Number | 현재 페이지 | - |
| `size` | Number | 페이지 크기 | - |
| `totalCount` | Number | 전체 건수 | - |
| `hasNext` | Boolean | 다음 페이지 여부 | - |

`items[]`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `reportId` | Number | 신고 ID | `store_report.id` |
| `type` | String (Enum) | `CLOSED`, `INFO_EDIT` | `store_report.report_type` |
| `status` | String (Enum) | `PENDING`, `ACCEPTED`, `REJECTED` | `store_report.status` |
| `content` | String \| null | 신고 내용(최대 500자) | `store_report.content` |
| `store` | Object | 신고 대상 가게 | - |
| `store.storeId` | Number | 가게 ID | `store.id` |
| `store.name` | String | 가게명 | `store.name` |
| `store.status` | String (Enum) | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `store.roadAddress` | String \| null | 도로명 주소 | `store.road_address` |
| `reporter` | Object | 신고자 | - |
| `reporter.memberId` | Number | 회원 ID | `member.id` |
| `reporter.nickname` | String | 닉네임. 신고 후 탈퇴한 회원은 탈퇴 시 바뀐 익명 값(예: `탈퇴회원_17`)이 나온다 | `member.nickname` |
| `createdAt` | String (DateTime) | 신고 시각(+09:00) | `store_report.created_at` |
| `handledAt` | String (DateTime) \| null | 처리 시각. PENDING이면 null | `store_report.handled_at` |
| `handledBy` | Object \| null | 처리한 관리자 `{ memberId, nickname }`. PENDING이면 null | `store_report.handled_by` |

### 예시
처리 대기 목록

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "reportId": 301,
        "type": "CLOSED",
        "status": "PENDING",
        "content": "11월 말에 문 닫았어요. 간판도 내려갔습니다.",
        "store": {
          "storeId": 1024,
          "name": "을지면옥",
          "status": "OPEN",
          "roadAddress": "서울특별시 중구 충무로14길 2-1"
        },
        "reporter": {
          "memberId": 17,
          "nickname": "냉면러버"
        },
        "createdAt": "2026-12-09T21:14:03+09:00",
        "handledAt": null,
        "handledBy": null
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

처리 완료 건

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      {
        "reportId": 288,
        "type": "INFO_EDIT",
        "status": "ACCEPTED",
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
        "handledAt": "2026-12-02T10:30:00+09:00",
        "handledBy": {
          "memberId": 1,
          "nickname": "관리자"
        }
      }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 1,
    "hasNext": false
  }
}
```

결과 없음

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `type`·`status`가 허용 값이 아님, `storeId`·`page`·`size` 범위 밖
- `INVALID_SORT`: `createdAt` 이외의 정렬 필드

## 비고
- 기본 정렬이 오래된 순(`createdAt,asc`)인 것은 먼저 들어온 신고부터 처리하기 위해서다.
- `storeId`가 없는 가게여도 에러 없이 빈 목록을 돌려준다(필터 조건일 뿐이다).
- 신고 내용은 회원이 쓴 원문이므로 관리자 화면에서도 HTML로 해석하지 않고 텍스트로 표시한다.
