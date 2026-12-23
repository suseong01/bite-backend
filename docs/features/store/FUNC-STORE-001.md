# FUNC-STORE-001 가게 데이터 동기화(일 1회 배치)

| 항목 | 내용 |
| --- | --- |
| 도메인 | STORE |
| 기능 유형 | 배치·예약 처리 |
| 실행 주체 | System(스케줄러), 관리자(수동 실행) |
| 기능 목적 | 행정안전부 일반음식점·휴게음식점(카페류, 패스트푸드)·제과점영업 인허가 공공데이터를 요청마다 조회하지 않고, 매일 새벽 1회 변경분을 받아 `store`에 반영한다. 같은 과정에서 좌표 변환, 기본 카테고리·지역 지정, 폐업 처리를 함께 해 서비스 화면이 항상 DB만 보고 동작하게 한다. 일일 배치 체인의 첫 단계다. |

## 실행 조건
- 시작 조건: 매일 새벽 스케줄 실행, 또는 관리자 화면의 배치 수동 실행
- 업무 입력: 공공데이터 변경분(관리번호, 사업장명, 도로명·지번 주소, 전화번호, 업태구분명, 영업상태, 폐업일자, 좌표 X·Y(EPSG:5174))
- 동기화 대상 업종: 일반음식점(업태 전체), 제과점영업(업태 전체), 휴게음식점 중 아래 업태만(비고)
- 선행 조건: 같은 배치가 `RUNNING` 상태가 아니다(`batch_job_history`).
- 종료 조건: `batch_job_history`에 `SUCCESS` 또는 `FAILED`와 처리 건수가 남고, 성공 시 다음 단계(리뷰어 가중치 산정)가 시작된다.

## 기본 처리 흐름
1. `batch_job_history`에 `RUNNING` 행을 만든다(`triggered_by`: `SCHEDULER` 또는 `ADMIN`).
2. 카테고리·지역 캐시를 비운다(`CommonFacade.refreshMasterData()`). 시드를 고친 뒤 서버를 재시작하지 않아도 이번 동기화부터 새 시드로 매핑한다.
3. 마지막 성공 시각 이후의 변경분을 페이지 단위로 받아 온다. 최초 적재는 전체를 같은 로직으로 받는다.
4. 행마다 관리번호를 `store.source_key`로 보고 upsert 한다. 없으면 INSERT, 있으면 UPDATE.
5. 같은 행에서 아래를 함께 처리한다.
   - 좌표 변환: [FUNC-STORE-010](FUNC-STORE-010.md)
   - 기본 카테고리 지정: [FUNC-COMMON-001](../common/FUNC-COMMON-001.md)
   - 특화 카테고리 1차 지정(가게 이름 키워드): [FUNC-COMMON-002](../common/FUNC-COMMON-002.md)
   - 지역 지정: [FUNC-COMMON-003](../common/FUNC-COMMON-003.md)
   - 영업상태가 폐업이면: [FUNC-STORE-002](FUNC-STORE-002.md)
6. 신규 또는 주소가 바뀐 가게는 카카오 매칭 대기(`kakao_match_status=PENDING`)로 표시한다([FUNC-STORE-012](FUNC-STORE-012.md)).
7. `store.synced_at`을 갱신한다.
8. 처리·신규·수정·폐업·실패 건수를 `batch_job_history`에 기록하고 `SUCCESS`로 끝낸다.

