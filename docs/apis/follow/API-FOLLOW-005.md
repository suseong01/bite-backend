# API-FOLLOW-005 닉네임으로 전체 사용자를 검색하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/members` |
| Method | GET |
| 도메인 | FOLLOW |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-FOLLOW-005](../../features/follow/FUNC-FOLLOW-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 닉네임 부분 일치로 전체 회원을 검색한다(팔로우 여부와 무관). 본인과 탈퇴 회원은 빠지고, 결과에서 바로 팔로우·언팔로우할 수 있도록 `followedByMe`를 함께 준다 |
| 쓰는 곳 | 팔로우 목록 화면(S14) 상단 검색칸 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 필수 |

## Request
### Path / Query Parameter
| 이름 | 위치 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- | --- |
| `nickname` | Query | String | O | 앞뒤 공백 제거 후 1~30자 | 검색어(부분 일치) |
| `page` | Query | Number | X | 0 이상, 기본 0 | 페이지 번호 |
| `size` | Query | Number | X | 1~50, 기본 20 | 페이지 크기 |

예시

```javascript
GET /api/members?nickname=%EB%9D%BC%EB%A9%98&page=0&size=20
Authorization: Bearer eyJhbGciOi...
```

### Body
없음

## Response
### 응답 필드
응답 `data` (공통 문서 2.3 페이지 응답)

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `items` | Array | 회원 요약 `{ memberId, nickname, profileImageUrl, reviewCount, followedByMe, isMe }`([API-FOLLOW-003](API-FOLLOW-003.md)과 같은 구조, 여기서는 `isMe`가 항상 `false`). 정렬은 비고 참고. 없으면 `[]` | `member` |
| `page` | Number | 현재 페이지 | - |
| `size` | Number | 요청 크기 | - |
| `totalCount` | Number | 검색 결과 수 | - |
| `hasNext` | Boolean | 다음 페이지 여부 | - |

### 예시
"라멘" 검색

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [
      { "memberId": 44, "nickname": "라멘", "profileImageUrl": null, "reviewCount": 2, "followedByMe": false, "isMe": false },
      { "memberId": 7, "nickname": "라멘장인", "profileImageUrl": "https://cdn.bite.example/profiles/7/5b1f.webp", "reviewCount": 32, "followedByMe": true, "isMe": false },
      { "memberId": 90, "nickname": "홍대라멘러버", "profileImageUrl": null, "reviewCount": 11, "followedByMe": false, "isMe": false }
    ],
    "page": 0,
    "size": 20,
    "totalCount": 3,
    "hasNext": false
  }
}
```

결과 없음

```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "items": [],
    "page": 0,
    "size": 20,
    "totalCount": 0,
    "hasNext": false
  }
}
```

## 에러 응답
- `INVALID_INPUT`: `nickname` 누락·공백만 있음·30자 초과, `page`·`size` 범위 오류

## 비고
- 조건: `member.status='ACTIVE' AND member.id <> 나 AND nickname LIKE '%검색어%'`. 검색어의 `%`, `_`, `\`는 이스케이프한다.
- 정렬: 완전 일치 → 앞부분 일치 → 그 외, 같은 그룹 안에서는 닉네임 오름차순, 같으면 회원 ID 내림차순. `sort` 파라미터는 받지 않는다.
- 탈퇴 회원 닉네임은 익명 값으로 바뀌어 있고 상태 조건으로도 빠진다.
- 화면은 입력 후 300ms 디바운스로 호출한다(프론트).
