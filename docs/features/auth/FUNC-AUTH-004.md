# FUNC-AUTH-004 토큰 재발급

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 자동 처리 |
| 실행 주체 | 회원 |
| 기능 목적 | Refresh Token 쿠키로 새 Access Token을 발급하고 Refresh Token도 새로 바꾼다(회전). 사용자가 다시 로그인하지 않아도 최대 14일 동안 로그인 상태를 이어 가게 하고, 탈취된 Refresh Token의 재사용을 막는다. |
| 연결 API | [API-AUTH-005](../../apis/auth/API-AUTH-005.md) |

## 실행 조건
- 시작 조건: ① API가 `401 TOKEN_EXPIRED`를 돌려줄 때 axios 인터셉터가 자동 호출, ② 새로고침 등으로 메모리의 Access Token이 없을 때 앱 시작 시 호출, ③ 구글 로그인 직후 `/oauth/callback` 화면에서 호출
- 업무 입력: `refreshToken` 쿠키(브라우저가 자동 전송)
- 선행 조건: [FUNC-AUTH-003](FUNC-AUTH-003.md) 또는 [FUNC-AUTH-006](FUNC-AUTH-006.md)로 Refresh 쿠키를 받은 상태
- 종료 조건: 새 Access Token과 새 Refresh 쿠키를 받거나, 재로그인이 필요하다는 오류를 받는다.

## 기본 처리 흐름
1. 쿠키의 Refresh 원문을 SHA-256으로 해시해 `refresh_token.token_hash`로 찾는다.
2. 행이 있고 `revoked_at IS NULL`, `expires_at > 현재`인지 확인한다.
3. 회원이 `ACTIVE`인지, 제재 중이 아닌지 확인한다.
4. 사용한 행에 `revoked_at`을 기록하고, 새 Refresh 행(만료 14일)을 추가한다. 두 작업은 한 트랜잭션이다.
5. 새 Access Token(30분)과 회원 요약을 돌려주고 새 Refresh 쿠키를 심는다.
6. 인터셉터가 호출한 경우 원래 요청을 새 토큰으로 1회 다시 보낸다.

## 대체 및 예외 흐름
- 재로그인 필요: 쿠키 없음, 해시 없음, 만료, 탈퇴 회원은 `REFRESH_EXPIRED`. 프론트는 메모리 토큰을 지우고 비회원 상태로 바꾼다. 로그인이 필요한 화면이면 로그인 화면으로 보낸다.
- 탈취 의심: 이미 `revoked_at`이 있는 Refresh가 다시 오면, 그 회원의 유효한 Refresh를 모두 폐기하고 `REFRESH_EXPIRED`를 준다.
- 제재 중: `MEMBER_SANCTIONED`. 사용한 Refresh를 폐기하고 새로 발급하지 않는다.
- 동시 요청: 같은 Refresh로 두 요청이 겹치면 4단계에서 먼저 폐기한 요청만 성공한다. 프론트는 진행 중인 재발급 요청을 공유해 한 번만 보낸다.
- 재시도 후에도 401: 원래 요청을 다시 보내지 않고 오류를 그대로 보여 준다(무한 반복 방지).

## 데이터 및 상태 처리
- 조회: `refresh_token`, `member`, `member_sanction`
- 변경: 사용한 `refresh_token.revoked_at` 기록, 새 행 추가
- 만료·폐기된 행 정리는 배치로 한다(보관 기간은 비고).

## 권한 및 UI 처리
- Authorization 헤더 없이 쿠키만으로 호출한다. 쿠키 Path가 `/api/auth`라 이 경로에만 실린다.
- 사용자에게 보이는 화면 변화는 없다. 실패했을 때만 로그인 상태가 풀린다.

## 연관 기능
- 선행: [FUNC-AUTH-003](FUNC-AUTH-003.md) 자체 로그인, [FUNC-AUTH-006](FUNC-AUTH-006.md) 구글 로그인
- 후행: [FUNC-AUTH-005](FUNC-AUTH-005.md) 로그아웃
- 다른 기능의 책임:
  - Access Token 만료 판정과 `TOKEN_EXPIRED` 응답: [FUNC-AUTH-012](FUNC-AUTH-012.md)

## 수용 기준
- AC-AUTH-004-01: 유효한 Refresh로 요청하면 새 Access Token과 새 Refresh 쿠키를 받고, 사용한 행에 `revoked_at`이 기록된다.
- AC-AUTH-004-02: 만료되거나 없는 Refresh는 `REFRESH_EXPIRED`를 받는다.
- AC-AUTH-004-03: 한 번 쓴 Refresh를 다시 쓰면 `REFRESH_EXPIRED`를 받고 그 회원의 다른 Refresh도 모두 폐기된다.
- AC-AUTH-004-04: 제재 중인 회원은 `MEMBER_SANCTIONED`를 받고 새 Refresh가 생기지 않는다.
- AC-AUTH-004-05: 여러 탭에서 동시에 만료가 나도 재발급 요청은 한 번만 나가고 모든 탭이 새 토큰으로 이어서 동작한다.

## 제외 범위
- 기기 목록 보기와 특정 기기 로그아웃, Refresh 슬라이딩 만료 연장 정책 외의 세션 관리

## 비고
- 매 재발급마다 Refresh를 회전하고, 새 Refresh 만료는 그 시점부터 14일이다.
- 폐기된 Refresh 재사용은 탈취로 보고 회원의 전체 Refresh를 폐기한다.
- CSRF는 SameSite=Lax와 좁은 쿠키 Path로 막는다.
- 만료·폐기된 `refresh_token` 행 보관 기간과 정리 배치 주기 확정 필요
