# FUNC-RANKING-008 단순 평균·별점 분포 계산 (폐기)

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System |
| 기능 목적 | 폐기된 기능이다. 가게의 단순 평균(`raw_avg`)과 가게 별점 분포(`rating_dist`)는 제공하지 않는다. 단순 평균은 사용자가 자신이 준 별점을 보는 MY 화면에서만 쓴다. |

## 폐기 사유와 대체
- 가게 평점은 가중 평점(`store_score.weighted_score`) 하나만 제공한다. 가게 목록·상세 응답에 `rawAvg`, `ratingDist`는 없다.
- 반영 리뷰 5건 미만 가게는 가중하지 않은 별점 평균이 `weighted_score`가 된다. 규칙은 [FUNC-RANKING-007](FUNC-RANKING-007.md)이 정한다.
- 반영 리뷰를 세는 규칙(숨김·탈퇴 제외)도 [FUNC-RANKING-007](FUNC-RANKING-007.md)의 책임이다.
- 내 평균과 내 별점 분포(MY 화면)는 `reviewer_stat`에 저장하며 [FUNC-RANKING-006](FUNC-RANKING-006.md)이 계산하고 [FUNC-MYP-011](../myp/FUNC-MYP-011.md)이 보여 준다.

## 비고
- 다른 문서의 링크와 번호 체계를 유지하려고 파일은 남긴다. 구현 대상이 아니다.
