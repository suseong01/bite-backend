# FUNC-ADMIN-006 가게 신고 처리 및 좌표 보정

| 항목 | 내용 |
| --- | --- |
| 도메인 | ADMIN |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 관리자 |
| 기능 목적 | 공공데이터는 폐업 반영이 늦고, 일부 가게는 좌표 변환이나 카카오 장소 매칭에 실패한다. 관리자는 회원이 보낸 가게 신고(폐업 신고, 정보 수정 요청)를 확인해 확정·기각하고, 좌표가 없거나 매칭이 안 된 가게를 모아 위도·경도와 카카오 장소를 직접 보정한다. 폐업 확정은 가게를 지우지 않고 상태만 CLOSED로 바꿔 리뷰·찜·랭킹 이력을 보존한다. 좌표를 보정한 가게는 지도·내 주변 검색과 리뷰 위치 인증 대상이 된다. |
| 연결 API | [API-ADMIN-003](../../apis/admin/API-ADMIN-003.md), [API-ADMIN-004](../../apis/admin/API-ADMIN-004.md), [API-ADMIN-005](../../apis/admin/API-ADMIN-005.md), [API-ADMIN-006](../../apis/admin/API-ADMIN-006.md) |

## 실행 조건
- 시작 조건: 관리자가 관리자 화면(S12)의 가게 신고 관리 또는 가게 위치 보정 메뉴에 들어간다.
- 업무 입력:
  - 신고 처리: 신고 목록 필터(`type`, `status`, `storeId`), 신고 ID, 처리 결과(`ACCEPTED`·`REJECTED`)
  - 좌표 보정: 대상 목록 필터(`geocodeStatus`, `kakaoMatchStatus`, `regionId`, `keyword`), 가게 ID, `lat`, `lng`, 선택 `kakaoPlaceId`
- 선행 조건: 관리자 권한. 처리할 신고는 PENDING이어야 한다.
- 종료 조건: 신고 상태(와 폐업 확정 시 가게 상태)가 저장되거나, 가게 좌표가 `geocode_status=OK`로 저장된다.

## 기본 처리 흐름
**A. 가게 신고 처리**
1. 신고 목록을 연다. 기본은 PENDING, 오래된 순이다([API-ADMIN-003](../../apis/admin/API-ADMIN-003.md)).
2. 신고 내용과 가게 정보를 확인하고 확정 또는 기각을 고른다.
3. 서버는 한 트랜잭션에서 `status='PENDING'`인 경우에만 신고 상태·처리자·처리 시각을 바꾼다([API-ADMIN-004](../../apis/admin/API-ADMIN-004.md)).
4. 폐업 신고(`CLOSED`)를 확정하면 가게를 `status=CLOSED`, `closed_at`=처리일로 바꾸고, 같은 가게의 다른 PENDING 폐업 신고도 함께 확정한다.
5. 정보 수정 요청(`INFO_EDIT`)은 확정해도 신고 상태만 바꾼다. 좌표 문제면 B 흐름으로 고친다.

**B. 좌표 보정**
1. 보정 대상 목록을 연다. 좌표 상태가 MISSING·FAILED이거나 카카오 매칭이 PENDING·NONE인 가게가 나온다([API-ADMIN-005](../../apis/admin/API-ADMIN-005.md)).
2. 관리자가 주소를 보고 지도에서 위치를 찾아 위도·경도(필요하면 카카오 장소 ID)를 입력한다.
3. 서버는 `lat`, `lng`, `geocode_status=OK`, `location_fixed_at`=현재 시각을 저장하고, `kakaoPlaceId`가 있으면 `kakao_place_id`, `kakao_place_url`, `kakao_match_status=MATCHED`도 저장한다([API-ADMIN-006](../../apis/admin/API-ADMIN-006.md)).
4. 보정한 가게는 바로 지도·내 주변 조회 대상이 된다(OPEN 가게만).

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 목록 필터 값 오류, 정렬 필드 오류 | 요청 거절 | `INVALID_INPUT`, `INVALID_SORT` |
| 처리 결과가 `ACCEPTED`·`REJECTED`가 아님 | 요청 거절 | `INVALID_INPUT` |
| 없는 신고 ID | 요청 거절 | `REPORT_NOT_FOUND` |
| 이미 처리된 신고(다른 관리자 처리, 함께 확정됨 포함) | 요청 거절, 기존 결과 유지 | `REPORT_ALREADY_HANDLED` |
| 이미 CLOSED인 가게의 폐업 신고 확정 | 신고만 ACCEPTED, 가게 값(`closed_at` 포함)은 그대로 | 없음 |
| 좌표 범위 밖(위도 33~39, 경도 124~132), 소수 7자리 초과, 장소 ID 형식 오류 | 요청 거절 | `INVALID_INPUT` |
| 없는 가게 ID로 좌표 보정 | 요청 거절 | `STORE_NOT_FOUND` |
| 관리자 아님 | 공통 권한 처리 | `FORBIDDEN`(공통 제외 코드) |

