# API-MYP-012 MY 평균 평점과 별점 분포를 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/rating-stats` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-011](../../features/myp/FUNC-MYP-011.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 조회 시점에 계산한 내 평균 평점·별점 분포와 매일 새벽 배치가 계산한 BITE 평균(전체 공개 리뷰 단순 평균), 그 차이를 내려준다 |
| 쓰는 곳 | S09 MY > 평균 평점 카드 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | Bearer {accessToken} | O | 로그인 회원만 호출 |

## Request
파라미터와 Body 없음.

```javascript
GET /api/me/rating-stats
```

## Response
### 응답 필드
성공 200

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| myAvg | Number \| null | 내 평균 평점(소수 2자리 반올림). 공개된 내 리뷰가 없으면 null | review.rating 집계 |
| biteAvg | Number \| null | 전체 VISIBLE 리뷰(작성자 ACTIVE) 단순 평균(소수 2자리). 매일 새벽 배치 기준. 리뷰가 하나도 없으면 null | review.rating 집계 |
| diff | Number \| null | myAvg − biteAvg(소수 2자리). 둘 중 하나가 null이면 null. 안내 문장은 프론트가 만든다 | - |
| reviewCount | Integer | 집계에 쓰인 내 리뷰 수. 없으면 0 | review 집계 |
| distribution | Array | 항상 8개 구간, from 오름차순 | review.rating 집계 |
| distribution[].from | Number | 구간 시작(포함) | - |
| distribution[].to | Number | 구간 끝(포함). 표시용 값 | - |
| distribution[].count | Integer | 구간에 속한 내 리뷰 수 | - |
| calculatedAt | String \| null | 내 통계를 계산한 시각(조회 시각) ISO-8601 +09:00. 리뷰가 없으면 null | - |

구간: 1.0–1.4, 1.5–1.9, 2.0–2.4, 2.5–2.9, 3.0–3.4, 3.5–3.9, 4.0–4.4, 4.5–5.0. 별점은 0.1 단위이며 5.0은 마지막 구간에 들어간다.

### 예시
통계가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "myAvg": 3.54,
    "biteAvg": 3.84,
    "diff": -0.30,
    "reviewCount": 21,
    "distribution": [
      { "from": 1.0, "to": 1.4, "count": 0 },
      { "from": 1.5, "to": 1.9, "count": 1 },
      { "from": 2.0, "to": 2.4, "count": 1 },
      { "from": 2.5, "to": 2.9, "count": 2 },
      { "from": 3.0, "to": 3.4, "count": 4 },
      { "from": 3.5, "to": 3.9, "count": 6 },
      { "from": 4.0, "to": 4.4, "count": 5 },
      { "from": 4.5, "to": 5.0, "count": 2 }
    ],
    "calculatedAt": "2026-12-10T04:00:00+09:00"
  }
}
```

리뷰가 없을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "myAvg": null,
    "biteAvg": 3.84,
    "diff": null,
    "reviewCount": 0,
    "distribution": [
      { "from": 1.0, "to": 1.4, "count": 0 },
      { "from": 1.5, "to": 1.9, "count": 0 },
      { "from": 2.0, "to": 2.4, "count": 0 },
      { "from": 2.5, "to": 2.9, "count": 0 },
      { "from": 3.0, "to": 3.4, "count": 0 },
      { "from": 3.5, "to": 3.9, "count": 0 },
      { "from": 4.0, "to": 4.4, "count": 0 },
      { "from": 4.5, "to": 5.0, "count": 0 }
    ],
    "calculatedAt": null
  }
}
```

## 에러 응답
이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 내 통계는 조회할 때 review에서 바로 계산하므로 방금 쓴 리뷰도 반영된다. 숨김 리뷰는 뺀다. 화면은 calculatedAt으로 기준 시각을 보여 준다.
- biteAvg는 리뷰어 가중치 배치가 끝날 때 함께 계산해 서버 캐시에 두고 다음 배치까지 쓴다. 가중치를 적용하지 않은 단순 평균이다.
- 막대를 누르면 REVIEW 도메인의 내 리뷰 목록 [API-REVIEW-009](../review/API-REVIEW-009.md)에 `ratingMin`·`ratingMax`(예: 3.5·3.9)를 넘겨 그 구간의 내 리뷰를 조회한다.
