# FUNC-MYP-012 저장 목록 관리

| 항목 | 내용 |
| --- | --- |
| 도메인 | MYP |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원(본인) |
| 기능 목적 | 회원이 "가고 싶은 곳"(wish) 전체와 별개로 이름·메모를 붙인 저장 목록을 만들고, 이미 저장한 가게를 골라 담고 뺀다. 목록의 이름·메모를 고치거나 목록을 지울 수 있다. 본인 목록만 다룰 수 있고, 다른 회원의 목록은 존재 자체를 드러내지 않는다. |
| 연결 API | [API-MYP-013](../../apis/myp/API-MYP-013.md), [API-MYP-014](../../apis/myp/API-MYP-014.md), [API-MYP-015](../../apis/myp/API-MYP-015.md), [API-MYP-016](../../apis/myp/API-MYP-016.md), [API-MYP-017](../../apis/myp/API-MYP-017.md), [API-MYP-018](../../apis/myp/API-MYP-018.md), [API-MYP-019](../../apis/myp/API-MYP-019.md) |

## 실행 조건
- 시작 조건: 회원이 저장 화면에서 "새 목록 만들기"를 누르거나, 목록 상세에서 가게를 담고 빼거나 목록을 고치고 지운다.
- 업무 입력: 목록 만들기·수정 시 name(1~30자)·memo(최대 200자), 경로의 listId·storeId, 상세 조회 시 categoryId·keyword·page·size
- 선행 조건: 로그인 상태. 목록은 로그인 회원의 것이다. 가게를 담으려면 그 가게가 로그인 회원의 wish로 저장되어 있다([FUNC-MYP-001](FUNC-MYP-001.md)).
- 종료 조건: 만들기는 wish_list 행 1건 생성, 담기는 wish_list_item 행 생성, 빼기·삭제는 해당 행 삭제.

## 기본 처리 흐름
**목록 만들기**

1. name, memo를 앞뒤 공백 제거 후 검증한다(name 1~30자 필수, memo 최대 200자, 빈 memo는 null).
2. `INSERT INTO wish_list(member_id, name, memo)`. `UNIQUE(member_id, name)` 위반이면 WISH_LIST_NAME_DUPLICATE.
3. 만든 목록을 {listId, name, memo, storeCount:0, createdAt, updatedAt}로 반환한다.

**목록 조회**

1. 로그인 회원의 wish_list를 `wish_list_item`과 `LEFT JOIN ... GROUP BY`로 한 번에 읽어 가게 수를 센다.
2. 목록 카드의 대표 사진(thumbnails)은 목록에 담은 가게별 최신 공개 리뷰 사진 1장을 한 번에 읽어(`ROW_NUMBER()`) 목록당 최대 4장으로 자른다.
3. "전체 저장" 개수(totalWishCount)는 `wish`에서 내 행 수를 센다(읽기만). 대표 사진(totalThumbnails)은 저장한 가게를 저장 최신순으로 보고 가게별 최신 공개 리뷰 사진 1장씩 최대 4장을 읽는다.
4. createdAt 내림차순, 같으면 listId 내림차순으로 반환한다.

**목록 상세**

1. `WHERE id = ? AND member_id = ?`로 목록을 확인한다. 없으면 WISH_LIST_NOT_FOUND.
2. wish_list_item ⋈ wish ⋈ store ⋈ category ⋈ region ⋈ store_score(LEFT) ⋈ review_photo(LEFT, 최신 1장)를 조회한다. categoryId가 있으면 `store.category_id = categoryId`, keyword가 있으면 `store.name`에 부분 일치(`%`·`_` 이스케이프). addedAt 내림차순, 같으면 wishId 내림차순. page는 0부터.
3. 목록에 담긴 전체 가게 수(storeCount)는 필터와 무관하게 센다.
4. 가게 항목은 지도용 간소판(storeId, name, categoryName, regionName, areaName, roadAddress, lat, lng, weightedScore, thumbnailUrl, status, wishId, reason, addedAt)으로 반환한다. 좌표·평점·썸네일이 없으면 null.

