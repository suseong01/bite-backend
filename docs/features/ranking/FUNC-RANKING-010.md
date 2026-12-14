# FUNC-RANKING-010 현재 트렌드 Top10

| 항목 | 내용 |
| --- | --- |
| 도메인 | RANKING |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 홈 화면에서 선택 지역의 "요즘 뜨는 곳"을 보여 준다. 최근 7일 동안 새 리뷰가 많이 달린 가게 Top10과, 같은 기간 리뷰에 많이 등장한 메뉴·테마 키워드 칩(예: # 연말 모임, # 하이볼)을 함께 돌려준다. 순위 변동(▲·NEW)은 어제 트렌드와 비교한다. 계산은 랭킹 배치([FUNC-RANKING-002](FUNC-RANKING-002.md))가 하고 이 기능은 저장된 결과를 읽는다. |
| 연결 API | [API-RANKING-002](../../apis/ranking/API-RANKING-002.md) |

## 실행 조건
- 시작 조건: 홈(S01) 진입 또는 홈 지역 변경
- 업무 입력: `regionId`(기본 1 전국)
- 선행 조건: 없음. 배치 전이면 빈 결과
- 종료 조건: 기준일, 가게 Top10, 키워드 칩이 반환된다.

## 기본 처리 흐름
1. `regionId`가 `region`에 있는지 확인한다.
2. `ranking_type='TREND'`의 가장 최근 `ranking_date`를 기준일로 한다.
3. 기준일·지역·`category_id=0`의 TREND 행(최대 10개)을 순위순으로 읽는다. `review_count`를 `newReviewCount`로 쓴다.
4. 직전 기준일 TREND 행과 비교해 `rankChange`·`isNew`를 계산한다([FUNC-RANKING-003](FUNC-RANKING-003.md)과 같은 규칙).
5. 가게마다 storeCard를 채운다.
6. 같은 기준일·지역의 `trend_keyword`(최대 10개)를 순위순으로 읽어 `keywords`로 담는다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 없는 `regionId`, 숫자가 아님 | 400 응답 | `INVALID_INPUT` |
| 배치 전 | `rankingDate=null`, `items: []`, `keywords: []` | 없음 |
| 그 지역에 최근 7일 리뷰가 없음 | `items: []`, `keywords: []`. 화면은 트렌드 카드를 숨기거나 "아직 트렌드가 없어요" | 없음 |
| 리뷰 수 3 이상 키워드가 없음 | `keywords: []`, 가게 목록은 그대로 | 없음 |
| 기준일 이후 폐업 | 목록에 남고 `store.status=CLOSED`. 다음 배치에서 빠진다 | 없음 |

## 데이터 및 상태 처리
- 조회 전용.
- 읽기: `ranking`(TREND), `trend_keyword`, `store`, `store_score`, `region`
- 산정 기준(배치에서 적용): 집계 기간은 기준일 전 7일(KST 0시 기준), 반영 리뷰(`VISIBLE`, 작성자 `ACTIVE`), 영업 중(휴업 포함) 가게. 동률은 가중 평점 높은 순 → 가게 ID 내림차순. 키워드는 리뷰 수 3 이상, MENU(`review_menu`)와 THEME(`theme_store`) 합산 순위.

## 권한 및 UI 처리
- 전체 공개. 로그인 여부와 무관하다.
- 화면: 키워드 칩 줄(THEME 칩은 누르면 테마 가게 목록(S03 테마)으로 이동, MENU 칩은 그 메뉴로 검색(S02)), 그 아래 가게 Top10(순위, ▲·NEW, 가게 카드, "최근 7일 리뷰 n개").

## 연관 기능
- 선행: [FUNC-RANKING-002](FUNC-RANKING-002.md) 랭킹 산출
- 연계: 홈 실시간 리뷰 띠 [FUNC-REVIEW-008](../review/FUNC-REVIEW-008.md), [FUNC-RANKING-003](FUNC-RANKING-003.md) 랭킹 조회
- 결합 API: [API-RANKING-002](../../apis/ranking/API-RANKING-002.md) (`GET /api/rankings/trend`)
- 결합 계약: `keywords[].themeId`는 THEME일 때만 값이 있으며 테마 가게 목록 API의 `themeId`로 그대로 넘긴다.
- 다른 기능의 책임:
  - 트렌드·키워드 계산과 저장은 [FUNC-RANKING-002](FUNC-RANKING-002.md)의 책임이다.
  - 테마 목록·테마 가게 조회는 STORE 도메인의 책임이다.

## 수용 기준
- AC-RANKING-010-01: 선택 지역에서 최근 7일 새 리뷰 수가 많은 순으로 최대 10개 가게가 반환된다.
- AC-RANKING-010-02: 어제 트렌드에 없던 가게는 `isNew=true`, 있던 가게는 순위 차이가 `rankChange`로 나온다.
- AC-RANKING-010-03: 새 리뷰 수가 같으면 가중 평점이 높은 가게가 앞선다.
- AC-RANKING-010-04: 키워드 칩은 리뷰 수 3 이상만 나오고, THEME 칩에는 `themeId`가 있다.
- AC-RANKING-010-05: 리뷰가 없는 지역·배치 전에는 빈 목록으로 성공 응답한다.

## 제외 범위
- 기간 선택(7일 고정)
- 카테고리별 트렌드
- 키워드 클릭 통계

## 비고
- 인기 키워드는 카테고리가 아니라 리뷰의 메뉴 언급과 테마 소속으로 만든다(ERD 12/06 결정, 와이어프레임 칩 "# 연말 모임, # 하이볼").
- 순위 변동은 직전 7일 기간이 아니라 직전 기준일(어제) 트렌드와 비교한다.
- 조회수·저장 수는 쓰지 않는다.
- 트렌드는 랭킹 후보 기준(리뷰 10개)을 적용하지 않는다.
