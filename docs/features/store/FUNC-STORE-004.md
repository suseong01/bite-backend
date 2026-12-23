# FUNC-STORE-004 가게 목록 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 영업 중(휴업 포함)인 가게를 지역·기본/특화 카테고리·가중 평점 범위·최소 리뷰 수·외부 수상·가게 이름으로 거르고, 가중 평점·리뷰 수·등록일로 정렬해 가게 카드(storeCard) 목록을 페이지 단위로 보여 준다. 검색 결과 화면도 이 기능을 쓴다. |
| 연결 API | [API-STORE-001](../../apis/store/API-STORE-001.md) |

## 실행 조건
- 시작 조건: 탐색 화면(S03) 진입·필터 변경·스크롤, 검색(S02)에서 엔터, 홈(S01) 카테고리 아이콘 선택
- 업무 입력: 필터(`regionId`, `categoryId`, `specialtyId`, `ratingMin`, `ratingMax`, `minReviews`, `award`, `keyword`), 정렬(`sort`), 페이지(`page`, `size`)
- 선행 조건: 없음
- 종료 조건: 조건에 맞는 가게 카드 목록과 전체 개수를 돌려준다.

## 기본 처리 흐름
1. 입력값을 검증한다(범위, 정렬 허용 목록, 지역·카테고리 존재, 기본·특화가 [FUNC-COMMON-002](../common/FUNC-COMMON-002.md) 허용표의 조합인지).
2. `store.status IN ('OPEN','SUSPENDED')` 조건을 항상 붙인다(휴업 가게는 포함, 폐업 가게는 제외).
3. 지역이 시도면 그 아래 시군구를 모두 포함해 거른다.
4. 평점·리뷰 수 필터는 `store_score` 값으로 거른다.
5. 정렬한다. 기본 `weightedScore,desc`, 평점 `null`은 맨 뒤, 같으면 `storeId` 내림차순.
6. 페이지를 잘라 storeCard로 만든다(배지: 최신 `REALTIME` 랭킹, BITE 100, 외부 수상). 리뷰 사진이 없는 가게의 대표 사진은 [FUNC-STORE-008](FUNC-STORE-008.md)의 "가게 카드의 대표사진"을 따른다.
7. 로그인 회원이 `keyword`로 첫 페이지를 조회하면 최근 검색어를 저장한다.

## 대체 및 예외 흐름
- 입력 오류: `INVALID_INPUT`, 정렬 오류는 `INVALID_SORT`.
- 결과 없음: 빈 목록. 화면은 "조건에 맞는 가게가 없어요"와 필터 초기화 버튼을 보여 준다.
- 검색어 저장 실패: 목록 응답은 그대로 성공한다.
- 리뷰가 없는 가게: 평점 `null`, 리뷰 0으로 노출되며 평점 필터를 주면 빠진다.

## 데이터 및 상태 처리
- 조회: `store`, `category`, `region`, `store_score`, `review_photo`(대표 사진), `store.image_url`(리뷰 사진이 없는 가게), `ranking`, `bite100_award`, `store_award`
- 저장: 조건부 `search_history`
- 정렬 값은 허용 목록으로만 SQL 컬럼에 매핑한다.

## 권한 및 UI 처리
- 비회원도 같은 목록을 본다.
- 무한 스크롤로 `hasNext`가 `true`인 동안 다음 페이지를 부른다.
- 필터 상태는 URL 쿼리에 남겨 뒤로 가기·공유 시 유지한다.

## 연관 기능
- 선행: [FUNC-STORE-001](FUNC-STORE-001.md) 가게 데이터 동기화(일 1회 배치), [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md)
- 연계: [FUNC-STORE-005](FUNC-STORE-005.md) 검색어 미리보기, [FUNC-STORE-016](FUNC-STORE-016.md) 최근 검색어·최근 본 가게
- 후행: [FUNC-STORE-008](FUNC-STORE-008.md) 가게 상세 조회
- 결합 API: 필터 선택지 [API-COMMON-001](../../apis/common/API-COMMON-001.md), [API-COMMON-002](../../apis/common/API-COMMON-002.md)
- 다른 기능의 책임:
  - 수상 필터의 수상 데이터: [FUNC-STORE-015](FUNC-STORE-015.md)
  - 랭킹 배지 값: [FUNC-RANKING-004](../ranking/FUNC-RANKING-004.md)

## 수용 기준
- AC-STORE-004-01: 지역을 서울특별시로 고르면 서울 모든 구의 영업 중(휴업 포함) 가게가 나온다.
- AC-STORE-004-02: 폐업 가게는 어떤 조건에서도 나오지 않는다.
- AC-STORE-004-03: `ratingMin=4.0`이면 가중 평점 4.0 미만과 평점 없는 가게가 빠진다.
- AC-STORE-004-04: 허용하지 않는 정렬은 `INVALID_SORT`, `size=51`은 `INVALID_INPUT`을 받는다.
- AC-STORE-004-05: 로그인 회원이 키워드로 검색하면 최근 검색어에 한 번만 저장된다(다음 페이지 조회로 중복 저장되지 않음).
- AC-STORE-004-06: 결과가 없으면 빈 목록과 `totalCount=0`을 받는다.
- AC-STORE-004-07: 특화만 지정하면 기본 카테고리와 관계없이 그 특화 가게가 모두 나오고, 기본과 특화를 함께 지정하면 그 기본 가게만 나온다.

## 제외 범위
- 메뉴·주소·태그 검색, 형태소 검색, 오타 보정, 개인화 추천 정렬

## 비고
- 평점은 `store_score` 값을 쓴다. 반영 리뷰 5건 미만 가게는 리뷰를 쓰면 바로, 5건 이상 가게는 다음 새벽 배치에서 반영된다.
- 폐업 가게는 항상 뺀다.
- 키워드 검색은 가게 이름 부분 일치만 한다(메뉴·주소 검색 없음).
- 가게 수가 많아질 때 이름 검색 성능(FULLTEXT 인덱스 도입) 기준 확정 필요