**이름·메모 수정**

1. name, memo 중 보낸 필드만 검증한다. 둘 다 없으면 INVALID_INPUT.
2. 이름이 바뀌면 내 다른 목록과 겹치는지 확인한다(자기 자신 제외). `UPDATE wish_list ... WHERE id = ? AND member_id = ?`, 0행이면 WISH_LIST_NOT_FOUND.

**목록 삭제**

1. `DELETE FROM wish_list WHERE id = ? AND member_id = ?`. 0행이면 WISH_LIST_NOT_FOUND.
2. wish_list_item은 `ON DELETE CASCADE`로 함께 지워진다. wish는 건드리지 않는다.

**가게 담기**

1. 목록 소유자를 확인한다(WISH_LIST_NOT_FOUND).
2. `wish WHERE member_id = 로그인 회원 AND store_id = ?`로 wishId를 찾는다. 없으면 WISH_NOT_FOUND.
3. `INSERT IGNORE INTO wish_list_item(list_id, wish_id)`. 이미 담겨 있어도 성공.

**가게 빼기**

1. 목록 소유자를 확인한다(WISH_LIST_NOT_FOUND).
2. 해당 가게의 wish_list_item 행을 지운다. 없어도 성공.

## 대체 및 예외 흐름
| 상황 | 처리 | 에러 코드 |
| --- | --- | --- |
| name 없음·공백뿐·30자 초과, memo 200자 초과, keyword 50자 초과, 경로 값 형식 오류 | 저장하지 않음 | INVALID_INPUT |
| 같은 이름의 내 목록이 이미 있음(만들기·이름 변경) | 저장하지 않음 | WISH_LIST_NAME_DUPLICATE |
| 없는 목록 | 변경하지 않음 | WISH_LIST_NOT_FOUND |
| 다른 회원의 목록 | 존재를 숨기고 같은 응답 | WISH_LIST_NOT_FOUND |
| wish로 저장하지 않은 가게(없는 가게 포함)를 담음 | 담지 않음 | WISH_NOT_FOUND |
| 이미 담긴 가게를 다시 담음 | 변화 없이 성공 | - |
| 담겨 있지 않은 가게를 뺌 | 변화 없이 성공 | - |
| 담긴 가게의 wish를 해제([FUNC-MYP-002](FUNC-MYP-002.md)) | wish_list_item이 CASCADE로 함께 사라짐 | - |
| 폐업 가게 | 담기·빼기·조회 모두 허용, 상태는 CLOSED로 표시 | - |
| 좌표가 없는 가게 | 목록에는 나오고 lat·lng는 null. 화면은 지도 핀을 찍지 않는다 | - |

## 데이터 및 상태 처리
- 생성: wish_list(member_id, name, memo), wish_list_item(list_id, wish_id)
- 갱신: wish_list.name, wish_list.memo (updated_at은 DB가 자동 갱신)
- 삭제: wish_list(물리 삭제), wish_list_item
- 조회(읽기 전용 조인): wish, store, category, region, store_score, review_photo. wish는 저장(store) 도메인 데이터이므로 이 기능은 읽기만 한다.
- wish_list_item은 wish.id를 참조한다. wish가 지워지면 항목도 함께 지워진다.

## 권한 및 UI 처리
- 본인만 실행한다. 소유 확인은 SQL 조건(member_id)으로 하며 요청 body로 memberId를 받지 않는다.
- 제재 중인 회원은 새 기록을 만드는 목록 만들기·가게 담기가 막힌다(MEMBER_SANCTIONED, MVP에서는 발생하지 않음). 조회·수정·삭제·빼기는 자기 기록 정리이므로 허용한다.

