#!/usr/bin/env bash
# 로컬 DB 원클릭 세팅 (이슈 #160). 공공데이터 CSV 3개와 .env 만 준비하면 나머지를 차례로 실행한다.
# MySQL 기동 -> 카테고리·지역 시드 -> CSV 변환 -> 가게 적재 -> 특화 카테고리 지정 -> 확인
#
# 사용법: 윈도우는 setup-local-db.cmd 더블클릭, 맥은 bash scripts/setup_local_db.sh
# 준비물: .env, Docker, Python 3.9+, Java 25, data/store_csv/ 의 CSV 3개
#
# 다시 실행하면 끝난 단계는 건너뛴다. 기존 데이터는 지우지 않는다.
# 비밀번호는 컨테이너 환경변수를 쓰므로 이 스크립트가 읽거나 출력하지 않는다.

set -euo pipefail

cd "$(dirname "$0")/.."

CSV_DIR="data/store_csv"
CSV_FILES=("식품_일반음식점.csv" "식품_휴게음식점.csv" "식품_제과점영업.csv")
# preprocess_stores.py 의 기본 출력(store_load.tsv)은 --limit 시험 결과일 수 있어 이름을 따로 쓴다
TSV="$CSV_DIR/store_load_full.tsv"
VENV=".venv"
REQUIRED_ENV_VARS=(DB_NAME DB_USERNAME DB_PASSWORD DB_ROOT_PASSWORD JWT_SECRET)

# 윈도우에서도 파이썬 출력의 한글이 깨지지 않고 바로 보이게 한다
export PYTHONUTF8=1 PYTHONUNBUFFERED=1