## 대체 및 예외 흐름
- 중복 실행: 이미 `RUNNING`이면 수동 실행은 `BATCH_RUNNING`으로 거절하고, 스케줄 실행은 건너뛴다.
- 관리번호 없음·필수값 누락: 그 행만 건너뛰고 실패 건으로 센다.
- 휴게음식점 중 대상 업태가 아닌 행: 건너뛰고 실패 건으로 세지 않는다.
- 폐업(`영업상태코드=03`, `04`, `05`) 행: `store`에 이미 있는 가게면 `status=CLOSED`·`closed_at`을 갱신하고([FUNC-STORE-002](FUNC-STORE-002.md)), `store`에 없는 신규 폐업 가게는 INSERT하지 않고 건너뛴다(실패 건으로 세지 않는다).
- 휴업(`영업상태코드=02`) 행: `status=SUSPENDED`, `closed_at=NULL`로 반영한다. 신규 가게도 `SUSPENDED`로 넣는다. 관리자가 폐업 처리한 가게(폐업 신고 `ACCEPTED`)는 `CLOSED`를 유지한다([FUNC-STORE-002](FUNC-STORE-002.md)).
- 한 건 처리 실패: 그 건만 롤백하고 실패 건으로 기록한다. 나머지는 계속한다.
- 공공데이터 API 장애: 3회 재시도 후에도 실패하면 `FAILED`로 끝내고 이후 단계(평점 계산 등)를 시작하지 않는다. 다음 실행이 같은 시점부터 다시 받는다.
- 서버 재시작으로 RUNNING이 남음: 시작 후 설정 시간(기본 3시간)이 지난 `RUNNING`은 `FAILED`로 바꾸고 새로 실행할 수 있게 한다.
- 관리자가 고친 값: `store.location_fixed_at`이 있는 가게([API-ADMIN-006](../../apis/admin/API-ADMIN-006.md)로 관리자가 위치를 고친 가게)는 `lat`, `lng`, `geocode_status`를 덮어쓰지 않고 원본 좌표 `src_x`, `src_y`만 갱신한다.

## 데이터 및 상태 처리
| 테이블 | 처리 |
| --- | --- |
| `store` | `source_key`, `name`, `road_address`, `jibun_address`, `phone`, `category_id`, `specialty_category_id`, `region_id`, `status`, `closed_at`, `src_x`, `src_y`, `lat`, `lng`, `geocode_status`, `kakao_match_status`, `synced_at`(`location_fixed_at`은 읽기만 함) |
| `batch_job_history` | 실행 1건당 1행(`job_name`, `status`, `triggered_by`, 시작·종료 시각, 건수, 오류 메시지) |

- 가게는 물리 삭제하지 않는다.
- 외부 API 키는 환경 변수로만 관리한다.

## 권한 및 UI 처리
- 사용자 화면은 없다.
- 수동 실행과 실행 이력 조회는 관리자만 한다([API-ADMIN-001](../../apis/admin/API-ADMIN-001.md), [API-ADMIN-002](../../apis/admin/API-ADMIN-002.md)).

## 연관 기능
- 후행: [FUNC-STORE-002](FUNC-STORE-002.md) 폐업 가게 처리, [FUNC-STORE-010](FUNC-STORE-010.md) 공공데이터 좌표를 위경도로 변환, [FUNC-STORE-012](FUNC-STORE-012.md) 이름+주소 정규화 매칭, [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md)(리뷰어 가중치 산정)
- 결합 API: [API-ADMIN-001](../../apis/admin/API-ADMIN-001.md), [API-ADMIN-002](../../apis/admin/API-ADMIN-002.md)(관리자 API)
- 다른 기능의 책임:
  - 배치 수동 실행 화면: [FUNC-ADMIN-005](../admin/FUNC-ADMIN-005.md)
  - 카카오 장소 매칭: [FUNC-STORE-012](FUNC-STORE-012.md)

## 수용 기준
- AC-STORE-001-01: 새 관리번호는 `store`에 INSERT 되고, 있던 관리번호는 UPDATE 된다.
- AC-STORE-001-02: 한 건이 실패해도 나머지 건은 반영되고, 실패 건수가 이력에 남는다.
- AC-STORE-001-03: 실행 중에 수동 실행하면 `BATCH_RUNNING`을 받는다.
- AC-STORE-001-04: 공공데이터 API 장애로 실패하면 이력이 `FAILED`가 되고 그날 평점·랭킹 배치는 돌지 않는다.
- AC-STORE-001-05: 같은 변경분을 두 번 반영해도 가게가 중복 생성되지 않는다.
- AC-STORE-001-06: 관리자가 고친 좌표는 동기화 후에도 유지된다.
- AC-STORE-001-07: 휴게음식점의 "커피숍"은 동기화되어 카페가 되고, "편의점"은 동기화되지 않으며 실패 건으로도 세지 않는다.
- AC-STORE-001-08: 카테고리·지역 시드를 고친 뒤 동기화하면 서버를 재시작하지 않아도 새 시드로 기본 카테고리와 지역이 지정된다.

