# FUNC-MYP-003 저장 목록

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 조회 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 내가 저장한 가고 싶은 곳을 가게 카드(storeCard)와 이유 메모, 저장 시각과 함께 페이지 단위로 보여 준다. 기본 카테고리로 거르고 저장일 또는 가중 평점순으로 정렬한다. 폐업 가게도 기록으로 남겨 폐업 표시와 함께 보여 준다. 북마크한 리뷰는 [FUNC-MYP-005](FUNC-MYP-005.md), 내가 쓴 리뷰는 REVIEW 도메인이 따로 맡는다. |
| 연결 API | [API-MYP-002](../../apis/myp/API-MYP-002.md) |

## 실행 조건
- 시작 조건: 회원이 MY(S09)의 "가고 싶은 곳" 탭을 열거나 필터·정렬·페이지를 바꾼다.
- 업무 입력: categoryId(선택, BASE), sort(createdAt 또는 weightedScore, 기본 createdAt,desc), page(기본 0), size(1~50, 기본 20)
- 선행 조건: 로그인 상태
- 종료 조건: 공통 페이지 응답(items, page, size, totalCount, hasNext)을 반환한다.

## 기본 처리 흐름
1. 인증된 회원 ID를 받는다. 다른 회원 ID를 받는 경로는 없다.
2. categoryId가 BASE 카테고리인지, sort가 허용 목록인지, page·size 범위를 검증한다.
3. wish ⋈ store ⋈ category ⋈ region ⋈ store_score(LEFT)를 조회한다. 조건은 wish.member_id = 로그인 회원, categoryId가 있으면 store.category_id = categoryId.
4. 정렬: createdAt은 wish.created_at, weightedScore는 store_score.weighted_score(null은 맨 뒤). 같으면 wishId 내림차순.
5. 각 행을 storeCard(badges 포함)로 만들고 wishId, reason, wishedAt을 붙인다.
6. totalCount와 hasNext를 계산해 반환한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 저장한 가게가 없음 | items:[], totalCount:0 | - |
| 페이지가 범위를 넘음 | items:[], hasNext:false | - |
| categoryId가 없거나 BASE가 아님, page·size 범위 오류 | 조회하지 않음 | INVALID_INPUT |
| 허용하지 않는 sort | 조회하지 않음 | INVALID_SORT |
| 폐업 가게 | 목록에 남기고 status=CLOSED | - |
| 리뷰 없는 가게 | weightedScore null, reviewCount 0 | - |

## 데이터 및 상태 처리
- 조회: wish, store, category(BASE·SPECIALTY 이름), region, store_score, ranking·bite100_award·store_award(badges), review_photo(thumbnailUrl)
- 상태 변경 없음.
- 점수는 배치가 갱신한 store_score 값을 그대로 쓰므로 실시간 리뷰가 바로 반영되지 않을 수 있다.

## 권한 및 UI 처리
- 본인만 조회한다. 타인의 저장 목록 조회 API는 없다.
- 폐업 가게 카드는 흐리게 표시하고 "폐업" 배지를 붙인다. 카드를 누르면 가게 상세로 이동한다.
- 메모는 카드 아래 한 줄로 보여 주고, 누르면 메모 편집([FUNC-MYP-002](FUNC-MYP-002.md))을 연다.
- 지도 보기 전환은 [FUNC-MYP-004](FUNC-MYP-004.md)가 맡는다.

## 연관 기능
- 선행: [FUNC-MYP-001](FUNC-MYP-001.md) 가게 저장
- 후행: [FUNC-MYP-002](FUNC-MYP-002.md) 저장 해제·메모 수정, 가게 상세 이동
- 결합 API: [API-MYP-002](../../apis/myp/API-MYP-002.md) (GET /api/me/wishes). items[] = storeCard + {wishId, reason, wishedAt}
- 다른 기능의 책임:
  - weightedScore·reviewCount 계산은 RANKING 도메인 배치(store_score)가 맡는다.
  - badges 구성 규칙은 공통 문서 storeCard 정의를 따른다.

## 수용 기준
- AC-MYP-003-01: 로그인 회원 본인의 저장 가게만 나온다.
- AC-MYP-003-02: 폐업 가게는 status=CLOSED로 목록에 남는다.
- AC-MYP-003-03: categoryId로 거르면 해당 기본 카테고리 가게만 나온다.
- AC-MYP-003-04: sort=weightedScore,desc에서 리뷰 없는 가게는 맨 뒤, 같은 점수는 wishId 내림차순이다.
- AC-MYP-003-05: 허용하지 않는 sort는 INVALID_SORT, 잘못된 categoryId·size는 INVALID_INPUT이다.
- AC-MYP-003-06: 저장이 없으면 items:[]와 totalCount:0을 반환한다.

## 제외 범위
- 타인의 저장 목록
- 지역·특화 카테고리 필터, 키워드 검색
- 간 곳·안 간 곳 필터

## 비고
- 폐업 가게도 저장 기록으로 남겨 보여 준다(사용자가 직접 정리).
- 평점 정렬에서 리뷰 없는 가게(null)는 정렬 방향과 관계없이 맨 뒤에 둔다.
- 카드 형식은 storeCard를 그대로 써서 다른 목록과 UI 컴포넌트를 공유한다.
- 지역 필터 추가 여부는 화면 확정 후 판단한다.
