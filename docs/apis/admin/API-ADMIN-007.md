# API-ADMIN-007 가게 수상 태그를 등록하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/admin/stores/{storeId}/awards` |
| Method | POST |
| 도메인 | ADMIN |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-STORE-015](../../features/store/FUNC-STORE-015.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 관리자가 가게에 외부 수상 이력(미쉐린, 블루리본)을 등록한다. 등록한 이력은 storeCard·상세의 `badges.awards`와 목록의 수상 필터에 쓰인다 |
| 쓰는 곳 | 관리자 가게 관리 화면(S12) "수상 추가" |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | `ADMIN` 권한 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `storeId` | Path | Number | O | 1 이상 정수 | 가게 ID |

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `awardType` | String (Enum) | O | `MICHELIN`, `BLUE_RIBBON` | 수상 종류 |
| `grade` | String | O | `MICHELIN`: `1`, `2`, `3`(스타), `BIB`(빕 구르망), `SELECTED`. `BLUE_RIBBON`: `1`, `2`, `3`(리본 수) | 등급 |
| `awardYear` | Number | O | 2000 이상, 올해+1 이하 | 수상(가이드 발행) 연도 |

예시

```json
{
  "awardType": "BLUE_RIBBON",
  "grade": "2",
  "awardYear": 2026
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `awardId` | Number | O | 수상 이력 ID(삭제에 사용) | `store_award.id` |
| `storeId` | Number | O | 가게 ID | `store_award.store_id` |
| `awardType` | String (Enum) | O | `MICHELIN`, `BLUE_RIBBON` | `store_award.award_type` |
| `grade` | String | O | 등급 | `store_award.grade` |
| `awardYear` | Number | O | 연도 | `store_award.award_year` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "awardId": 5,
    "storeId": 512,
    "awardType": "BLUE_RIBBON",
    "grade": "2",
    "awardYear": 2026
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 값 누락, 허용하지 않는 `awardType`·`grade` 조합, 연도 범위 오류
- `STORE_NOT_FOUND`: 없는 가게
- `AWARD_ALREADY_EXISTS`: 같은 가게·종류·연도의 이력이 이미 있음

## 비고
- 중복 기준은 UNIQUE(`store_id`, `award_type`, `award_year`)다. 등급을 바꾸려면 삭제 후 다시 등록한다.
- 폐업 가게에도 이력을 남길 수 있다(과거 수상 기록 보존).
- BITE 자체 선정인 BITE 100(`bite100_award`)과는 다른 테이블이다.
- 화면 반영은 즉시다(배치 대기 없음).
