# API 공통 규약

> 모든 API에 적용하는 규칙이다. API마다 다른 내용은 `docs/apis/<도메인>/API-<도메인>-<번호>.md`에 있다.
> 도메인 전용 에러 코드는 `docs/apis/<도메인>/error-codes.md`에 있다.

## 요청
- 모든 경로는 `/api`로 시작한다 (예: `/api/me`). 예외는 아래 "예외 경로"의 구글 로그인 시작·콜백뿐이다.
- 인증: JWT. 로그인하면 Access Token(유효 30분)을 응답 `data`로, Refresh Token(유효 14일)을 HttpOnly 쿠키로 받는다. 인증이 필요한 API는 `Authorization: Bearer {accessToken}` 헤더를 보낸다. 서버는 Refresh Token 원문 대신 SHA-256 해시만 DB(`refresh_token`)에 저장한다.
- 토큰 재발급: Access가 만료되면 `401 TOKEN_EXPIRED`가 오고, 프론트(axios 인터셉터)가 `POST /api/auth/refresh`로 새 Access를 받아 원래 요청을 한 번 다시 보낸다. 재발급할 때마다 Refresh도 새로 발급하고(회전) 이전 것은 폐기한다.
- 프론트엔드 호출: Access Token은 Pinia 메모리에만 보관한다(localStorage 금지). Refresh 쿠키를 쓰는 API(`/api/auth/*`)만 `withCredentials: true`로 호출한다.
- CSRF: 인증을 쿠키가 아니라 `Authorization` 헤더로 하므로 일반 API에는 CSRF 토큰을 쓰지 않는다. 쿠키만으로 동작하는 `/api/auth/refresh`, `/api/auth/logout`은 Refresh 쿠키를 `SameSite=Lax`, `Path=/api/auth`로 제한해 막는다. 탈퇴 재인증 쿠키 `bite_reauth`(유효 5분, HttpOnly)도 같은 `SameSite=Lax`, `Path=/api/auth`로 제한하고, Bearer 인증이 함께 필요한 `POST /api/auth/reauth/token`에서만 읽는다.
- 요청 본문: JSON(UTF-8), `Content-Type: application/json`. 사진 업로드만 `multipart/form-data`.
- 필드·쿼리 파라미터 이름: camelCase (`storeId`, `createdAt`).
- 날짜 파라미터: `yyyy-MM-dd`. 틀리면 `INVALID_DATE_FORMAT`.
- 페이징: 목록은 `page`(0부터, 기본 0), `size`(1~50, 기본 20). 응답은 아래 "페이지 응답". 홈 실시간 리뷰 띠만 `after`(마지막 리뷰 ID) 커서 방식이다.
- 정렬: `sort=필드,방향` (예: `sort=weightedScore,desc`). API마다 허용 필드를 정하고, 그 외는 `INVALID_SORT`. 값이 같으면 `id` 내림차순으로 한 번 더 정렬한다.
- 별점: 입력은 `1.0`~`5.0`, 0.1 단위(소수 한 자리). 범위·단위가 틀리면 `INVALID_INPUT`.

### 예외 경로
| 경로 | 다른 점 |
| --- | --- |
| 구글 로그인 시작 `/oauth2/authorization/google`, 콜백 `/login/oauth2/code/google` | Spring Security 기본 경로를 그대로 쓴다. `/api`로 시작하지 않고 JSON 대신 `302`로 화면을 이동한다. 로그인 성공 시 Refresh 쿠키를 심고 화면(`/oauth/callback`)으로 보낸 뒤, 화면이 `POST /api/auth/refresh`로 Access를 받는다(URL에 토큰을 싣지 않음). 실패 코드와 처리는 `docs/apis/auth/error-codes.md`를 따른다. |