## 연관 기능
- 선행: [FUNC-MYP-001](FUNC-MYP-001.md) 가게 저장(wish 생성)
- 관련: [FUNC-MYP-002](FUNC-MYP-002.md) 저장 해제 시 목록 항목도 함께 사라진다.
- 결합 API:
  - 만들기: [API-MYP-013](../../apis/myp/API-MYP-013.md) (POST /api/me/wish-lists)
  - 목록 조회: [API-MYP-014](../../apis/myp/API-MYP-014.md) (GET /api/me/wish-lists)
  - 상세: [API-MYP-015](../../apis/myp/API-MYP-015.md) (GET /api/me/wish-lists/{listId})
  - 수정: [API-MYP-016](../../apis/myp/API-MYP-016.md) (PATCH /api/me/wish-lists/{listId})
  - 삭제: [API-MYP-017](../../apis/myp/API-MYP-017.md) (DELETE /api/me/wish-lists/{listId})
  - 담기: [API-MYP-018](../../apis/myp/API-MYP-018.md) (PUT /api/me/wish-lists/{listId}/stores/{storeId})
  - 빼기: [API-MYP-019](../../apis/myp/API-MYP-019.md) (DELETE /api/me/wish-lists/{listId}/stores/{storeId})
- 다른 기능의 책임:
  - wish 생성·해제·메모는 [FUNC-MYP-001](FUNC-MYP-001.md), [FUNC-MYP-002](FUNC-MYP-002.md)가 맡는다.

## 수용 기준
- AC-MYP-012-01: 이름을 붙여 목록을 만들면 storeCount 0인 목록이 반환되고 내 목록 조회에 나온다.
- AC-MYP-012-02: 내게 이미 있는 이름으로 만들거나 바꾸면 WISH_LIST_NAME_DUPLICATE이다. 다른 회원이 같은 이름을 써도 된다.
- AC-MYP-012-03: 다른 회원의 listId로 조회·수정·삭제·담기·빼기를 하면 WISH_LIST_NOT_FOUND이고 데이터는 바뀌지 않는다.
- AC-MYP-012-04: wish로 저장하지 않은 가게를 담으면 WISH_NOT_FOUND이고 담기지 않는다.
- AC-MYP-012-05: 같은 가게를 두 번 담아도 항목은 하나이고 둘 다 성공한다.
- AC-MYP-012-06: 목록을 지워도 wish는 그대로 남는다.
- AC-MYP-012-07: 목록 상세는 categoryId·keyword로 거르고 page를 0부터 센다. keyword는 가게 이름 부분 일치이며 `%`·`_`를 글자 그대로 찾는다.
- AC-MYP-012-09: 목록 상세의 storeCount는 필터와 무관한 전체 개수이고, 가게 항목은 lat·lng·weightedScore·thumbnailUrl을 포함한다(없으면 null).
- AC-MYP-012-10: 내 목록 조회는 목록마다 대표 사진을 최대 4장(thumbnails)과 totalWishCount, "전체 저장" 대표 사진 최대 4장(totalThumbnails)을 돌려준다.
- AC-MYP-012-08: 담긴 가게의 wish를 해제하면 그 가게가 모든 목록에서 사라진다.

## 제외 범위
- 목록 순서 바꾸기, 목록 공유·공개, 목록 복사
- 한 번에 여러 가게 담기
- 상세 항목의 배지(badges)·rawAvg·reviewCount(저장 목록 API-MYP-002의 storeCard 구현 때 맞춘다)
- 저장한 가게 목록의 "어느 목록에 들어 있는지" 표시(API-MYP-002 구현 이슈에서 wish_list_item을 읽어 붙인다)
- 목록 색 점, "나만 보기"(공개 설정). ERD에 없어 두지 않고 항상 비공개로 둔다.

## 비고
- 타인 목록 접근은 403이 아니라 404 WISH_LIST_NOT_FOUND로 숨긴다(공통 규약).
- wish에 없는 가게를 담을 때는 이슈 초안의 400 대신 저장 도메인 규약의 404 WISH_NOT_FOUND를 쓴다.
- 이 기능이 쓰는 wish 저장·조회 API(API-MYP-001~005)는 별도 이슈로 구현한다.
