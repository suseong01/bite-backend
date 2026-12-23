# BITE 백엔드 — 에이전트 작업 규칙

BITE의 백엔드. 방문한 사람만 리뷰를 쓸 수 있는 맛집 리뷰 서비스로, 평점은 단순 평균이 아니라 리뷰어의 신뢰도(분야별 활동량, 팔로워, 별점 성향 보정)를 가중해 계산한다.
가중 평점으로 분야·지역별 실시간 랭킹을 만들고, 연 1회 BITE 100을 선정해 보여준다.
사용자는 지도에서 맛집을 찾고 방문 기록을 핀으로 남긴다.

## 스택
- Java 25 · Spring Boot 4.2 · Maven(`./mvnw`, 단일 모듈)
- MyBatis(XML 매퍼) · MySQL 8.4
- Spring Security + 자체 로그인·구글 OAuth, JWT 인증 (Access 30분 / Refresh 14일, 세션 아님), 비밀번호 BCrypt
- 사진 저장은 S3, 가게 데이터는 공공데이터, API 문서는 springdoc(Swagger UI)
- 설정 파일 `src/main/resources/application.yml`

## 명령
- 빌드: `./mvnw verify` (Windows PowerShell은 `.\mvnw.cmd verify`) / 실행: `docker compose up -d` 후 `./mvnw spring-boot:run` (루트에 `.env` 필요)
- 테스트: `./mvnw test` / 한 클래스만: `./mvnw test -Dtest='*클래스명'`
- 테스트는 실행 중인 MySQL과 `.env`가 있어야 돈다. DB가 꺼져 있어서 실패한 것이면 사람에게 알린다.
- 작업이 끝나면 `./mvnw verify`가 통과하는지 확인한다.

## 먼저 읽을 문서
| 이럴 때 | 읽을 파일 |
| --- | --- |
| 클래스를 만들거나 위치를 정할 때, 다른 도메인 데이터가 필요할 때 | `docs/architecture.md` (도메인 목록, 계층 규칙, facade, 패키지, API 경로) |
| 기능을 구현할 때 | 이슈에 적힌 기능 ID의 `docs/features/<도메인>/FUNC-<도메인>-<번호>.md` |
| API를 구현할 때 (Controller·DTO·응답) | 이슈에 적힌 API ID의 `docs/apis/<도메인>/API-<도메인>-<번호>.md` + 공통 규약 `docs/apis/conventions.md` (응답 형식, 공통 에러 코드, 인증, 시간·ID 형식) |
| API 명세에 적힌 에러 코드를 구현할 때 | 그 코드가 있는 `docs/apis/<도메인>/error-codes.md`. 어느 도메인 파일인지 모르면 코드 이름으로 `docs/apis/` 아래 `error-codes.md`들을 검색한다 |
- `docs/features/`, `docs/apis/` 폴더 전체는 읽지 않는다. 이슈에 적힌 ID의 파일과 필요한 도메인의 `error-codes.md`만 읽고, 파일이 없으면 추측하지 말고 묻는다. 폴더 이름은 ID의 도메인을 소문자로 쓴다. 예: `FUNC-AUTH-001` → `docs/features/auth/FUNC-AUTH-001.md`
- 도메인은 `auth`, `store`, `myp`(마이페이지), `review`, `ranking`, `award`, `follow`, `admin`, `common` 9개다. `common`도 하나의 도메인이다.
- 루트 패키지 `com.suseong01.bite`, 도메인형 구조 `domain/<도메인>/{controller,service,mapper,dto,facade,exception}` + 도메인이 아닌 설정·예외·응답 같은 공통 코드는 `global/` (자세한 규칙은 `docs/architecture.md`)
- MyBatis XML 매퍼는 `src/main/resources/mapper/<도메인>/`에 둔다.

## 코드 스타일
- 네이버 캠퍼스 핵데이 Java 코딩 컨벤션을 따른다 (탭 들여쓰기, 한 줄 최대 120자). 주변 코드의 스타일에 맞춘다.
- 클래스·메서드 주석에 근거 기능 ID를 적는다. 예: `// FUNC-REVIEW-003`

## DB
- 스키마는 SQL 파일(`db/schema.sql`)로만 바꾼다. ERD 명세가 기준이다.
- MyBatis는 `#{}`만 쓴다. `${}` 금지. 정렬 컬럼은 `<choose>`로 허용 값만 분기한다.
- 목록 조회는 페이징을 걸고 N+1을 확인한다. 요청·응답 DTO를 분리하고 DTO 이름 앞에 도메인을 붙인다 (MyBatis 별칭이 겹치지 않게).