### ID·시각 형식
| 항목 | 형식 | 예시 |
| --- | --- | --- |
| ID (`memberId`, `storeId`, `reviewId` 등) | DB PK(`bigint`)를 숫자로. 카테고리·지역·테마 ID는 `int` | `101` |
| 시각 | ISO 8601 + 오프셋(한국 시간 `+09:00`), Java `OffsetDateTime` | `"2026-12-06T16:10:02+09:00"` |
| 날짜 | `yyyy-MM-dd`, Java `LocalDate` | `"2026-12-06"` |
| 별점(`rating`) | 숫자, 0.1 단위 | `4.5` |
| 계산 점수(`weightedScore`) | 숫자, 소수 셋째 자리까지 보낸다. 화면에서 반올림해 표시한다 | `4.312` |
| 내 평균(`myAvg`) | 숫자, 소수 둘째 자리 | `3.54` |
| 위도·경도 | 숫자(WGS84), 소수 7자리까지 | `37.5563000` |
| 이미지 | 응답에는 전체 URL을 준다. DB에는 S3 파일 경로(키)만 저장하고 응답할 때 도메인을 붙인다 | `"https://.../reviews/880/1.webp"` |

- 화면 간에 넘기는 ID는 받은 PK 값을 그대로 넘긴다 (예: 랭킹에서 가게 상세로 `storeId: 1024`).
- 탈퇴 회원: `member` 행은 남기고 `status=WITHDRAWN`, 닉네임은 `탈퇴회원_{id}`, 이메일은 익명 값, 프로필 사진은 `null`로 바뀐다. 탈퇴 회원의 리뷰·팔로우는 공개 조회와 배치 계산에서 빠지고, 회원 ID로 조회하면 `MEMBER_NOT_FOUND`다. 관리자 화면처럼 이력을 보여 주는 곳에는 익명 닉네임(`"탈퇴회원_17"`)이 그대로 나온다.

## 응답
- 성공·에러 모두 `success`, `code`, `message`, `data` 네 필드로 감싼다. 구글 OAuth 리다이렉트만 제외한다.
- 값이 없는 필드도 빼지 않고 `null`로 보낸다. 빈 목록은 `[]`.
- 성공: HTTP `200`, `success: true`, `code`·`message`는 `null`. 삭제, 로그아웃, 팔로우처럼 돌려줄 데이터가 없으면 `data: null`. 리다이렉트는 구글 OAuth의 `302 Found` 하나만 쓴다(성공·실패 모두).
- 에러: `success: false`, `code`는 에러 코드, `message`는 에러 코드 표의 메시지, `data: null`.

```json
{ "success": false, "code": "INVALID_DATE_FORMAT", "message": "날짜 형식이 올바르지 않습니다.", "data": null }
```

### 여러 API에서 같이 쓰는 객체
페이지 응답 `data`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `items` | Array | O | 목록. 결과가 없으면 `[]` |
| `page` | Number | O | 현재 페이지 번호 (0부터) |
| `size` | Number | O | 요청한 한 페이지 개수 |
| `totalCount` | Number | O | 조건에 맞는 전체 개수 |
| `hasNext` | Boolean | O | 다음 페이지가 있는지 |

