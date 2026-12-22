# FUNC-COMMON-004 동네 이름 표시

| 항목 | 내용 |
| --- | --- |
| 도메인 | COMMON |
| 기능 유형 | 조회 |
| 실행 주체 | System |
| 기능 목적 | "마포구", "부산광역시"처럼 넓은 지역 이름 대신 "합정", "홍대", "부산 전포"처럼 동네 이름을 보여 줘 가게 위치를 바로 알 수 있게 한다. 동네 이름은 저장하지 않고 응답을 만들 때 가게 주소에서 계산한다. |
| 연결 API | [API-STORE-001](../../apis/store/API-STORE-001.md), [API-STORE-002](../../apis/store/API-STORE-002.md), [API-STORE-004](../../apis/store/API-STORE-004.md), [API-STORE-005](../../apis/store/API-STORE-005.md), [API-STORE-009](../../apis/store/API-STORE-009.md), [API-STORE-013](../../apis/store/API-STORE-013.md), [API-RANKING-001](../../apis/ranking/API-RANKING-001.md), [API-RANKING-002](../../apis/ranking/API-RANKING-002.md), [API-AWARD-003](../../apis/award/API-AWARD-003.md), [API-MYP-002](../../apis/myp/API-MYP-002.md), [API-MYP-015](../../apis/myp/API-MYP-015.md) |

## 실행 조건
- 시작 조건: 가게 카드(`storeCard`), 검색어 미리보기, 가게 상세, 저장 목록 응답을 만들 때
- 업무 입력: 지번 주소, 도로명 주소
- 선행 조건: 없음
- 종료 조건: 응답의 `areaName`에 동네 이름 또는 `null`을 담는다.

## 기본 처리 흐름
1. 지번 주소에서 동·읍·면·가 이름을 찾는다.
2. 없으면 도로명 주소 괄호 안의 동 이름을 찾는다.
3. 별칭 표에 있으면 별칭을 쓴다.

   | 지역 | 동 이름 | 표시 이름 |
   | --- | --- | --- |
   | 서울특별시 마포구 | 서교동, 동교동 | 홍대 |
   | 부산광역시 부산진구 | 부전동 | 서면 |

4. 별칭이 없으면 이름을 다듬는다. 뒤의 `N가`를 떼고, `동`은 떼고 남는 글자가 2자 이상일 때만 뗀다. 읍·면은 그대로 둔다.

   | 원래 이름 | 표시 이름 |
   | --- | --- |
   | 합정동 | 합정 |
   | 당산동3가 | 당산 |
   | 성수동1가 | 성수 |
   | 명동1가 | 명동 |
   | 을지로3가 | 을지로 |

## 대체 및 예외 흐름
- 지번 주소와 도로명 괄호에 동 이름이 없음: 도로명 주소 본문의 읍·면을 "시·군 읍·면"으로 그대로 쓴다(예: "진천군 덕산읍"). 시·군 없이 읍·면이 바로 오면 시도 이름을 붙인다(예: "세종특별자치시 조치원읍").
- 주소 없음·추출 실패: `areaName`은 `null`이고 화면은 `regionName`을 보여 준다. 조회는 실패하지 않는다.

## 데이터 및 상태 처리
- 조회: `store.jibun_address`, `store.road_address`, `region`
- 저장하지 않는다. ERD 변경은 없다.

## 권한 및 UI 처리
- 누구나 본다.
- 지역을 고르지 않았거나 "전국"인 화면은 시도 약칭을 붙여 "서울 합정", "부산 전포"로 보여 준다.
- 지역을 고른 화면은 "합정", "전포"처럼 동네 이름만 보여 준다.
- 가게 정보 줄의 순서는 "음식 종류 · 지역"이다.

## 연관 기능
- 선행: [FUNC-STORE-001](../store/FUNC-STORE-001.md)
- 결합 API: [API-STORE-001](../../apis/store/API-STORE-001.md), [API-STORE-002](../../apis/store/API-STORE-002.md), [API-STORE-004](../../apis/store/API-STORE-004.md), [API-STORE-005](../../apis/store/API-STORE-005.md), [API-STORE-009](../../apis/store/API-STORE-009.md), [API-STORE-013](../../apis/store/API-STORE-013.md), [API-RANKING-001](../../apis/ranking/API-RANKING-001.md), [API-RANKING-002](../../apis/ranking/API-RANKING-002.md), [API-AWARD-003](../../apis/award/API-AWARD-003.md), [API-MYP-002](../../apis/myp/API-MYP-002.md), [API-MYP-015](../../apis/myp/API-MYP-015.md)
- 다른 기능의 책임:
  - 지역 필터·랭킹 지역: [FUNC-COMMON-003](FUNC-COMMON-003.md)

## 수용 기준
- AC-COMMON-004-01: 마포구 합정동 가게의 `areaName`은 "합정"이다.
- AC-COMMON-004-02: 마포구 서교동·동교동 가게의 `areaName`은 "홍대"다.
- AC-COMMON-004-03: 부산진구 부전동 가게의 `areaName`은 "서면", 전포동 가게는 "전포"다.
- AC-COMMON-004-04: "당산동3가"는 "당산", "명동1가"는 "명동"이 된다.
- AC-COMMON-004-05: 동 이름을 뽑지 못한 가게는 `areaName: null`이고 목록 조회는 성공한다.
- AC-COMMON-004-06: 전국 랭킹에서 부산 전포동 가게는 "부산 전포"로 보인다.
- AC-COMMON-004-07: 지번 주소가 없고 도로명 주소가 "충청북도 증평군 증평읍 중앙로 215"인 가게의 `areaName`은 "증평군 증평읍"이다.

## 제외 범위
- 동네 단위 지역 필터·랭킹·BITE 100·배지
- 내 리뷰 지도의 지역 묶음, 리뷰·관리자 API의 `regionName`

## 비고
- `regionName`은 그대로 두고 `areaName`을 따로 내려준다. 외부 지도 API는 쓰지 않는다.
- 도 지역(예: 경기도)은 시도 약칭만 붙이면 어느 시인지 알 수 없다. 시 이름을 붙일지 확정이 필요하다.
- 별칭(상권 이름) 추가 범위는 확정이 필요하다.
