# API-AUTH-006 Refresh Token을 폐기하고 쿠키를 지워 로그아웃하는 API

| 항목 | 내용 |
| --- | --- |
| Endpoint | `/api/auth/logout` |
| Method | POST |
| 도메인 | AUTH |
| 인증 필요 | X |
| 성공 코드 | 200 OK |
| 기능 명세 | [FUNC-AUTH-005](../../features/auth/FUNC-AUTH-005.md) |

## 기능
| 항목 | 내용 |
| --- | --- |
| 기능 | 요청에 담긴 Refresh Token을 서버에서 폐기하고 쿠키를 지운다. 토큰이 없거나 이미 만료·폐기됐어도 성공으로 처리한다. 프론트는 메모리의 Access Token을 지우고 홈으로 이동한다 |
| 쓰는 곳 | MY 화면(S09) 하단의 작은 텍스트 링크 "로그아웃" |

## Headers
| 이름 | 값 | 필수 | 설명 |
| --- | --- | --- | --- |
| Cookie | `refreshToken={REFRESH_TOKEN}` | X | 있으면 해당 토큰을 폐기한다(`withCredentials: true`) |

## Request
### Path / Query Parameter
없음

### Body
없음

## Response
### 응답 필드
없음 (`data: null`). 응답 헤더 `Set-Cookie: refreshToken=; Path=/api/auth; Max-Age=0`로 쿠키를 지운다. DB에서는 해당 `refresh_token.revoked_at`을 기록한다.

### 예시
```json
{
  "success": true,
  "code": null,
  "message": null,
  "data": null
}
```

## 에러 응답
- 없음 (공통 제외 코드만 발생)

## 비고
- Access Token이 이미 만료된 상태에서도 로그아웃할 수 있어야 하므로 `Authorization` 헤더를 요구하지 않는다. 쿠키만으로 동작하므로 공통 문서의 CSRF 규칙(`SameSite=Lax`, `Path=/api/auth`)을 따른다.
- 이 기기의 Refresh만 폐기한다. 다른 기기의 로그인은 유지된다(전체 로그아웃은 범위 밖).
- Access Token은 무상태 JWT라 서버가 즉시 무효화하지 못하고 최대 30분까지 유효하다. 짧은 유효 시간으로 위험을 줄인다.