가게 카드(`storeCard`): 가게 목록·랭킹·테마·선정 명단·내 맛집에서 같이 쓴다

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `storeId` | Number | O | 가게 식별자 | `store.id` |
| `name` | String | O | 가게 이름 | `store.name` |
| `categoryName` | String | O | 기본 카테고리 이름 (한식 · 중식 · 일식 · 양식 · 분식 · 카페 · 패스트푸드 · 주점 · 기타) | `category.name` |
| `specialtyName` | String | X | 특화 카테고리 이름(라멘 등). 없으면 `null` | `category.name` |
| `regionName` | String | O | 지역 이름. 서울은 가게가 속한 구, 그 외는 가게가 속한 시군구의 상위 시도(예: 해운대구 → 부산광역시, 수원시 → 경기도) | `region.name` (서울은 `store.region_id`의 행, 그 외는 그 행의 `parent_id`가 가리키는 시도 행) |
| `areaName` | String | X | 동네 이름([FUNC-COMMON-004](../features/common/FUNC-COMMON-004.md)). 뽑지 못하면 `null`이고 화면은 `regionName`을 보여 준다 | `store.jibun_address`, `store.road_address` |
| `roadAddress` | String | X | 도로명 주소 | `store.road_address` |
| `thumbnailUrl` | String | X | 대표 사진 전체 URL. 가게의 공개(VISIBLE) 리뷰에 붙은 사진 중 가장 최근 것(DB의 키에 도메인을 붙인다), 없으면 TourAPI 대표사진([FUNC-STORE-008](../features/store/FUNC-STORE-008.md)), 둘 다 없으면 `null` | `review_photo.image_key`, `store.image_url` |
| `thumbnailSource` | String (Enum) | X | `thumbnailUrl`의 출처. `REVIEW`, `TOUR_API`. `thumbnailUrl`이 `null`이면 `null`. `TOUR_API`면 화면에 "사진 출처: 한국관광공사"를 표기한다 | - |
| `weightedScore` | Number | X | 가중 평점. 반영 리뷰 5건 미만이면 가중하지 않은 별점 평균 값(리뷰를 쓰면 바로 반영). 리뷰가 없으면 `null` | `store_score.weighted_score` |
| `reviewCount` | Number | O | 리뷰 수 | `store_score.review_count` |
| `status` | String (Enum) | O | `OPEN`, `SUSPENDED`(휴업), `CLOSED` | `store.status` |
| `badges` | Object | O | 랭킹·BITE 100·수상 뱃지. 아래 표 | `ranking`, `bite100_award`, `store_award` |

- 가게 상태: `OPEN`(영업), `SUSPENDED`(휴업, 공공데이터 영업상태코드 02), `CLOSED`(폐업). 명세의 "영업 중 가게"는 폐업이 아닌 가게(`OPEN`·`SUSPENDED`)를 뜻한다. 휴업 가게는 탐색·랭킹·리뷰·찜에서 영업 가게와 같게 다루고, 화면은 `status`로 "휴업 중"만 표시한다.

`badges`

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `ranking` | Object \| null | O | `{ regionName, categoryName, rank }`. 가장 최근 실시간 랭킹(REALTIME) Top100에 든 모든 지역·분야 조합 중 가장 높은 순위 하나. 같은 순위면 범위가 넓은 쪽(전국 > 시도 > 구, 전체 > 분야). Top100 밖이면 `null` |
| `bite100` | Array | O | `{ year, regionName, categoryName, consecutiveYears }`. 가장 최근 선정 연도에 받은 선정만, 범위가 넓은 순서로. 그 연도에 선정되지 않았으면 `[]` |
| `awards` | Array | O | 수상 태그 `{ awardType, grade, awardYear }` (`awardType`: `MICHELIN`, `BLUE_RIBBON`). 없으면 `[]` |

리뷰 카드(`reviewCard`): 가게별 리뷰·피드·내 리뷰·북마크에서 같이 쓴다

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `reviewId` | Number | O | 리뷰 식별자 | `review.id` |
| `rating` | Number | O | 별점 (1.0~5.0, 0.1 단위) | `review.rating` |
| `content` | String | O | 본문 (1000자 이하) | `review.content` |
| `menus` | Array<String> | O | 리뷰어가 적은 먹은 메뉴. 없으면 `[]` | `review_menu.menu_name` |
| `photos` | Array<Object> | O | `{ photoId, url, sortOrder }`, 최대 10장. 없으면 `[]` | `review_photo` |
| `createdAt` | String (DateTime) | O | 작성 시각 | `review.created_at` |
| `reviewer` | Object | O | `{ memberId, nickname, profileImageUrl, expertCategories }`(`profileImageUrl`은 없으면 `null`). `expertCategories`는 리뷰어가 많이 쓴 분야 이름 목록(없으면 `[]`) | `member`, `reviewer_expertise` |
| `store` | Object | O | `{ storeId, name }` | `store` |

## 공통 처리
모든 API의 앞뒤에서 Spring Boot의 필터·예외 처리로 실행한다.

