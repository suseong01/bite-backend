# FUNC-AUTH-011 회원 탈퇴

| 항목 | 내용 |
| --- | --- |
| 도메인 | AUTH |
| 기능 유형 | 사용자 실행 |
| 실행 주체 | 회원 |
| 기능 목적 | 본인 확인을 마친 회원을 소프트 삭제로 탈퇴시킨다. 회원 행은 남기되 상태를 `WITHDRAWN`으로 바꾸고 이메일·닉네임을 익명 값으로 바꿔 개인정보를 지우고 같은 값으로 다시 가입할 수 있게 한다. 구글 연결, Refresh Token, 프로필 사진을 지우고, 리뷰·팔로우 등 활동 기록은 남기되 모든 조회에서 뺀다. |
| 연결 API | [API-AUTH-012](../../apis/auth/API-AUTH-012.md), [API-AUTH-013](../../apis/auth/API-AUTH-013.md), [API-AUTH-014](../../apis/auth/API-AUTH-014.md), [API-AUTH-008](../../apis/auth/API-AUTH-008.md)(재인증 분기) |

## 실행 조건
- 시작 조건: 회원 정보 수정 화면(S09) 하단 "탈퇴하기" → 경고 문구 확인
- 업무 입력: 비밀번호가 있는 회원은 현재 비밀번호, 구글로만 가입한 회원은 구글 재인증으로 받은 재인증 토큰
- 선행 조건: 로그인 상태. 구글 전용 회원은 아래 A 흐름을 먼저 마친다.
- 종료 조건: 탈퇴 처리 후 로그아웃 상태로 홈 이동, 또는 본인 확인 실패 오류

## 기본 처리 흐름
**A. 구글 재인증 (비밀번호가 없는 회원)**

1. 화면이 브라우저를 `/oauth2/authorization/google?purpose=reauth`로 보낸다.
2. 구글에서 다시 로그인(`prompt=login`)하면 콜백이 구글 `sub`를 담은 5분짜리 `bite_reauth` 쿠키(`Path=/api/auth`)를 심고 `/oauth/reauth-callback`으로 보낸다. 가입·로그인·Refresh 발급은 하지 않는다.
3. 화면이 Access Token과 함께 `POST /api/auth/reauth/token`을 호출한다. 서버는 쿠키의 `sub`로 찾은 `social_account`가 로그인 회원의 것인지 확인하고, 쿠키를 지운 뒤 5분짜리 재인증 토큰(`purpose=WITHDRAW`)을 준다.

**B. 탈퇴 처리**

1. `DELETE /api/me`에 비밀번호 또는 재인증 토큰을 보낸다.
2. 재인증 토큰이면 서명·만료·`memberId`·`purpose`를, 비밀번호면 BCrypt 비교를 한다.
3. 한 트랜잭션에서 `member`를 `status=WITHDRAWN`, `withdrawn_at=NOW()`, `email=withdrawn_{id}@deleted.bite`, `nickname=탈퇴회원_{id}`, `password_hash=NULL`, `profile_image_key=NULL`로 바꾸고, `social_account`와 `refresh_token` 행을 지운다.
4. 커밋 후 S3 프로필 객체를 지운다.
5. Refresh 쿠키 삭제 헤더와 성공을 돌려준다. 화면은 메모리 토큰을 지우고 홈으로 이동한다.

## 대체 및 예외 흐름
- 본인 확인 값 없음: 비밀번호·토큰 둘 다 없거나, 비밀번호가 없는 회원이 비밀번호만 보내면 `INVALID_INPUT`.
- 비밀번호 불일치: `LOGIN_FAILED`.
- 재인증 실패: 쿠키 없음·만료, 다른 사람의 구글 계정, 토큰 만료·위조는 `REAUTH_REQUIRED`. 화면은 A 흐름을 처음부터 다시 안내한다.
- 구글 화면 오류: 취소·state 오류·통신 실패는 `/oauth/reauth-callback?errorCode=...`로 돌아와 탈퇴 화면에 안내한다.
- S3 삭제 실패: 탈퇴는 성공으로 두고 남은 키를 로그로 남긴다.
- 탈퇴 직후 남은 Access Token: 인증 필터가 `member.status`를 확인해 `UNAUTHORIZED`로 막는다.

