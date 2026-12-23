# FUNC-REVIEW-003 리뷰 수정

| 항목 | 내용 |
| --- | --- |
| 도메인 | REVIEW |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 본인이 쓴 리뷰의 별점·본문·먹은 메뉴·특화 카테고리·사진 구성과 순서를 고친다. 수정 화면을 채우기 위한 리뷰 상세 조회도 이 기능에 포함한다(상세 조회는 비회원도 가능). 위치 인증은 다시 하지 않는다. |
| 연결 API | [API-REVIEW-005](../../apis/review/API-REVIEW-005.md), [API-REVIEW-004](../../apis/review/API-REVIEW-004.md) |

## 실행 조건
- 시작 조건: 회원이 내 리뷰 목록·리뷰 상세·내 리뷰 지도(S13)에서 수정을 누르고, 리뷰 작성 화면(S08, 수정 모드)에서 저장한다.
- 업무 입력: reviewId, rating, content, menus, specialtyCategoryId, photoIds(수정 후 전체, 순서 포함)
- 선행 조건: 로그인·제재 아님. 본인 리뷰. 새 사진은 [FUNC-REVIEW-002](FUNC-REVIEW-002.md)로 먼저 올렸다.
- 종료 조건: review·메뉴·사진이 요청 내용으로 바뀌고 수정된 상세를 반환한다.

## 기본 처리 흐름
**상세 조회**
1. reviewId로 리뷰를 찾는다. 숨김 리뷰는 작성자·관리자에게만, 탈퇴 회원 리뷰는 아무에게도 보여 주지 않는다.
2. reviewCard + specialtyCategoryId·Name, locationVerifiedBy, status, updatedAt, weight, bookmarked, mine을 반환한다.

**수정**
1. 회원 ID·제재 여부를 확인하고 입력을 검증한다(작성과 같은 규칙, 전체 필드 필수).
2. 리뷰를 찾는다. 없거나 남의 숨김 리뷰면 REVIEW_NOT_FOUND, 남의 공개 리뷰면 FORBIDDEN.
3. photoIds가 모두 "이 리뷰에 연결된 사진" 또는 "본인이 이 가게로 올린 미연결 사진"인지 확인한다.
4. 한 트랜잭션: review UPDATE → review_menu 전체 교체 → 빠진 사진 행 삭제 → 남은 사진 sort_order를 NULL로 비운 뒤 1부터 다시 채우고 새 사진의 review_id 연결.
5. 커밋 후 빠진 사진의 S3 객체를 지운다.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| 입력 형식·범위 오류 | 변경하지 않음 | INVALID_INPUT |
| 없는 리뷰, 남의 숨김 리뷰, 탈퇴 회원 리뷰 | 변경하지 않음 | REVIEW_NOT_FOUND |
| 남의 공개 리뷰 | 공개 자료라 존재를 숨기지 않음 | FORBIDDEN |
| 남의 사진·다른 가게 사진·다른 리뷰 사진 | 롤백 | PHOTO_NOT_FOUND |
| 사진 11장 이상 | 변경하지 않음 | PHOTO_LIMIT_EXCEEDED |
| 제재 중인 회원 | 변경하지 않음 | MEMBER_SANCTIONED |
| 숨김 처리된 내 리뷰 수정 | 허용. status는 HIDDEN 유지 | - |
| 폐업 가게의 내 리뷰 수정 | 허용 | - |

## 데이터 및 상태 처리
- 갱신: review(rating, content, specialty_category_id, updated_at 자동)
- 교체: review_menu(삭제 후 INSERT)
- 갱신·삭제: review_photo(review_id, sort_order), 빠진 사진 행 삭제 + S3 객체 삭제
- 변경 없음: location_verified_by, created_at, status
- 반영 리뷰 5건 미만 가게의 평점은 바로, 5건 이상 가게의 평점과 랭킹은 다음 새벽 배치에서 반영된다. 반영도는 다음 배치다.

## 권한 및 UI 처리
- 수정은 본인만. 상세 조회는 비회원도 가능.
- 상세 화면에서 mine=true일 때만 수정·삭제 버튼을 보여 준다.
- 수정 화면은 상세 응답의 photos로 기존 사진을 채우고 드래그로 순서를 바꾼다.
- 숨김 리뷰는 "관리자에 의해 숨겨진 리뷰" 안내를 상단에 표시한다.

## 연관 기능
- 선행: [FUNC-REVIEW-001](FUNC-REVIEW-001.md) 리뷰 작성
- 후행: [FUNC-REVIEW-004](FUNC-REVIEW-004.md) 리뷰 삭제, 배치 반영
- 결합 API:
  - 상세: [API-REVIEW-004](../../apis/review/API-REVIEW-004.md) (GET /api/reviews/{reviewId})
  - 수정: [API-REVIEW-005](../../apis/review/API-REVIEW-005.md) (PUT /api/reviews/{reviewId})
- 다른 기능의 책임: 리뷰 숨김·해제는 ADMIN 도메인이 맡는다.

## 수용 기준
- AC-REVIEW-003-01: 남의 공개 리뷰 수정은 FORBIDDEN, 남의 숨김 리뷰는 REVIEW_NOT_FOUND다.
- AC-REVIEW-003-02: photoIds 순서대로 sort_order가 1부터 다시 매겨진다.
- AC-REVIEW-003-03: photoIds에서 빠진 사진은 행과 S3 객체가 지워진다.
- AC-REVIEW-003-04: 수정 후 location_verified_by와 created_at은 그대로다.
- AC-REVIEW-003-05: 숨김 리뷰는 비로그인·타인 조회 시 REVIEW_NOT_FOUND, 작성자 조회 시 status=HIDDEN으로 보인다.

## 제외 범위
- 수정 이력 보관, 부분 수정(PATCH)
- 리뷰 대상 가게 변경

## 비고
- 전체 교체(PUT) 방식이다. 부분 수정은 지원하지 않는다.
- 위치 인증을 다시 하지 않는다(기존 미확정 사항 결정). 가게는 바꿀 수 없으므로 최초 인증이 유효하다.
- 수정 이력은 보관하지 않는다.
