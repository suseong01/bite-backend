#!/usr/bin/env bash
# BITE 백엔드 사전 점검 스크립트 (로컬용)
# .env 확인 -> MySQL 컨테이너 기동·healthy 대기 -> ./mvnw verify
# 사용법은 ./check.sh --help 참고

set -u
set -o pipefail

cd "$(dirname "$0")" || exit 1

REQUIRED_ENV_VARS=(DB_NAME DB_USERNAME DB_PASSWORD DB_ROOT_PASSWORD)
RESET=0
SKIP_DB=0

usage() {
	cat <<'USAGE'
사용법: ./check.sh [옵션]

옵션 없이 ./check.sh 만 실행하면 평소 점검을 한다.
  .env와 docker 확인 -> MySQL 기동(이미 떠 있으면 그대로) -> ./mvnw verify
  DB 데이터는 지우지 않는다.

옵션
  --reset    DB 볼륨까지 지우고(docker compose down -v) 새로 띄운 뒤 점검한다. DB 데이터가 모두 삭제되며, 삭제 전에 y/N 확인을 받는다.
  --skip-db  .env 확인과 DB 기동 단계를 건너뛰고 ./mvnw verify만 실행한다. (DB가 이미 떠 있거나 다른 곳에 있을 때. 테스트는 DB가 필요하다.)
  -h, --help 이 도움말을 출력한다.

순서
  1. 사전 조건 확인 (.env 파일과 필수 변수, docker, java)
  2. docker compose up -d --wait 로 MySQL 기동, healthy 까지 대기
  3. ./mvnw verify (빌드 + 테스트)

종료 코드: 모두 통과하면 0, 하나라도 실패하면 0이 아닌 값.
USAGE
}

for arg in "$@"; do
	case "$arg" in
		--reset) RESET=1 ;;
		--skip-db) SKIP_DB=1 ;;
		-h|--help) usage; exit 0 ;;
		*) echo "알 수 없는 옵션: $arg" >&2; usage >&2; exit 2 ;;
	esac
done

if [ -t 1 ]; then
	GREEN=$'\033[32m'; RED=$'\033[31m'; BOLD=$'\033[1m'; RESET_COLOR=$'\033[0m'
else
	GREEN=""; RED=""; BOLD=""; RESET_COLOR=""
fi

SUMMARY=()
step() { printf '\n%s== %s ==%s\n' "$BOLD" "$1" "$RESET_COLOR"; }
pass() { SUMMARY+=("${GREEN}PASS${RESET_COLOR}  $1"); }
fail() {
	SUMMARY+=("${RED}FAIL${RESET_COLOR}  $1")
	printf '\n%s실패: %s%s\n' "$RED" "$1" "$RESET_COLOR" >&2
	[ -n "${2:-}" ] && printf '%s\n' "$2" >&2
	print_summary
	exit 1
}
print_summary() {
	printf '\n%s== 요약 ==%s\n' "$BOLD" "$RESET_COLOR"
	for line in "${SUMMARY[@]}"; do printf '%s\n' "$line"; done
}

# .env에서 변수가 비어 있지 않게 정의돼 있는지만 본다. 값은 읽어 출력하지 않는다.
env_var_set() {
	grep -Eq "^[[:space:]]*(export[[:space:]]+)?$1[[:space:]]*=[[:space:]]*[^[:space:]]" .env
}

# ---------- 1. 사전 조건 ----------
step "1. 사전 조건 확인"

if ! command -v java >/dev/null 2>&1; then
	fail "java 없음" "JDK 25를 설치하고 JAVA_HOME/PATH를 확인하세요."
fi
JAVA_MAJOR=$(java -version 2>&1 | sed -nE 's/.*version "([0-9]+).*/\1/p' | head -n1)
if [ -z "$JAVA_MAJOR" ]; then
	echo "경고: Java 버전을 확인하지 못했습니다. 이 프로젝트는 Java 25 기준입니다."
elif [ "$JAVA_MAJOR" != "25" ]; then
	echo "경고: Java $JAVA_MAJOR 사용 중입니다. 이 프로젝트는 Java 25 기준입니다."
fi

if [ "$SKIP_DB" -eq 0 ]; then
	if [ ! -f .env ]; then
		fail ".env 파일 없음" "저장소 루트에 .env를 만들고 다음 변수를 채우세요: ${REQUIRED_ENV_VARS[*]}"
	fi
	MISSING=()
	for var in "${REQUIRED_ENV_VARS[@]}"; do
		env_var_set "$var" || MISSING+=("$var")
	done
	if [ "${#MISSING[@]}" -gt 0 ]; then
		fail ".env에 값이 없는 변수: ${MISSING[*]}" ".env에 위 변수를 채우세요. (값은 이 스크립트가 출력하지 않습니다.)"
	fi
	if ! command -v docker >/dev/null 2>&1; then
		fail "docker 없음" "Docker Desktop을 설치하세요. 이미 쓰고 있다면 터미널이 PATH를 못 찾는 것일 수 있습니다."
	fi
	if ! docker info >/dev/null 2>&1; then
		fail "docker 데몬에 연결 안 됨" "Docker Desktop을 실행한 뒤 다시 시도하세요."
	fi
	pass ".env, docker, java 확인"
else
	pass "java 확인 (DB 단계 생략)"
fi

# ---------- 2. MySQL ----------
if [ "$SKIP_DB" -eq 0 ]; then
	step "2. MySQL 컨테이너 기동"
	if [ "$RESET" -eq 1 ]; then
		echo "--reset: DB 볼륨을 삭제하고 새로 띄웁니다. DB 데이터가 모두 삭제됩니다."
		if [ ! -t 0 ]; then
			fail "--reset 확인 불가" "터미널에서 직접 실행해 확인에 답하세요. (입력이 터미널이 아니라 확인을 받을 수 없습니다.)"
		fi
		read -r -p "계속할까요? (y/N) " ANSWER
		case "$ANSWER" in
			y|Y|yes|YES) ;;
			*) echo "취소했습니다. DB는 그대로입니다."; exit 1 ;;
		esac
		docker compose down -v || fail "docker compose down -v 실패"
	fi
	if docker compose up -d --wait; then
		pass "MySQL 컨테이너 healthy"
	else
		fail "MySQL 컨테이너 기동 실패" "확인: docker compose ps / docker compose logs mysql"
	fi
fi

# ---------- 3. 빌드·테스트 ----------
step "3. ./mvnw verify"
if [ -x ./mvnw ]; then
	MVNW=(./mvnw)
else
	MVNW=(sh ./mvnw)
fi
if "${MVNW[@]}" verify; then
	pass "./mvnw verify (빌드 + 테스트)"
else
	fail "./mvnw verify 실패" "위 Maven 로그에서 [ERROR] 부분을 확인하세요. 접속 오류면 DB 상태와 .env 값을 먼저 보세요."
fi

print_summary
printf '\n%s모든 점검 통과%s\n' "$GREEN" "$RESET_COLOR"