## 데이터 및 상태 처리
- 신고: `store_report.status` PENDING → ACCEPTED 또는 REJECTED, `handled_by`, `handled_at`. 처리 후 되돌리지 않는다.
- 폐업 확정: `store.status=CLOSED`, `store.closed_at`(DATE). 리뷰·찜·BITE 100·수상 이력은 지우지 않는다.
- 좌표 보정: `store.lat`, `store.lng`(DECIMAL(10,7)), `store.geocode_status=OK`, `store.location_fixed_at`(보정 시각, 동기화 덮어쓰기 방지), 선택적으로 `kakao_place_id`, `kakao_place_url`, `kakao_match_status=MATCHED`. 원본 좌표 `src_x`, `src_y`는 그대로 둔다.
- 기존 리뷰의 `location_verified_by`는 바꾸지 않는다.
- 폐업 가게는 다음 RANKING 배치부터 랭킹 후보에서 빠지고, 리뷰 작성·찜 추가에서 `STORE_CLOSED`가 된다.

## 권한 및 UI 처리
- 관리자만 접근한다(`/api/admin/**`).
- 가게 신고 관리 화면: 유형·상태 필터, 신고 목록(가게명·주소·신고 내용·신고자·신고 시각), 확정·기각 버튼. 처리된 건은 처리자·처리 시각을 함께 보여 준다.
- 가게 위치 보정 화면: 상태 필터, 대상 목록(가게명·주소·좌표 상태·매칭 상태), 지도에서 위치를 찍거나 위경도를 입력하는 폼, 카카오 장소 ID 입력란.
- 신고 내용은 회원 원문이므로 텍스트로만 표시한다.

## 연관 기능
- 선행(신고 접수): [FUNC-STORE-013](../store/FUNC-STORE-013.md)
- 선행(매칭 실패 발생): [FUNC-STORE-001](../store/FUNC-STORE-001.md), [FUNC-STORE-012](../store/FUNC-STORE-012.md)
- 후행: [FUNC-STORE-002](../store/FUNC-STORE-002.md)(폐업 가게 처리), [FUNC-STORE-010](../store/FUNC-STORE-010.md)
- 결합 API:
  - [API-ADMIN-003](../../apis/admin/API-ADMIN-003.md) `GET /api/admin/store-reports`
  - [API-ADMIN-004](../../apis/admin/API-ADMIN-004.md) `PATCH /api/admin/store-reports/{reportId}` `{ status }`
  - [API-ADMIN-005](../../apis/admin/API-ADMIN-005.md) `GET /api/admin/stores/unmatched`
  - [API-ADMIN-006](../../apis/admin/API-ADMIN-006.md) `PATCH /api/admin/stores/{storeId}/location` `{ lat, lng, kakaoPlaceId? }`
- 다른 기능의 책임:
  - 신고 접수와 중복 신고 방지(`REPORT_ALREADY_EXISTS`)는 [FUNC-STORE-013](../store/FUNC-STORE-013.md)의 책임이다.
  - 폐업 가게의 노출 제외 규칙은 STORE 도메인의 책임이다.
  - 좌표 변환·카카오 자동 매칭은 [FUNC-STORE-001](../store/FUNC-STORE-001.md)의 책임이다.

## 수용 기준
- AC-ADMIN-006-01: 폐업 신고를 확정하면 가게가 CLOSED가 되고 `closed_at`이 처리일로 기록되며, 기존 리뷰는 유지된다.
- AC-ADMIN-006-02: 같은 가게의 다른 PENDING 폐업 신고도 함께 ACCEPTED가 된다.
- AC-ADMIN-006-03: 이미 처리된 신고를 다시 처리하면 `REPORT_ALREADY_HANDLED`이고 결과가 바뀌지 않는다.
- AC-ADMIN-006-04: 정보 수정 요청을 확정해도 가게 정보는 바뀌지 않는다.
- AC-ADMIN-006-05: 좌표를 보정하면 `geocode_status=OK`가 되고 지도·내 주변 조회에 가게가 나타난다.
- AC-ADMIN-006-06: 카카오 장소 ID를 함께 보내면 `kakao_match_status=MATCHED`와 장소 URL이 저장된다.
- AC-ADMIN-006-07: 보정하면 `location_fixed_at`이 기록되고, 다음 가게 동기화 후에도 좌표가 유지된다.

## 제외 범위
- 신고 수 기반 자동 폐업
- 정보 수정 요청 내용의 가게 정보 자동·수동 반영
- 폐업 확정 취소
- 신고 처리 결과 알림
- 카카오 장소 후보 자동 추천

## 비고
- 폐업은 관리자 확인 후에만 반영한다. 신고 수에 따른 자동 폐업은 하지 않는다.
- 같은 가게의 대기 중 폐업 신고는 한 번에 확정해 같은 사실을 여러 번 처리하지 않게 한다.
- 정보 수정 요청은 MVP에서 상태 관리만 한다. 가게 정보를 바꾸는 화면은 두지 않는다(공공데이터가 원본).
- 동시 처리는 `WHERE status='PENDING'` 조건부 UPDATE로 막는다.
- 관리자 보정 좌표는 `store.location_fixed_at`으로 표시하고, 동기화는 이 값이 있는 가게의 좌표를 바꾸지 않는다(ERD 15항).
- 카카오 장소 후보는 ERD에 저장하지 않으므로 관리자가 직접 찾은 ID를 입력한다.