| 처리 | 하는 일 |
| --- | --- |
| 인증 확인 | `Authorization` 헤더의 Access Token 서명·만료를 확인하고 회원 ID와 권한(`USER`, `ADMIN`)을 요청에 담는다. 토큰이 없거나 틀리면 `UNAUTHORIZED`, 만료면 `TOKEN_EXPIRED`. 로그인 없이 쓸 수 있는 API(인증 필요 X)는 토큰이 없어도 통과하고, 토큰이 있으면 내 상태(저장·리뷰·북마크 등)를 함께 내려준다 |
| 권한 확인 | `/api/admin/**`는 `ADMIN`만 허용. 아니면 `FORBIDDEN` |
| 제재 확인 | 글·기록을 쓰는 API에서 제재 중인 회원을 `MEMBER_SANCTIONED`로 막는다. 회원 제재([FUNC-ADMIN-003](../features/admin/FUNC-ADMIN-003.md))는 확장 기능이라 MVP에서는 제재 행이 없어 항상 통과한다 |
| 본인 확인 | 인증된 회원 ID를 각 API에 넘긴다. 각 API는 이 ID로 소유권을 확인하고, 타인의 비공개 데이터는 `<대상>_NOT_FOUND`로 응답한다. 요청 body로 memberId를 받지 않는다 |
| 정렬 확인 | `sort` 값을 허용 목록(예: `weightedScore` → `store_score.weighted_score`)으로만 SQL에 넣는다. MyBatis `${}`에 사용자 입력을 그대로 쓰지 않는다 |

## 에러 처리 구조
- 에러 응답은 `@RestControllerAdvice` 한 곳에서만 만든다. 다른 곳은 예외를 던지거나 넘기기만 한다.
- 컨트롤러·서비스: 예외를 던지면 `@RestControllerAdvice`가 바로 처리한다.
- 없는 경로·지원하지 않는 메서드(`NoResourceFoundException`, `HttpRequestMethodNotSupportedException`): `API_NOT_FOUND` 404. 405는 쓰지 않는다.
- Spring Security 401(`AuthenticationEntryPoint`)·403(`AccessDeniedHandler`)과 직접 만든 JWT 필터의 예외(토큰 만료·위조, 제재 확인): 컨트롤러보다 앞(필터)에서 생기므로 `HandlerExceptionResolver`로 넘겨 `@RestControllerAdvice`가 처리한다.
- 처리하지 못한 예외는 `INTERNAL_SERVER_ERROR`. DB·S3 등 내부 저장소 장애는 `SERVICE_UNAVAILABLE`.
- 구글 OAuth 실패는 서버에 설정된 로그인 화면으로 `302 Found` 이동하고 `errorCode` 쿼리 파라미터로 에러 코드를 전달한다. 원본 구글 오류 설명·인가 코드·토큰은 전달하지 않는다.
- 에러 응답에 코드·토큰·타인 정보를 넣지 않는다.

## 에러 코드 규칙
- 이름은 대문자와 `_`만 쓴다.
  - 대상이 없음: `<대상>_NOT_FOUND` (예: `STORE_NOT_FOUND`)
  - 입력 값 오류: `INVALID_<대상>` (예: `INVALID_DATE_FORMAT`)
  - 중복: `<대상>_DUPLICATE` 또는 `<대상>_ALREADY_EXISTS`
  - 그 밖: 상황 그대로 (예: `STORE_CLOSED`, `LOCATION_NOT_VERIFIED`)
- 다른 사용자의 비공개 데이터(내 맛집 기록, 내 정보, 내 신고 등)에 접근하면 `<대상>_NOT_FOUND` 404로 응답한다. `403`을 보내면 해당 ID의 데이터가 있다는 사실이 드러나기 때문이다.
- 예외: 누구나 볼 수 있는 리뷰를 다른 사람이 수정·삭제하면 숨길 이유가 없어 `403 FORBIDDEN`으로 응답한다.
- 이미 정한 코드의 의미는 바꾸지 않는다. 의미가 다르면 새 코드를 만든다.
- 에러 코드 표(이 파일과 `docs/apis/<도메인>/error-codes.md`)에 없는 코드는 쓰지 않는다. 새 코드가 필요하면 표에 먼저 추가한 다음 API 명세에 적는다.
- 코드를 추가·변경할 때는 표와 Java enum을 같은 PR에서 함께 고친다.
  - 공통 코드: 이 파일의 표 ↔ `global/exception/GlobalErrorCode`
  - 도메인 코드: `docs/apis/<도메인>/error-codes.md` ↔ `<도메인>/exception/<Domain>ErrorCode`
