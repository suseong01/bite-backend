# API-AUTH-010 닉네임을 변경하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/me` |
| Method | PATCH |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-009](../../features/auth/FUNC-AUTH-009.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 로그인한 본인의 닉네임을 바꾼다. 비밀번호 변경·설정은 [API-AUTH-011](API-AUTH-011.md), 프로필 사진은 [API-AUTH-015](API-AUTH-015.md)·[API-AUTH-016](API-AUTH-016.md)이 따로 한다 |
| 쓰는 곳 | MY 회원 정보 수정 화면(S09) "저장" 버튼 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰 |
| Content-Type | `application/json` | O | 요청 본문 형식 |

## Request
### Path / Query Parameter
없음

### Body
| 필드 | 타입 | 필수 | 제약 | 설명 |
| --- | --- | --- | --- | --- |
| `nickname` | String | O | 앞뒤 공백 제거 후 2~30자, `탈퇴회원_`로 시작 불가 | 새 닉네임 |

예시

```json
{
  "nickname": "국밥러버"
}
```

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 필수 | 설명 | ERD |
| --- | --- | --- | --- | --- |
| `memberId` | Number | O | 회원 ID | `member.id` |
| `nickname` | String | O | 저장된 닉네임 | `member.nickname` |

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "memberId": 7,
    "nickname": "국밥러버"
  }
}
```

## 에러 응답
- `INVALID_INPUT`: 닉네임 누락, 길이 오류
- `NICKNAME_DUPLICATE`: 다른 회원이 사용 중인 닉네임

## 비고
- 지금 닉네임과 같은 값을 보내면 아무것도 바꾸지 않고 성공으로 응답한다.
- 닉네임은 리뷰 카드·팔로우 목록 등에서 조회 시점 값으로 보이므로 바꾸면 과거 리뷰에도 새 닉네임이 보인다.
- 부분 수정이라 PATCH를 쓴다. 지금은 닉네임만 바꿀 수 있다.