step() { printf '\n== %s ==\n' "$1"; }
skip() { printf '건너뜀: %s\n' "$1"; }
fail() {
	printf '\n실패: %s\n' "$1" >&2
	shift
	[ $# -eq 0 ] || printf '  %s\n' "$@" >&2
	exit 1
}

# .env 에 값이 있는지만 본다. 값은 출력하지 않는다
env_var_set() { grep -Eq "^[[:space:]]*(export[[:space:]]+)?$1[[:space:]]*=[[:space:]]*[^[:space:]]" .env; }

mysql_root() {
	docker compose exec -T mysql sh -c \
		'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot -N -B --default-character-set=utf8mb4 "$@"' sh "$@"
}
query() { mysql_root bite -e "$1" < /dev/null | tr -d '\r'; }

find_python() {
	local candidate
	for candidate in "py -3" python3 python; do
		# 윈도우의 python3 는 스토어 바로가기일 수 있어 실제로 실행되는지 본다
		if $candidate -c 'import sys; sys.exit(sys.version_info < (3, 9))' > /dev/null 2>&1; then
			PYTHON="$candidate"
			return 0
		fi
	done
	return 1
}

check_java() {
	# mvnw 는 JAVA_HOME 을 먼저 쓴다
	local java_bin="java" version
	[ -z "${JAVA_HOME:-}" ] || java_bin="$JAVA_HOME/bin/java"
	version=$("$java_bin" -version 2>&1 | sed -nE 's/.*version "([0-9]+).*/\1/p' | head -n 1 || true)
	[ "$version" = "25" ] || fail "Java 25 가 필요합니다. (지금: ${version:-없음})" \
		"JDK 25 를 설치하고 JAVA_HOME 이 그 폴더를 가리키는지 확인하세요."
}

venv_python() {
	if [ -x "$VENV/Scripts/python.exe" ]; then echo "$VENV/Scripts/python.exe"; else echo "$VENV/bin/python"; fi
}

tsv_is_fresh() {
	local source
	[ -s "$TSV" ] || return 1
	for source in "${CSV_FILES[@]/#/$CSV_DIR/}" scripts/preprocess_stores.py db/seed_common.sql; do
		[ ! -e "$source" ] || [ "$TSV" -nt "$source" ] || return 1
	done
}

# ---------- 1. 준비물 ----------
step "1. 준비물 확인"
[ -f .env ] || fail ".env 파일이 없습니다." "팀에서 받은 .env 를 프로젝트 폴더($(pwd))에 넣으세요."
MISSING=()
for var in "${REQUIRED_ENV_VARS[@]}"; do
	env_var_set "$var" || MISSING+=("$var")
done
[ ${#MISSING[@]} -eq 0 ] || fail ".env 에 값이 없습니다: ${MISSING[*]}"
grep -Eq "^[[:space:]]*(export[[:space:]]+)?DB_NAME[[:space:]]*=[[:space:]]*[\"']?bite[\"']?[[:space:]]*$" .env \
	|| fail ".env 의 DB_NAME 은 bite 여야 합니다." "db/ 의 SQL 이 bite 데이터베이스를 씁니다."
command -v docker > /dev/null 2>&1 || fail "Docker 가 없습니다." "Docker Desktop 을 설치하세요."
docker info > /dev/null 2>&1 || fail "Docker 가 꺼져 있습니다." "Docker Desktop 을 켠 뒤 다시 실행하세요."
echo ".env, Docker 확인"

# ---------- 2. MySQL ----------
step "2. MySQL 켜기"
docker compose up -d --wait --no-recreate mysql \
	|| fail "MySQL 을 켜지 못했습니다." "docker compose logs mysql 로 원인을 확인하세요."
TABLES=$(query "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'bite'
	AND table_name IN ('category', 'region', 'store', 'batch_job_history')")
[ "$TABLES" = "4" ] || fail "DB 에 필요한 테이블이 없습니다." \
	"db/schema.sql 은 DB 를 처음 만들 때만 자동 적용됩니다. 기존 DB 라면 팀에 확인하세요."

# 남은 단계에 필요한 것을 오래 걸리는 작업 전에 확인한다
STORE_COUNT=$(query "SELECT COUNT(*) FROM store")
SPECIALTY_DONE=$(query "SELECT EXISTS (SELECT 1 FROM batch_job_history
	WHERE job_name = 'SPECIALTY_BACKFILL' AND status = 'SUCCESS')")
if [ "$STORE_COUNT" = "0" ]; then
	SPECIALTY_DONE=0
	if ! tsv_is_fresh; then
		MISSING=()
		for csv in "${CSV_FILES[@]}"; do
			[ -s "$CSV_DIR/$csv" ] || MISSING+=("$csv")
		done
		[ ${#MISSING[@]} -eq 0 ] || fail "CSV 파일이 없습니다." "$CSV_DIR 폴더에 넣으세요:" "${MISSING[@]}"
		find_python || fail "Python 3.9 이상이 필요합니다." "python.org 에서 설치한 뒤 다시 실행하세요."
	fi
fi
[ "$SPECIALTY_DONE" = "1" ] || check_java

# ---------- 3. 시드 ----------
step "3. 카테고리·지역 넣기"
mysql_root bite < db/seed_common.sql || fail "시드 적재에 실패했습니다."
echo "카테고리 $(query 'SELECT COUNT(*) FROM category')개, 지역 $(query 'SELECT COUNT(*) FROM region')개"

# ---------- 4. CSV 변환 ----------
step "4. CSV 변환"
if [ "$STORE_COUNT" != "0" ]; then
	skip "가게가 이미 ${STORE_COUNT}곳 있습니다."
elif tsv_is_fresh; then
	skip "이미 변환한 파일을 씁니다."
else
	if ! "$(venv_python)" -c 'import pyproj' > /dev/null 2>&1; then
		echo "pyproj 설치 중 ($VENV)"
		$PYTHON -m venv "$VENV" || fail "Python 가상환경을 만들지 못했습니다."
		"$(venv_python)" -m pip install --quiet --disable-pip-version-check pyproj \
			|| fail "pyproj 설치에 실패했습니다." "인터넷 연결을 확인하세요."
	fi
	# 끝까지 변환했을 때만 정식 이름으로 바꿔, 중간에 끊긴 파일을 쓰지 않게 한다
	"$(venv_python)" scripts/preprocess_stores.py --input-dir "$CSV_DIR" --output "$TSV.part" \
		|| fail "CSV 변환에 실패했습니다."
	mv "$TSV.part" "$TSV"
fi

# ---------- 5. 가게 적재 ----------
step "5. 가게 넣기"
if [ "$STORE_COUNT" != "0" ]; then
	skip "가게가 이미 ${STORE_COUNT}곳 있습니다."
else
	echo "몇 분 걸릴 수 있습니다."
	docker compose exec -T mysql sh -c 'cat > /tmp/store_load.tsv' < "$TSV" \
		|| fail "변환한 파일을 컨테이너로 복사하지 못했습니다."
	LOCAL_INFILE=$(query "SELECT @@GLOBAL.local_infile")
	query "SET GLOBAL local_infile = 1"
	LOADED=0
	mysql_root --local-infile=1 bite < db/load_stores.sql || LOADED=$?
	query "SET GLOBAL local_infile = $LOCAL_INFILE"
	docker compose exec -T mysql sh -c 'rm -f /tmp/store_load.tsv'
	[ "$LOADED" = "0" ] || fail "가게 적재에 실패했습니다." "들어간 가게는 없습니다. 원인을 고친 뒤 다시 실행하세요."

	STORE_COUNT=$(query "SELECT COUNT(*) FROM store")
	EXPECTED=$(wc -l < "$TSV" | tr -d ' ')
	[ "$STORE_COUNT" = "$EXPECTED" ] \
		|| fail "넣은 가게 수가 다릅니다." "변환한 가게 $EXPECTED / DB $STORE_COUNT"
	echo "가게 ${STORE_COUNT}곳"
	rm -f "$TSV"
fi

# ---------- 6. 특화 카테고리 ----------
step "6. 특화 카테고리 지정"
if [ "$SPECIALTY_DONE" = "1" ]; then
	skip "이미 지정했습니다."
else
	# 서버를 잠깐 띄워 분류만 하고 끝낸다. 창을 닫아 남은 '실행 중' 기록이 재실행을 3시간 막지 않게 기준을 줄인다
	LAST_SUCCESS_SQL="SELECT COALESCE(MAX(id), 0) FROM batch_job_history
		WHERE job_name = 'SPECIALTY_BACKFILL' AND status = 'SUCCESS'"
	BEFORE=$(query "$LAST_SUCCESS_SQL")
	RUN_EXIT=0
	sh ./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--bite-backend.specialty-backfill.mode=apply \
--bite-backend.batch.store-sync.cron=- --bite-backend.batch.stale-running-timeout=2m --server.port=0" < /dev/null \
		|| RUN_EXIT=$?
	# 앱이 켜지다 실패해도 종료 코드가 0일 수 있어 새 성공 기록이 생겼는지로 판단한다
	if [ "$RUN_EXIT" != "0" ] || [ "$(query "$LAST_SUCCESS_SQL")" = "$BEFORE" ]; then
		fail "특화 카테고리 지정에 실패했습니다." \
			"위 로그에서 원인을 확인하고(.env 값 등) 다시 실행하세요. 가게 데이터는 그대로 있습니다." \
			"실행 중에 창을 닫았다면 2분 뒤 다시 실행하세요."
	fi
fi

# ---------- 7. 확인 ----------
step "7. 확인"
SPECIALTY_COUNT=$(query "SELECT COUNT(specialty_category_id) FROM store")
ORPHANS=$(query "SELECT COUNT(*) FROM store s LEFT JOIN category c ON c.id = s.category_id
	LEFT JOIN region r ON r.id = s.region_id WHERE c.id IS NULL OR r.id IS NULL")
echo "가게 ${STORE_COUNT}곳 / 특화 지정 ${SPECIALTY_COUNT}곳 / 잘못된 카테고리·지역 ${ORPHANS}건"
query "SELECT CONCAT('  ', c.name, ' ', COUNT(*)) FROM store s JOIN category c ON c.id = s.category_id
	GROUP BY c.id, c.name ORDER BY COUNT(*) DESC"
[ "$SPECIALTY_COUNT" != "0" ] || fail "특화 카테고리가 지정된 가게가 없습니다."
[ "$ORPHANS" = "0" ] || fail "없는 카테고리·지역을 가리키는 가게가 있습니다."

printf '\n로컬 DB 세팅 완료. 서버 실행: ./mvnw spring-boot:run\n'