## 제외 범위
- 요청마다 공공데이터 실시간 조회, 가게 물리 삭제, 동기화 대상 외 업종·업태(유흥주점영업, 휴게음식점 중 대상 외 업태)

## 비고
- 원본 키는 공공데이터 관리번호(`source_key`, UNIQUE)다.
- 실시간 조회 대신 일 1회 변경분 반영.
- 건 단위 실패 격리, 단계 단위 중단(동기화가 실패하면 이후 배치를 돌리지 않음).
- 배치 순서는 가게 동기화 → 리뷰어 가중치 → 리뷰 가중치 → 가게 점수 → 랭킹 → 특화 카테고리 보정이다.
- 실행 시각(매일 02:00 KST, 설정값), 변경분 범위(마지막 성공 시각 이후), RUNNING 정리 기준(3시간)으로 확정한다.
- 업종은 원본 서비스(일반음식점·휴게음식점·제과점영업) 단위로 구분한다. 같은 업태명이 업종마다 있을 수 있어(예: 푸드트럭) 업종까지 함께 보고 대상 여부를 정한다.
- 휴게음식점 동기화 대상 업태: 커피숍, 다방, 전통찻집, 떡카페, 아이스크림, 과자점(→ 카페), 패스트푸드(→ 패스트푸드). 키즈카페와 그 밖의 업태(편의점, 기타 휴게음식점, 일반조리판매 등)는 제외한다. 업태별 기본 카테고리는 [FUNC-COMMON-001](../common/FUNC-COMMON-001.md)을 따른다.
- 제과점영업은 업태 전체를 카페로 동기화한다.
- 유흥주점영업은 이번 범위에 넣지 않는다.
- 영업상태코드: `03`(폐업), `04`(취소·말소·만료·정지·중지), `05`(제외·삭제·전출)은 폐업으로, `01`(영업·정상)은 영업(`OPEN`), `02`(휴업)는 휴업(`SUSPENDED`)으로 본다.
- 초기 적재(CSV)는 영업중(`01`) 가게만 적재한다. 이후 일일 동기화에서는 DB에 이미 존재하는 가게가 폐업(`03`)으로 바뀐 경우에만 `CLOSED` 처리하고, DB에 없는 과거 폐업 가게는 새로 넣지 않는다.
- 공공데이터 수신: 행정안전부 인허가 조회 서비스(업종별 3개)를 `serviceKey`(환경변수 `PUBLIC_DATA_API_KEY`)로 호출하고, 변경분 조건은 데이터갱신시점(`DAT_UPDT_PNT`) 이상으로 건다. 마지막 성공 시각(`batch_job_history`의 마지막 `SUCCESS` 시작 시각)이 없으면, 이미 적재된 가게가 있을 때는 `store.source_modified_at`의 최댓값을 기준으로 삼아 그 이후 변경분만 받고(초기 적재 CSV 데이터를 다시 받지 않기 위해), 가게가 하나도 없을 때만 조건 없이 전체를 받는다. 페이지는 최대 100건씩 받고, 한 페이지를 받을 때마다 바로 반영한다. 요청이 실패하면 같은 페이지를 최대 3회 시도하고, 그래도 실패하면 예외로 알려 이후 단계를 시작하지 않는다(이미 반영한 건은 유지).
- 첫 `SUCCESS`가 생기기 전에 실행이 중간에 실패하면 반영된 일부 때문에 `source_modified_at` 최댓값이 올라가 못 받은 구간이 건너뛰어질 수 있다. 이때는 초기 적재 시점을 `started_at`으로 하는 `SUCCESS` 기준 이력 한 줄을 `batch_job_history`에 넣고 다시 실행한다.
