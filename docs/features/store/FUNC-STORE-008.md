# FUNC-STORE-008 가게 상세 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 가게 하나의 기본 정보(이름, 카테고리, 주소, 전화, 카카오 장소 링크, 영업 상태), 평점 요약(가중 평점, 리뷰·리뷰어 수, 계산 시각), 대표 리뷰 사진, 배지, 로그인 회원의 찜·리뷰 상태를 한 번에 보여 준다. 로그인 회원이 보면 최근 본 가게로 기록한다. |
| 연결 API | [API-STORE-005](../../apis/store/API-STORE-005.md) |

## 실행 조건
- 시작 조건: 목록·지도·검색·랭킹·피드 등에서 가게를 눌러 상세(S04)를 열 때
- 업무 입력: 가게 ID, Access Token(선택)
- 선행 조건: 없음
- 종료 조건: 상세 정보를 돌려주거나 `STORE_NOT_FOUND`를 돌려준다.

## 기본 처리 흐름
1. 가게 ID로 `store`와 카테고리·지역을 조회한다.
2. `store_score`에서 평점 요약을 가져온다. 행이 없으면 평점 `null`, 개수 0으로 채운다.
3. 공개 리뷰(작성자 `ACTIVE`)의 사진을 최신 리뷰순으로 최대 10장 가져온다.
4. 배지(최신 `REALTIME` 랭킹 최고 순위, BITE 100 이력, 외부 수상)를 만든다.
5. 로그인 회원이면 `wish`, `review`로 `my`를 채우고, `recent_view`를 넣거나 갱신한 뒤 20개 초과분을 지운다.
6. 카카오 매칭이 `PENDING`이면 매칭한다([FUNC-STORE-012](FUNC-STORE-012.md)).
7. 응답한다. 리뷰 목록은 화면이 REVIEW 도메인 API로 따로 부른다.

## 대체 및 예외 흐름
- 없는 가게: `STORE_NOT_FOUND`. 화면은 "가게를 찾을 수 없어요" 후 이전 화면으로 돌아간다.
- 폐업 가게: 정상 응답(`status=CLOSED`, `closedAt`). 화면은 폐업 안내를 띄우고 리뷰 작성·찜 버튼을 숨긴다.
- 휴업 가게: 정상 응답(`status=SUSPENDED`, `closedAt=null`). 화면은 "휴업 중"을 표시하고 리뷰 작성·찜 버튼은 그대로 둔다.
- 좌표 없음: `lat`, `lng`가 `null`. 화면은 지도 대신 주소만 보여 준다.
- 카카오 미매칭: `kakaoPlaceUrl=null`. 화면은 "카카오맵에서 보기" 버튼을 숨긴다.
- 최근 본 가게 기록 실패: 상세 응답은 그대로 성공한다.

## 데이터 및 상태 처리
- 조회: `store`, `category`, `region`, `store_score`, `review_photo`, `review`, `ranking`, `bite100_award`, `store_award`, `wish`
- 저장: 로그인 시 `recent_view`(UNIQUE 회원+가게, `viewed_at` 갱신)
- 점수 표시 자릿수: 가중 평점 소수 셋째 자리, 좌표 소수 7자리.

## 권한 및 UI 처리
- 비회원도 본다. `my=null`이면 찜·리뷰 버튼을 누를 때 로그인으로 보낸다.
- `my.reviewed=true`면 "리뷰 쓰기" 대신 "내 리뷰 보기"를 보여 준다.
- 평점 옆에 "12월 10일 04:12 기준"처럼 `calculatedAt`을 보여 준다.

## 연관 기능
- 선행: [FUNC-STORE-004](FUNC-STORE-004.md) 가게 목록 조회, [FUNC-STORE-006](FUNC-STORE-006.md) 지도 범위 조회, [FUNC-STORE-007](FUNC-STORE-007.md) 내 주변 조회
- 연계: [FUNC-STORE-017](FUNC-STORE-017.md) 가게 사진 목록 조회, [FUNC-STORE-013](FUNC-STORE-013.md) 폐업 신고, [FUNC-STORE-016](FUNC-STORE-016.md) 최근 검색어·최근 본 가게
- 다른 기능의 책임:
  - 리뷰 목록·작성: REVIEW 도메인
  - 찜 저장·해제: MYP 도메인
  - 평점 계산: [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md)

## 수용 기준
- AC-STORE-008-01: 영업 중 가게의 기본 정보, 평점 요약, 사진 최대 10장, 배지가 한 번에 온다.
- AC-STORE-008-02: 없는 가게는 `STORE_NOT_FOUND`를 받는다.
- AC-STORE-008-03: 폐업 가게도 조회되며 `status=CLOSED`, `closedAt`이 온다.
- AC-STORE-008-04: 리뷰가 없는 가게는 평점 `null`, 리뷰 수 0이다.
- AC-STORE-008-05: 로그인 회원이 보면 최근 본 가게 맨 앞에 오고, 같은 가게를 다시 봐도 한 줄만 남는다.
- AC-STORE-008-06: 숨김 리뷰와 탈퇴 회원 리뷰의 사진은 나오지 않는다.

## 제외 범위
- 메뉴·가격 정보, 영업시간, 예약·주문 연동

## 비고
- 가게 사진은 리뷰 사진만 쓴다.
- 메뉴(`store_menu`)는 확장 기능이라 보여 주지 않는다.
- 외부 API는 요청 중에 부르지 않는다. 예외: 카카오 매칭이 `PENDING`인 가게는 조회 중에 카카오 키워드 검색을 부른다([FUNC-STORE-012](FUNC-STORE-012.md)).
- 영업시간 정보 제공 여부(공공데이터에 없음) 확정 필요
