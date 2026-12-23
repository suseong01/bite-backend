# API-COMMON-001 기본 카테고리 9종과 특화 카테고리를 트리로 조회하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/categories` |
| Method | GET |
| 도메인 | COMMON |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-COMMON-001](../../features/common/FUNC-COMMON-001.md), [FUNC-COMMON-002](../../features/common/FUNC-COMMON-002.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 기본 카테고리 9종(한식·중식·일식·양식·분식·카페·패스트푸드·주점·기타)과 각 기본 카테고리에서 허용되는 특화 카테고리를 트리로 돌려준다 |
| 쓰는 곳 | 홈 카테고리 아이콘, 가게 목록 필터, 리뷰 작성의 특화 카테고리 선택, 랭킹 음식 탭, 내 리뷰 필터 |

## Headers
없음

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 기본 카테고리 목록(9개) |

응답 `items[]` (기본 카테고리)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `categoryId` | Number | O | 카테고리 ID | `category.id` (`type=BASE`) |
| `name` | String | O | 이름 | `category.name` |
| `children` | Array | O | 이 기본 카테고리에서 허용되는 특화 카테고리 목록. 없으면 `[]` | `category.parent_id` + 추가 허용 설정 |

응답 `children[]` (특화 카테고리)

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `categoryId` | Number | O | 카테고리 ID | `category.id` (`type=SPECIALTY`) |
| `name` | String | O | 이름 | `category.name` |

정렬: 각 단계에서 `category.sort_order` 오름차순, 같으면 `categoryId` 오름차순.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "categoryId": 1, "name": "한식", "children": [ { "categoryId": 11, "name": "국밥" }, { "categoryId": 12, "name": "냉면" } ] },
      { "categoryId": 3, "name": "일식", "children": [ { "categoryId": 21, "name": "라멘" }, { "categoryId": 22, "name": "오마카세" } ] },
      { "categoryId": 9, "name": "기타", "children": [] }
    ]
  }
}
```

## 에러 응답
- 이 API만의 에러 코드는 없음 (공통 제외 코드만 발생)

## 비고
- 카테고리는 2단계(기본 → 특화)만 있다. 특화 카테고리 아래에는 하위가 없다.
- 특화 카테고리 하나를 여러 기본 카테고리에서 허용할 수 있어([FUNC-COMMON-002](../../features/common/FUNC-COMMON-002.md) 허용표), **같은 `categoryId`가 여러 기본의 `children`에 나올 수 있다.** 한 기본 안에서는 한 번만 나온다. 특화만 모아 보여 주는 화면은 `categoryId`로 중복을 제거한다.
- 랭킹·BITE 100의 "전체"(`category_id=0`)는 실제 카테고리 행이 아니므로 이 응답에 넣지 않는다. 화면이 "전체" 탭을 직접 붙인다.
- 거의 바뀌지 않아 서버는 메모리 캐시, 프론트는 앱 실행 동안 캐시한다.
