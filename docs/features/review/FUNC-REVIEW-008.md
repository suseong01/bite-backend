# FUNC-REVIEW-008 실시간 리뷰 띠

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 조회 |
| 실행 주체 | 비회원, 회원 |
| 기능 목적 | 홈(S01) 하단에 자동으로 흐르는 리뷰 띠를 보여 준다. 홈이 열려 있는 동안 30초마다 마지막으로 받은 리뷰 ID 이후의 새 공개 리뷰만 받아 띠 앞에 붙인다(폴링). 작성자 프로필 사진·닉네임·가게명·별점·본문 앞부분이 보인다. |
| 연결 API | [API-REVIEW-008](../../apis/review/API-REVIEW-008.md) |

## 실행 조건
- 시작 조건: 홈(S01) 진입 시 1회, 이후 30초마다 호출한다. 탭이 백그라운드면 멈춘다.
- 업무 입력: after(마지막 리뷰 ID, 첫 호출은 없음), limit(1~20, 기본 20)
- 선행 조건: 없음
- 종료 조건: {items, lastId}를 반환한다.

## 기본 처리 흐름
1. after·limit을 검증한다.
2. review ⋈ member를 조회한다. 조건: status = VISIBLE, 작성자 ACTIVE, after가 있으면 id > after.
3. id 내림차순으로 limit개를 가져온다.
4. lastId = items 중 최대 id. items가 비면 요청한 after를 그대로(첫 호출이고 리뷰가 없으면 null).
5. 프론트는 새 items를 띠 앞에 붙이고 lastId를 다음 after로 쓴다. 띠에는 최대 50개만 유지한다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 새 리뷰 없음 | items:[], lastId=after | - |
| 30초 사이 새 리뷰가 limit 초과 | 최신 limit개만 받음(띠 표시용이라 누락 허용) | - |
| after·limit 형식·범위 오류 | 조회하지 않음 | INVALID_INPUT |
| 받은 뒤 숨김·삭제된 리뷰 | 이미 띠에 있으면 다음 홈 진입까지 남는다 | - |

## 데이터 및 상태 처리
- 조회: review, review_menu, review_photo, member, reviewer_expertise, store
- 상태 변경 없음. PK(id) 범위 스캔.

## 권한 및 UI 처리
- 로그인 없이 쓴다. 개인 필드(bookmarked 등)는 넣지 않는다.
- 띠 항목을 누르면 리뷰 상세로 이동한다.
- 공통 문서 1항에 따라 이 API만 커서(after) 방식이다.

## 연관 기능
- 연관: [FUNC-REVIEW-006](FUNC-REVIEW-006.md) 전체 리뷰 피드
- 후행: 리뷰 상세
- 결합 API: [API-REVIEW-008](../../apis/review/API-REVIEW-008.md) (GET /api/reviews/live)
- 다른 기능의 책임: 홈의 나머지 영역(랭킹·트렌드)은 RANKING 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-008-01: after를 주면 그보다 큰 ID의 새 리뷰만 받는다.
- AC-REVIEW-008-02: 새 리뷰가 없으면 items:[]이고 lastId가 after와 같다.
- AC-REVIEW-008-03: 숨김·탈퇴 회원 리뷰는 나오지 않는다.
- AC-REVIEW-008-04: limit=21은 INVALID_INPUT이다.

## 제외 범위
- 웹소켓·SSE 실시간 푸시
- 띠 개인화

## 비고
- SSE·웹소켓 대신 30초 폴링을 쓴다(구현·운영 단순화).
- 커서는 리뷰 ID(AUTO_INCREMENT)로 해 시각 동률 문제를 피한다.
