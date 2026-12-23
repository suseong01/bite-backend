# FUNC-REVIEW-001 리뷰 작성

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 회원이 가게에 별점(1.0~5.0, 0.1 단위), 본문(1000자 이하), 먹은 메뉴(자유 입력), 특화 카테고리, 사진(최대 10장)을 남긴다. 방문 위치 인증([FUNC-REVIEW-011](FUNC-REVIEW-011.md))을 통과해야 등록되며, 한 회원은 한 가게에 리뷰를 하나만 쓴다. 내 평점과 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다([FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md)). |
| 연결 API | [API-REVIEW-002](../../apis/review/API-REVIEW-002.md) |

## 실행 조건
- 시작 조건: 회원이 가게 상세(S04)에서 리뷰 쓰기를 눌러 리뷰 작성 화면(S08)에서 등록을 누른다.
- 업무 입력: storeId(경로), rating, content, menus(최대 10개·각 50자), specialtyCategoryId(선택), photoIds(선택, 최대 10개), location(선택)
- 선행 조건: 로그인·제재 아님. 가게가 영업 중(휴업 포함). 사진은 [FUNC-REVIEW-002](FUNC-REVIEW-002.md)로 먼저 올렸다.
- 종료 조건: review가 생성되고 reviewCard + specialtyCategoryId + locationVerifiedBy를 반환한다. 실패하면 아무것도 저장되지 않는다.

## 기본 처리 흐름
1. 공통 처리에서 회원 ID를 받고 제재 여부를 확인한다.
2. 입력을 검증한다: 별점 범위·0.1 단위, 본문 1~1000자, 메뉴 개수·길이(앞뒤 공백 제거·중복 제거), specialtyCategoryId가 가게 기본 카테고리에서 허용되는 SPECIALTY인지([FUNC-COMMON-002](../common/FUNC-COMMON-002.md) 허용표), photoIds 10개 이하.
3. 가게 존재·영업 상태를 확인한다.
4. 사진을 확인한다: photoIds가 모두 본인(member_id)이 이 가게(store_id)로 올린 미연결(review_id NULL) 사진인지.
5. 위치 인증을 실행해 GPS·PHOTO·EXEMPT 중 하나를 얻는다. 실패하면 LOCATION_NOT_VERIFIED.
6. 한 트랜잭션으로 review INSERT(location_verified_by 포함) → review_menu INSERT → review_photo의 review_id·sort_order(1부터 photoIds 순서) UPDATE.
7. 응답을 만든다. 가게 상세의 my.reviewed=true, my.reviewId가 이후 조회에서 채워진다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 입력 형식·범위 오류 | 저장하지 않음 | INVALID_INPUT |
| 없는 가게 / 폐업 가게 | 저장하지 않음 | STORE_NOT_FOUND / STORE_CLOSED |
| 이미 이 가게에 리뷰가 있음(동시 요청 포함) | UNIQUE(member_id, store_id) 위반을 변환 | REVIEW_ALREADY_EXISTS |
| 남의 사진·다른 가게 사진·이미 연결된 사진 | 롤백 | PHOTO_NOT_FOUND |
| 사진 11장 이상 | 저장하지 않음 | PHOTO_LIMIT_EXCEEDED |
| 위치 인증 실패 | 저장하지 않음. 화면은 위치 확인·사진 첨부 안내 | LOCATION_NOT_VERIFIED |
| 제재 중인 회원 | 저장하지 않음 | MEMBER_SANCTIONED |

## 데이터 및 상태 처리
- 생성: review(member_id, store_id, rating, content, specialty_category_id, location_verified_by, status=VISIBLE)
- 생성: review_menu(review_id, menu_name) 메뉴마다 1행
- 갱신: review_photo.review_id, sort_order
- 변경 없음: wish(저장한 가게에 리뷰를 써도 저장은 유지)
- 가게 평점: 반영 리뷰가 5건 미만이면 같은 트랜잭션에서 store_score를 갱신하고, 5건 이상이면 다음 배치에 맡긴다
- 현재 위치 좌표는 저장하지 않는다.

## 권한 및 UI 처리
- 회원만 실행한다. 비회원은 로그인 화면(S10)으로 보낸다.
- 이미 리뷰를 쓴 가게면 가게 상세의 버튼이 "내 리뷰 보기"로 바뀌어 작성 화면에 들어가지 않는다.
- 폐업 가게에서는 리뷰 쓰기 버튼을 숨긴다.
- 등록 버튼은 요청 중 비활성화해 중복 제출을 막는다.
- 특화 카테고리 선택지는 가게 기본 카테고리에서 허용되는 SPECIALTY만 보여 준다(COMMON 카테고리 목록).

## 연관 기능
- 선행: [FUNC-REVIEW-002](FUNC-REVIEW-002.md) 리뷰 사진 업로드, [FUNC-REVIEW-011](FUNC-REVIEW-011.md) 방문 위치 인증
- 후행: [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md), [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md), [FUNC-RANKING-010](../ranking/FUNC-RANKING-010.md), [FUNC-REVIEW-003](FUNC-REVIEW-003.md) 리뷰 수정
- 결합 API: [API-REVIEW-002](../../apis/review/API-REVIEW-002.md) (POST /api/stores/{storeId}/reviews)
- 다른 기능의 책임:
  - 거리 계산과 인증 방식 판정은 [FUNC-REVIEW-011](FUNC-REVIEW-011.md)가 맡는다.
  - 특화 카테고리 최다 선택값을 가게에 반영하는 것은 배치(특화 카테고리 보정)가 맡는다.

## 수용 기준
- AC-REVIEW-001-01: 정상 입력과 위치 인증 통과 시 review·review_menu가 생기고 사진이 순서대로 연결된다.
- AC-REVIEW-001-02: 같은 가게에 두 번째 리뷰(동시 요청 포함)는 REVIEW_ALREADY_EXISTS이고 1건만 남는다.
- AC-REVIEW-001-03: 위치 인증 실패 시 아무것도 저장되지 않고 LOCATION_NOT_VERIFIED다.
- AC-REVIEW-001-04: 다른 회원이 올린 사진 ID를 넣으면 PHOTO_NOT_FOUND이고 롤백된다.
- AC-REVIEW-001-05: 별점 4.35, 0.9, 5.1과 1001자 본문은 INVALID_INPUT이다.
- AC-REVIEW-001-06: 폐업 가게는 STORE_CLOSED, 제재 회원은 MEMBER_SANCTIONED다.

## 제외 범위
- 답글, 방문일 입력, 임시 저장
- 반영 리뷰 5건 이상 가게의 즉시 평점 반영

## 비고
- 1인 1가게 1리뷰를 DB UNIQUE로 보장한다.
- 방문일은 받지 않고 작성 시각(created_at)을 쓴다.
- 먹은 메뉴 입력은 유지한다(트렌드 키워드 MENU 집계 재료). 기존 미확정 사항을 유지로 결정했다.
- 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다.
