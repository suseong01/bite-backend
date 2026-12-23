# FUNC-STORE-008 가게 상세 조회

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 가게 하나의 기본 정보(이름, 카테고리, 주소, 전화, 카카오 장소 링크, 영업 상태), 평점 요약(가중 평점, 리뷰·리뷰어 수, 계산 시각), 대표 리뷰 사진, 가게 대표사진, 배지, 로그인 회원의 찜·리뷰 상태를 한 번에 보여 준다. 로그인 회원이 보면 최근 본 가게로 기록한다. |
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
7. 가게 대표사진(`imageUrl`)을 정한다. 3의 사진이 있으면 첫 장, 없으면 `store.image_url`을 쓴다.
8. 둘 다 없고 `image_checked_at`이 `NULL`이며 폐업이 아니고 좌표가 있으면 TourAPI에서 찾아 저장한다(아래 "대표사진 조회").
9. 응답한다. 리뷰 목록은 화면이 REVIEW 도메인 API로 따로 부른다.

## 대표사진 조회(한국관광공사 TourAPI)
- 국문 관광정보 서비스의 위치기반 조회(`locationBasedList2`)로 가게 좌표 반경 50m의 음식점(`contentTypeId=39`)을 가져온다.
- 이름은 [FUNC-STORE-012](FUNC-STORE-012.md)의 이름 정규화를 거쳐 비교한다. 같은 이름이 있으면 그중에서, 없으면 포함 관계(짧은 쪽 2글자 이상)인 곳에서 가장 가까운 사진을 쓴다.
- 사진 주소는 https로 바꿔 `image_url`에 저장한다.
- 정상 응답이면 맞는 곳이나 사진이 없어도 `image_checked_at`을 남기고 다시 호출하지 않는다.
- 호출 실패(타임아웃, 한도 초과, 오류 응답)나 인증키(`TOUR_API_SERVICE_KEY`) 없음이면 아무것도 저장하지 않고, 다음 조회에서 다시 시도한다.

## 가게 카드의 대표사진
- 가게 카드(목록, 내 주변, 최근 본 가게, 저장 목록, 랭킹, BITE 100)도 리뷰 사진이 없으면 TourAPI 사진을 쓴다(`thumbnailSource=TOUR_API`).
- 아직 조회하지 않은 가게는 동시에(최대 10개) 조회하고, 응답은 최대 2초까지 기다린다. 늦은 가게는 `null`로 보내고 조회는 마저 끝내 저장한다.
- 같은 가게를 여러 요청이 동시에 보면 한 번만 호출한다.
- 카드가 쓰는 호출은 하루 700건까지다(`card-daily-limit`, 서버 메모리에서 세므로 재시작하면 초기화). 나머지는 상세 조회 몫이다.
- 저장 리스트 안의 가게 목록([API-MYP-015](../../apis/myp/API-MYP-015.md))은 저장된 사진만 쓰고 새로 조회하지 않는다.

## 대체 및 예외 흐름
- 없는 가게: `STORE_NOT_FOUND`. 화면은 "가게를 찾을 수 없어요" 후 이전 화면으로 돌아간다.
- 폐업 가게: 정상 응답(`status=CLOSED`, `closedAt`). 화면은 폐업 안내를 띄우고 리뷰 작성·찜 버튼을 숨긴다.
- 휴업 가게: 정상 응답(`status=SUSPENDED`, `closedAt=null`). 화면은 "휴업 중"을 표시하고 리뷰 작성·찜 버튼은 그대로 둔다.
- 좌표 없음: `lat`, `lng`가 `null`. 화면은 지도 대신 주소만 보여 준다.
- 카카오 미매칭: `kakaoPlaceUrl=null`. 화면은 "카카오맵에서 보기" 버튼을 숨긴다.
- 최근 본 가게 기록 실패: 상세 응답은 그대로 성공한다.
- 대표사진 없음·조회 실패: `imageUrl=null`, `imageSource=null`로 정상 응답한다. 화면은 기본 이미지를 보여 준다.

## 데이터 및 상태 처리
- 조회: `store`, `category`, `region`, `store_score`, `review_photo`, `review`, `ranking`, `bite100_award`, `store_award`, `wish`
- 저장: 로그인 시 `recent_view`(UNIQUE 회원+가게, `viewed_at` 갱신), 대표사진을 처음 조회하면 `store.image_url`·`image_checked_at`
- 점수 표시 자릿수: 가중 평점 소수 셋째 자리, 좌표 소수 7자리.

## 권한 및 UI 처리
- 비회원도 본다. `my=null`이면 찜·리뷰 버튼을 누를 때 로그인으로 보낸다.
- `my.reviewed=true`면 "리뷰 쓰기" 대신 "내 리뷰 보기"를 보여 준다.
- 평점 옆에 "12월 10일 04:12 기준"처럼 `calculatedAt`을 보여 준다.
- `imageSource=TOUR_API`이면 사진에 "사진 출처: 한국관광공사"를 표기한다.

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
- AC-STORE-008-07: 리뷰 사진이 있으면 그 첫 장이 `imageUrl`이고, 없으면 TourAPI 대표사진이 `imageUrl`이다.
- AC-STORE-008-08: 대표사진을 찾지 못했거나 조회에 실패해도 에러 없이 `imageUrl=null`이다.
- AC-STORE-008-09: 정상 조회한 가게는 TourAPI를 다시 호출하지 않는다.

## 제외 범위
- 메뉴·가격 정보, 영업시간, 예약·주문 연동

## 비고
- `photos[]`는 리뷰 사진만 담는다. TourAPI 사진은 `imageUrl`로만 내려간다. 지도 핀과 저장 리스트 폴더 표지에는 TourAPI 사진을 쓰지 않는다.
- 메뉴(`store_menu`)는 확장 기능이라 보여 주지 않는다.
- 외부 API는 요청 중에 부르지 않는다. 예외: 카카오 매칭이 `PENDING`인 가게는 조회 중에 카카오 키워드 검색을 부른다([FUNC-STORE-012](FUNC-STORE-012.md)). 대표사진을 아직 조회하지 않은 가게는 TourAPI를 부른다(연결 1초, 응답 2초 제한).
- 영업시간 정보 제공 여부(공공데이터에 없음) 확정 필요