- API 명세에는 그 API에서 나는 에러 코드 이름만 적는다(HTTP 상태, 메시지, 발생 상황은 표에서만 관리). 아래 공통 코드는 API 명세에 적지 않아도 해당 API에서 발생한다.
  - 인증이 필요한 API: `UNAUTHORIZED`, `TOKEN_EXPIRED`, `MEMBER_SANCTIONED`(제재 중인 회원이 글·기록을 쓰는 API에만 적음)
  - 관리자 API: `FORBIDDEN`
  - 모든 API: `SERVICE_UNAVAILABLE`, `INTERNAL_SERVER_ERROR`
  - 없는 경로·메서드: `API_NOT_FOUND`

### 공통 에러 코드 (`GlobalErrorCode`)
| 코드 | HTTP | 메시지 | 언제 |
| --- | --- | --- | --- |
| `INVALID_INPUT` | 400 | 요청 값이 올바르지 않습니다. | 필수값 누락, 형식 오류 등 도메인 전용 코드가 없는 입력 오류. 별점 범위·단위, 본문 1000자 초과 포함 |
| `INVALID_DATE_FORMAT` | 400 | 날짜 형식이 올바르지 않습니다. | 날짜가 `yyyy-MM-dd` 형식이 아님 |
| `INVALID_SORT` | 400 | 정렬 기준이 올바르지 않습니다. | 허용하지 않는 `sort` 필드 |
| `UNAUTHORIZED` | 401 | 로그인이 필요합니다. | Access Token이 없거나 위조됨. 인증 필요 API 공통 |
| `TOKEN_EXPIRED` | 401 | 로그인이 만료되었습니다. | Access Token 만료. 프론트가 재발급 후 재시도한다. 인증 필요 API 공통 |
| `MEMBER_SANCTIONED` | 403 | 이용이 제한된 계정입니다. | 제재 기간 중인 회원의 쓰기 요청(로그인·조회는 허용). 회원 제재([FUNC-ADMIN-003](../features/admin/FUNC-ADMIN-003.md))는 확장 기능이라 MVP에서는 발생하지 않음 |
| `FORBIDDEN` | 403 | 권한이 없습니다. | 관리자가 아닌 회원이 관리자 API 호출, 타인 리뷰 수정·삭제 |
| `API_NOT_FOUND` | 404 | 존재하지 않는 API입니다. | 없는 경로, 또는 지원하지 않는 메서드. 405는 쓰지 않고 404로 응답 |
| `FILE_TOO_LARGE` | 413 | 사진은 장당 10MB 이하여야 합니다. | 사진 1장이 10MB 초과 |
| `UNSUPPORTED_FILE_TYPE` | 415 | jpg, png, webp 파일만 올릴 수 있습니다. | 허용하지 않는 파일 형식 |
| `INTERNAL_SERVER_ERROR` | 500 | 일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요. | 처리되지 않은 서버 예외 |
| `EXTERNAL_API_ERROR` | 502 | 외부 서비스에 연결하지 못했습니다. 잠시 후 다시 시도해주세요. | 구글 인증 서버 등 외부 서비스 오류 |
| `SERVICE_UNAVAILABLE` | 503 | 일시적으로 서비스를 이용할 수 없습니다. 잠시 후 다시 시도해주세요. | DB·S3 등 내부 저장소 장애 |

## 공통 API
화면 여러 곳에서 선택지로 쓰는 목록이다.

| API ID | 이름 | 쓰는 곳 |
| --- | --- | --- |
| [API-COMMON-001](common/API-COMMON-001.md) | 카테고리 목록 (`GET /api/categories`) | 홈 아이콘 메뉴, 목록 필터, 리뷰 작성, 랭킹 탭 |
| [API-COMMON-002](common/API-COMMON-002.md) | 지역 목록 (`GET /api/regions`) | 지역 필터, 랭킹 지역 탭, 내 리뷰 지도 |
