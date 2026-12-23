# API-AWARD-001 BITE 100 선정 연도 목록을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/bite100/years` |
| Method | GET |
| 도메인 | AWARD |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AWARD-002](../../features/award/FUNC-AWARD-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | BITE 100 선정 결과가 있는 연도 목록을 최신순으로 돌려준다. 화면은 첫 번째 연도를 기본 탭으로 연다 |
| 쓰는 곳 | BITE 100 화면(S06) 연도 탭, 홈(S01) BITE 100 카드의 기본 연도 |

## Headers
없음 (인증 불필요)

## Request
### Path / Query Parameter
없음

예시

```javascript
GET /api/bite100/years
```

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array\<Number> | 선정 연도(4자리), 최신순. 선정 이력이 없으면 `[]` | `bite100_award.award_year` (DISTINCT) |

### 예시
선정 이력이 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [2026, 2025]
  }
}
```

첫 선정 전

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": []
  }
}
```

## 에러 응답
- 이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 쿼리: `SELECT DISTINCT award_year FROM bite100_award ORDER BY award_year DESC`.
- 선정은 매년 정해진 날 스케줄러가 자동으로 하고, 관리자도 배치 수동 실행 API(`jobName=BITE100`)로 실행할 수 있다([FUNC-AWARD-001](../../features/award/FUNC-AWARD-001.md)). 연도당 1회이며 결과는 1년 동안 바뀌지 않는다. 그래서 이 목록은 선정 직후에만 바뀐다.
- 선정 작업이 진행 중인 연도는 트랜잭션이 끝나기 전까지 보이지 않는다(한 번에 커밋).