## 보안
- `.env`, 비밀번호, 토큰, JWT 시크릿, OAuth 시크릿, 공공데이터 API 키를 코드·로그·커밋·프롬프트에 넣지 않는다. 새 환경변수가 필요하면 값은 쓰지 말고 이름만 사람에게 알린다.
- 사용자 데이터 조회·수정은 항상 로그인 사용자 본인 것인지 확인한다.
- 명령 권한 규칙은 `.claude/settings.json`과 `.codex/rules/default.rules` 두 곳에 있다. 한쪽을 바꾸면 다른 쪽도 같이 바꾼다.

## Git (팀 컨벤션)
- 이슈는 사람이 템플릿(Feat/Fix/Chore)으로 만들거나, 에이전트가 같은 템플릿 형식으로 직접 만들 수 있다. 에이전트가 만들 때는 먼저 제목, 본문, 라벨 초안을 사람에게 보여 주고 허락을 받은 뒤에 `gh issue create`를 실행한다. 허락 없이 이슈를 만들지 않는다. 제목은 `[FEAT] 이슈이름` / `[FIX] 이슈이름` / `[CHORE] 이슈이름`. 작업은 이슈 번호가 있어야 시작하고, 이슈는 `gh issue view <번호>`로 읽는다. 이슈 본문의 기능 ID와 명세를 근거로 삼는다.
- Git Flow. `main`(배포) ← `develop` ← 작업 브랜치. main에는 머지하지 않고 develop 기준으로 개발한다. main·develop에 직접 push 금지.
- 브랜치: `{타입}/{#이슈번호}-이슈이름-영문으로-작성` 예: `feat/#27-store-list`. 이슈당 브랜치 하나. 머지 후 원격 브랜치는 자동 삭제된다. 수정사항이 생기면 새 이슈를 만들거나, 이슈를 다시 열고 같은 이름의 브랜치로 작업한다.
- 커밋: `{이모지} {타입}: #{이슈번호} - 내용` (이모지 필수, 아래 표의 이모지를 그대로 쓴다)
  예: `🌟 feat: #27 - 맛집 목록 조회`, `⚙️ chore: #1 - application 및 docker-compose.yml 설정`

| 타입 | 의미 |
|---|---|
| 🌟 feat | 해당 파일에 새로운 기능이 생김 |
| 🎉 add | 없던 파일 생성, 초기 세팅 |
| 🐛 bugfix | 버그 수정 |
| ♻️ refactor | 코드 리팩토링 |
| 🩹 fix | 코드 수정 |
| 🚚 move | 파일 옮김·정리 |
| 🔥 del | 기능·파일 삭제 |
| 🍻 test | 테스트 코드 작성 |
| 💄 style | css |
| 🙈 gitfix | .gitignore 수정 |
| 📄 docs | 문서 수정 |
| ⚙️ chore | 빌드·패키지 매니저 수정, 환경 세팅·유지보수 |

- 타입 선택 기준
  - 커밋은 변경의 성격에 맞는 타입을 쓴다. 버그를 고치면 `bugfix`, 그 외 코드 수정은 `fix`.
  - 브랜치와 PR 제목의 타입은 그 작업의 대표 타입(커밋 중 가장 중심이 되는 타입)을 쓴다. 예: `feat/#27-…`, PR `Feat/#27 …`. 한 브랜치 안에서 커밋 타입이 섞여도 된다.
  - 이슈 제목 태그는 템플릿이 있는 `[FEAT]`, `[FIX]`, `[CHORE]`만 쓴다.
- PR: base는 `develop`. 제목 `{타입}/{#이슈번호} 이슈이름` 예: `Feat/#27 맛집 목록 조회`. 본문은 PR 템플릿을 채우고 `closed #27`을 반드시 넣는다(머지 후 이슈 자동 종료).
- PR 설정: Assignees는 본인, Reviewers는 본인을 뺀 BE 팀원, Labels는 PR 목적에 맞게.
- 머지: 팀원 전원이 코드리뷰(Approve)를 마친 뒤, 마지막에 리뷰한 사람이 develop에 머지한다. 에이전트는 PR 머지를 하지 않는다.

## 먼저 사람에게 물어볼 것
- 의존성 추가, 공통 응답 형식 변경
- 에러 코드 표에 없는 새 에러 코드 추가, 기존 코드의 의미 변경
- 새 도메인 추가·삭제·이름 변경, 패키지 구조 변경
- 다른 도메인의 facade 메서드 추가·시그니처 변경, 도메인 사이 호출 방향 변경
- DB 스키마(`db/schema.sql`) 변경
- `docs/`에 적힌 규칙을 바꾸는 일
- 명세와 다르게 만들어야 하는 경우 (API 경로 포함)
- 이 파일과 docs에 없는 규칙이 필요한 경우: 추측해서 만들지 않는다.

## 하지 말 것
- 테스트를 지우거나 `@Disabled`로 꺼서 통과시키기
- 사람의 허락 없이 이슈 생성, PR 생성, 머지. main·develop 직접 push, 리뷰 승인도 사람이 한다
