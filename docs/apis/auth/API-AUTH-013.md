# API-AUTH-013 구글 재로그인 결과를 5분짜리 1회용 재인증 토큰으로 바꿔 받는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/auth/reauth/token` |
| Method | POST |
| 도메인 | AUTH |
| 인증 필요 | O |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-011](../../features/auth/FUNC-AUTH-011.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 구글 재인증 결과(`bite_reauth` 쿠키)가 지금 로그인한 회원 본인의 구글 계정인지 확인하고, 탈퇴에만 쓸 수 있는 5분짜리 재인증 토큰으로 바꿔 준다 |
| 쓰는 곳 | 프론트 `/oauth/reauth-callback` 화면이 열리자마자 호출. 받은 토큰으로 바로 탈퇴([API-AUTH-014](API-AUTH-014.md))를 요청한다 |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Authorization | `Bearer {accessToken}` | O | 로그인 토큰. 재인증 대상 회원을 정한다 |
| Cookie | `bite_reauth=...` | O | [API-AUTH-012](API-AUTH-012.md) 콜백이 심은 쿠키. `Path=/api/auth`라 브라우저가 자동으로 싣는다 (`credentials: 'include'`) |

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
응답 `data`

| 필드 | 타입 | 설명 | ERD |
| --- | --- | --- | --- |
| `reauthToken` | String | 서버 서명 토큰. 담긴 값: `memberId`, `purpose=WITHDRAW`, 만료 시각 | 저장하지 않음 |
| `expiresIn` | Number | 남은 유효 시간(초). 항상 `300` | - |

성공하면 `bite_reauth` 쿠키를 지운다(`Max-Age=0`, 같은 Path).

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": {
    "reauthToken": "eyJhbGciOiJIUzI1NiJ9.eyJtZW1iZXJJZCI6NDIsInB1cnBvc2UiOiJXSVRIRFJBVyJ9.xxxx",
    "expiresIn": 300
  }
}
```

## 에러 응답
- `REAUTH_REQUIRED`: 쿠키가 없음, 서명이 틀림, 5분이 지남, `purpose`가 `reauth`가 아님, 쿠키의 구글 `sub`로 찾은 `social_account(provider=GOOGLE)`가 없거나 그 `member_id`가 로그인 회원과 다름

## 비고
- 처리 순서: ① Access Token으로 회원 확인 → ② 쿠키 서명·만료·`purpose` 검증 → ③ `social_account`에서 `provider=GOOGLE`, `provider_user_id=sub` 조회 → ④ `member_id` 일치 확인 → ⑤ 쿠키 삭제 후 토큰 발급.
- 실패해도 쿠키를 지운다. 다시 시도하려면 구글 재인증부터 다시 한다.
- 재인증 토큰은 DB에 저장하지 않는다. 탈퇴가 성공하면 회원이 `WITHDRAWN`이 되어 같은 토큰을 다시 쓸 수 없으므로 따로 1회용 처리를 하지 않는다.
- 토큰은 Access Token과 다른 서명 키 또는 `purpose` 값으로 구분해, Access Token 자리에 쓰일 수 없게 한다.
- 비밀번호가 있는 회원도 이 API를 쓸 수 있지만, 화면은 비밀번호 재입력을 기본으로 보여 준다.
