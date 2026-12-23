# FUNC-STORE-010 공공데이터 좌표를 위경도로 변환

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System |
| 기능 목적 | 공공데이터가 주는 좌표(EPSG:5174, 중부원점 TM)를 지도와 거리 계산에 쓰는 위경도(WGS84)로 바꿔 `store.lat`, `store.lng`에 저장한다. 외부 지오코딩 API를 쓰지 않고 서버에서 좌표계 변환만 한다. |

## 실행 조건
- 시작 조건: 동기화 배치에서 신규 가게이거나 원본 좌표가 바뀐 가게를 처리할 때
- 업무 입력: 원본 좌표 X·Y(EPSG:5174)
- 선행 조건: 관리자가 위치를 직접 고친 가게가 아니다.
- 종료 조건: 위경도와 `geocode_status`가 저장된다.

## 기본 처리 흐름
1. 원본 X·Y를 `store.src_x`, `src_y`에 저장한다.
2. 좌표 변환 라이브러리(Proj4J)로 EPSG:5174 → EPSG:4326 변환을 한다.
3. 결과가 국내 범위(위도 33~39, 경도 124~132) 안이면 소수 7자리로 `lat`, `lng`에 저장하고 `geocode_status=OK`로 둔다.

## 대체 및 예외 흐름
- 원본 좌표 없음: `lat`, `lng`를 `NULL`, `geocode_status=MISSING`.
- 변환 결과가 국내 범위 밖·변환 오류: `NULL`, `geocode_status=FAILED`.
- MISSING·FAILED 가게: 지도·내 주변에서 빠지고, 관리자 미매칭 목록([API-ADMIN-005](../../apis/admin/API-ADMIN-005.md))에서 직접 위치를 입력할 수 있다.
- 관리자가 고친 가게: 원본 좌표가 바뀌어도 `lat`, `lng`를 덮지 않는다.

## 데이터 및 상태 처리
- 변경: `store.src_x`, `src_y`, `lat`, `lng`, `geocode_status`(`OK`, `MISSING`, `FAILED`)
- 위경도는 `DECIMAL(10,7)`로 저장한다.
- 지도 조회용 `(lat, lng)` 인덱스를 둔다.

## 권한 및 UI 처리
- 사용자 화면은 없다.
- 좌표가 없는 가게의 상세 화면은 지도 영역 대신 주소만 보여 준다.

## 연관 기능
- 선행: [FUNC-STORE-001](FUNC-STORE-001.md) 가게 데이터 동기화(일 1회 배치)
- 후행: [FUNC-STORE-006](FUNC-STORE-006.md) 지도 범위 조회, [FUNC-STORE-007](FUNC-STORE-007.md) 내 주변 조회
- 결합 API: [API-STORE-003](../../apis/store/API-STORE-003.md), [API-STORE-004](../../apis/store/API-STORE-004.md)는 `geocode_status=OK`인 가게만 쓴다.
- 다른 기능의 책임:
  - 좌표 수동 보정: ADMIN 도메인([API-ADMIN-006](../../apis/admin/API-ADMIN-006.md))

## 수용 기준
- AC-STORE-010-01: 원본 좌표가 있는 가게는 위경도가 저장되고 지도에서 실제 주소 위치(오차 수십 m 이내)에 찍힌다.
- AC-STORE-010-02: 원본 좌표가 없는 가게는 `MISSING`이 되고 지도·내 주변에 나오지 않는다.
- AC-STORE-010-03: 변환 결과가 국내 범위 밖이면 `FAILED`가 된다.
- AC-STORE-010-04: 관리자가 고친 좌표는 다음 동기화 후에도 유지된다.

## 제외 범위
- 주소로 좌표를 찾는 외부 지오코딩, 실시간 좌표 보정

## 비고
- 외부 지오코딩 호출 없이 좌표계 변환만 한다(비용·속도·호출 제한 회피).
- 원본 좌표를 함께 보관해 변환 방식을 바꿔도 다시 계산할 수 있게 한다.
- 관리자 보정 여부를 기록할 컬럼(예: 위치 수동 보정 표시) 추가 여부 확정 필요
