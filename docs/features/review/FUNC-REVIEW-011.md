# FUNC-REVIEW-011 방문 위치 인증

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 공통 제어 |
| 실행 주체 | 회원 |
| 기능 목적 | 리뷰 등록 때 실제로 가게에 갔는지 확인한다. 현재 위치가 가게 반경 500m 안이거나(GPS), 첨부 사진 중 하나의 촬영 위치가 반경 안이면(PHOTO) 통과한다. 가게 좌표가 없으면 거리를 잴 수 없어 면제한다(EXEMPT). 위치 좌표는 저장하지 않고 통과 방식만 리뷰에 남긴다. |

## 실행 조건
- 시작 조건: 리뷰 작성([FUNC-REVIEW-001](FUNC-REVIEW-001.md)) 요청이 입력 검증을 통과했다.
- 업무 입력: 가게 좌표(store.lat, lng, geocode_status), 요청의 location{lat, lng}(선택), 첨부 사진의 geo_verified
- 선행 조건: 첨부 사진은 본인이 이 가게로 올린 미연결 사진임이 확인됐다.
- 종료 조건: GPS·PHOTO·EXEMPT 중 하나를 돌려주거나 LOCATION_NOT_VERIFIED로 거부한다.

## 기본 처리 흐름
1. 가게 geocode_status가 OK가 아니면(좌표 없음) EXEMPT로 끝낸다.
2. location이 있으면 가게 좌표와 Haversine 거리를 구한다. 반경(설정값 bite-backend.review.geo-radius-meters, 500m) 이하면 GPS로 끝낸다.
3. 첨부 사진 중 geo_verified=1인 사진이 1장 이상이면 PHOTO로 끝낸다.
4. 그 밖은 LOCATION_NOT_VERIFIED로 거부한다.
5. 결과는 review.location_verified_by에 저장된다(저장은 리뷰 작성이 맡음).

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 위치 권한 거부(location 없음) + geo_verified 사진 있음 | PHOTO로 통과 | - |
| 위치 권한 거부 + 사진 없음 또는 EXIF 없는 사진만 | 거부. 화면은 "가게 근처에서 다시 시도하거나 가게에서 찍은 사진을 첨부" 안내 | LOCATION_NOT_VERIFIED |
| 현재 위치가 반경 밖 + geo_verified 사진 없음 | 거부 | LOCATION_NOT_VERIFIED |
| 가게 좌표 없음 | 면제 | - |
| location 좌표 형식 오류 | 리뷰 작성 입력 검증에서 거부 | INVALID_INPUT |

## 데이터 및 상태 처리
- 저장: review.location_verified_by (GPS, PHOTO, EXEMPT)
- 저장하지 않음: 현재 위치 좌표, 사진 EXIF 좌표
- 시드 리뷰는 GPS로 입력하며 인증을 거치지 않는다.
- 리뷰 수정 때는 다시 인증하지 않는다.

## 권한 및 UI 처리
- 회원의 리뷰 작성 요청 안에서만 실행된다(별도 API 없음).
- 작성 화면은 등록 전에 브라우저 위치 권한을 요청하고, 거부되면 사진 인증 안내를 보여 준다.
- 거부 메시지는 공통 에러 코드 표의 LOCATION_NOT_VERIFIED 메시지를 그대로 쓴다.

## 연관 기능
- 선행: [FUNC-REVIEW-002](FUNC-REVIEW-002.md) 리뷰 사진 업로드 (geo_verified 판정)
- 후행: [FUNC-REVIEW-001](FUNC-REVIEW-001.md) 리뷰 작성 (저장)
- 결합 API: 리뷰 작성 API [API-REVIEW-002](../../apis/review/API-REVIEW-002.md)의 location, photoIds 입력과 locationVerifiedBy 응답
- 다른 기능의 책임:
  - 사진 EXIF 판정은 사진 업로드가 맡는다.
  - 좌표 없는 가게 보정(면제 통로 축소)은 STORE·ADMIN 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-011-01: 현재 위치가 반경 500m 안이면 GPS로 저장된다.
- AC-REVIEW-011-02: 현재 위치가 반경 밖이어도 geo_verified 사진이 있으면 PHOTO로 저장된다.
- AC-REVIEW-011-03: 둘 다 아니면 LOCATION_NOT_VERIFIED이고 리뷰가 저장되지 않는다.
- AC-REVIEW-011-04: 좌표 없는 가게는 location·사진 없이도 EXEMPT로 저장된다.
- AC-REVIEW-011-05: DB와 로그 어디에도 요청 위치 좌표가 남지 않는다.

## 제외 범위
- 위치 이력 저장, 방문 횟수 기록
- 리뷰 수정 시 재인증

## 비고
- GPS를 먼저 보고, 실패하면 사진을 본다. 둘 다 아니면 거부한다.
- 위치 권한 거부는 실패가 아니라 "GPS 없음"으로 보고 사진 인증으로 넘어간다. EXIF 없는 사진은 geo_verified=0이라 인증 근거가 되지 않는다(기존 미확정 사항 결정).
- 반경은 DB가 아니라 설정값이다. 값을 바꿔도 DDL 변경이 없다.
- 어뷰징을 완벽히 막는 장치가 아니라 방문하지 않은 리뷰를 줄이는 장치다(GPS·EXIF 조작 가능).