## 데이터 및 상태 처리
| 대상 | 처리 |
| --- | --- |
| `member` | 상태·탈퇴 시각 기록, 이메일·닉네임 익명화, 비밀번호·프로필 키 제거 (행 유지) |
| `social_account`, `refresh_token` | 행 삭제 |
| `review`, `review_like`, `review_bookmark`, `member_follow`, `wish` 등 | 행 유지. 모든 조회·개수에서 `member.status=ACTIVE` 조건으로 제외 |
| `store_score` 등 평점 | 다음 일일 배치([FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md))부터 탈퇴 회원 리뷰를 빼고 다시 계산 |
| S3 | 프로필 사진 객체 삭제 |

- 재인증 토큰은 저장하지 않는다. 탈퇴 후 회원이 `WITHDRAWN`이 되어 같은 토큰을 다시 쓸 수 없다.

## 권한 및 UI 처리
- 본인만 탈퇴할 수 있다.
- 경고 문구: 되돌릴 수 없음, 작성한 리뷰가 더 이상 보이지 않음, 같은 이메일로 새로 가입하면 이전 기록이 이어지지 않음.
- `hasPassword=true`면 비밀번호 입력란, `false`면 "구글로 본인 확인" 버튼을 보여 준다.
- 성공 시 "탈퇴가 완료되었습니다" 안내 후 홈으로 이동한다.

## 연관 기능
- 선행: [FUNC-AUTH-008](FUNC-AUTH-008.md) MY 프로필 조회
- 후행: [FUNC-RANKING-007](../ranking/FUNC-RANKING-007.md)(평점 재계산)
- 다른 기능의 책임:
  - 탈퇴 회원을 조회에서 빼는 조건: 각 조회 기능(리뷰, 팔로우, 랭킹 등)
  - 요청마다 회원 상태 확인: [FUNC-AUTH-012](FUNC-AUTH-012.md)

## 수용 기준
- AC-AUTH-011-01: 맞는 비밀번호로 탈퇴하면 `member.status=WITHDRAWN`이 되고 이메일·닉네임이 익명 값으로 바뀐다.
- AC-AUTH-011-02: 구글 전용 회원은 본인 구글 계정으로 재인증한 뒤 탈퇴할 수 있다.
- AC-AUTH-011-03: 다른 구글 계정으로 재인증하면 `REAUTH_REQUIRED`를 받고 탈퇴되지 않는다.
- AC-AUTH-011-04: 탈퇴 후 `social_account`, `refresh_token` 행이 없고 프로필 사진 객체가 지워진다.
- AC-AUTH-011-05: 탈퇴 회원의 리뷰는 가게 상세·피드·MY에서 바로 보이지 않고, 팔로워·팔로잉 수에서 빠진다.
- AC-AUTH-011-06: 같은 이메일·같은 구글 계정으로 새로 가입할 수 있고, 이전 기록은 이어지지 않는다.
- AC-AUTH-011-07: 탈퇴 직후 남은 Access Token으로 요청하면 `UNAUTHORIZED`를 받는다.

## 제외 범위
- 탈퇴 유예 기간과 철회, 탈퇴 사유 수집, 리뷰 물리 삭제, 법정 보관 기간 후 영구 삭제 배치

## 비고
- 소프트 삭제 + 개인정보 익명화. 활동 기록은 남기되 조회에서 뺀다.
- 팔로우 관계 행은 남기고 목록·개수에서 뺀다.
- 구글 재인증 결과는 URL이 아니라 짧은 HttpOnly 쿠키로 넘기고, 본인 일치 확인은 Access Token이 있는 토큰 교환 단계에서 한다(재인증 시작 요청은 브라우저 이동이라 인증 헤더를 실을 수 없음).
- 탈퇴 회원 행과 활동 기록의 영구 삭제 시점(보관 기간) 확정 필요
- 탈퇴 사유 수집 여부 확정 필요
