# API-MYP-011 내 리뷰 지도의 평균 별점 요약을 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me/review-map/summary` |
| Method | GET |
| 도메인 | MYP |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-MYP-008](../../features/myp/FUNC-MYP-008.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 리뷰 지도에 걸린 필터(연도·카테고리·지역)에 맞춰 내 평균 별점과 리뷰 수를 다시 계산해 내려준다 |
| 쓰는 곳 | S13 내 리뷰 지도 상단 요약 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | Bearer {accessToken} | O | 로그인 회원만 호출 |

## Request
### Path / Query Parameter
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| year | Integer | X | 2000 이상, 올해 이하 | 리뷰 작성 연도(KST) |
| categoryId | Long | X | BASE 카테고리 id | 가게 기본 카테고리 |
| regionId | Long | X | SIDO 또는 SIGUNGU id | 지역(하위 지역 포함). 없으면 전체 |

예시

```javascript
GET /api/me/review-map/summary?year=2026&regionId=12
```

## Response
### 응답 필드
성공 200

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| avgRating | Number \| null | 조건에 맞는 내 리뷰 평점 평균(소수 2자리, 반올림). 리뷰가 없으면 null | review.rating |
| reviewCount | Integer | 조건에 맞는 내 리뷰 수 | review |

### 예시
리뷰가 있을 때

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "avgRating": 3.54,
    "reviewCount": 21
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
    "avgRating": null,
    "reviewCount": 0
  }
}
```

## 에러 응답
- INVALID_INPUT: year 범위 오류, 숫자가 아닌 값, categoryId가 없거나 BASE 카테고리가 아님, regionId가 없거나 COUNTRY 레벨

## 비고
- 대상과 필터 해석은 [API-MYP-010](API-MYP-010.md)·[API-MYP-009](API-MYP-009.md)와 같다(본인 VISIBLE 리뷰, 폐업 가게 포함, 좌표 없는 가게 제외). 그래야 지도 위 핀 수와 요약 수가 일치한다.
- 요청 시점에 실시간 계산한다. 가중 평점(store_score)과 무관하다.
- 필터 없는 전체 평균과 별점 분포는 [API-MYP-012](API-MYP-012.md)를 쓴다. 이 API는 좌표 없는 가게를 제외하므로 두 값이 다를 수 있다.
