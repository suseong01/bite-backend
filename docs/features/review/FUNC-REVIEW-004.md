# FUNC-REVIEW-004 리뷰 삭제

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 본인이 쓴 리뷰를 실제로 삭제한다. 리뷰에 딸린 메뉴·사진·북마크·신고·반영도 행이 함께 지워지고 사진 S3 객체도 지운다. 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다. 삭제 후 같은 가게에 다시 리뷰를 쓸 수 있다. |
| 연결 API | [API-REVIEW-006](../../apis/review/API-REVIEW-006.md) |

## 실행 조건
- 시작 조건: 회원이 리뷰 상세·가게 상세(S04)의 내 리뷰·MY(S09) 내 리뷰 목록에서 삭제를 누르고 확인한다.
- 업무 입력: reviewId
- 선행 조건: 로그인 상태. 본인 리뷰.
- 종료 조건: review 행과 연관 행이 삭제되고 data:null을 반환한다.

## 기본 처리 흐름
1. 회원 ID와 reviewId를 받는다.
2. 리뷰를 찾는다. 없거나 남의 숨김 리뷰면 REVIEW_NOT_FOUND, 남의 공개 리뷰면 FORBIDDEN.
3. 트랜잭션 안에서 연결된 사진의 image_key 목록을 읽는다.
4. `DELETE FROM review WHERE id = ? AND member_id = ?`. FK CASCADE로 review_menu, review_photo, review_bookmark, review_report, review_weight가 함께 삭제된다.
5. 커밋 후 사진 S3 객체를 지운다(실패 시 로그만 남김).

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 없는 리뷰·이미 지운 리뷰 | 변경 없음 | REVIEW_NOT_FOUND |
| 남의 숨김 리뷰 | 존재를 숨김 | REVIEW_NOT_FOUND |
| 남의 공개 리뷰 | 공개 자료라 403 | FORBIDDEN |
| 숨김 처리된 내 리뷰 | 삭제 허용 | - |
| 제재 중인 회원 | 자기 기록 정리라 허용 | - |
| 같은 리뷰 삭제 연속 요청 | 두 번째는 REVIEW_NOT_FOUND. 프론트는 삭제 완료로 처리 | REVIEW_NOT_FOUND |

## 데이터 및 상태 처리
- 삭제: review(물리 삭제) → CASCADE: review_menu, review_photo, review_bookmark, review_report, review_weight
- 삭제: 사진 S3 객체(커밋 후)
- 바로 다시 계산: store_score(남은 반영 리뷰가 5건 미만일 때)
- 다음 배치에서 다시 계산: reviewer_stat, reviewer_expertise, store_score(5건 이상), ranking
- UNIQUE(member_id, store_id) 행이 사라지므로 같은 가게에 새 리뷰를 쓸 수 있다(위치 인증 다시 필요).

## 권한 및 UI 처리
- 본인만 실행한다(mine=true일 때만 버튼 노출).
- 삭제 전 확인 창을 띄운다("삭제하면 되돌릴 수 없어요").
- 삭제 후 목록에서 카드를 빼고, 가게 상세라면 my.reviewed=false로 다시 그린다.

## 연관 기능
- 선행: [FUNC-REVIEW-001](FUNC-REVIEW-001.md) 리뷰 작성
- 후행: [FUNC-RANKING-006](../ranking/FUNC-RANKING-006.md), [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md)(다음 배치 반영)
- 결합 API: [API-REVIEW-006](../../apis/review/API-REVIEW-006.md) (DELETE /api/reviews/{reviewId})
- 다른 기능의 책임: 관리자 숨김은 ADMIN 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-004-01: 남의 공개 리뷰 삭제는 FORBIDDEN이고 데이터가 그대로다.
- AC-REVIEW-004-02: 삭제 후 review_menu·review_photo·review_bookmark·review_weight에 해당 리뷰 행이 없다.
- AC-REVIEW-004-03: 삭제한 리뷰의 사진 S3 객체가 지워진다.
- AC-REVIEW-004-04: 삭제 후 같은 가게에 새 리뷰를 쓸 수 있다.
- AC-REVIEW-004-05: 제재 중인 회원도 자기 리뷰를 지울 수 있다.

## 제외 범위
- 삭제 취소·휴지통
- 관리자에 의한 삭제(관리자는 숨김만)

## 비고
- 사용자 삭제는 물리 삭제, 관리자 조치는 숨김(HIDDEN)으로 구분한다.
- S3 삭제는 DB 커밋 이후에 하고, 실패해도 사용자 응답은 성공으로 둔다(고아 객체는 운영에서 정리).
