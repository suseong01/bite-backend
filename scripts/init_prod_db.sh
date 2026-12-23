#!/usr/bin/env bash
# 배포 서버의 빈 DB 에 가게 데이터(category·region·store)를 한 번에 넣는다 (이슈 #158)
# MySQL 기동·healthy 대기 -> 빈 DB 확인 -> 복원 -> 건수 검증
#
# 사용법 (서버): bash scripts/init_prod_db.sh [--env-file 파일] [덤프 파일]
#   기본 env 파일: .env / 기본 덤프: data/store_csv/store_seed.sql.gz (scripts/export_store_seed.sh 로 만든다)
# 필요한 것: docker, 저장소 파일(docker-compose.yml, db/schema.sql), env 파일, 덤프 파일
#
# 세 테이블 중 하나라도 데이터가 있으면 아무것도 바꾸지 않고 멈춘다.
# 한 트랜잭션으로 넣으므로 중간에 실패하면 DB 는 빈 상태로 남고, 원인을 고친 뒤 다시 실행하면 된다.

set -euo pipefail

cd "$(dirname "$0")/.."

ENV_FILE=".env"
DUMP="data/store_csv/store_seed.sql.gz"

usage() { echo "사용법: bash scripts/init_prod_db.sh [--env-file 파일] [덤프 파일]"; }
fail() { printf '\n실패: %s\n' "$1" >&2; exit 1; }
step() { printf '\n== %s ==\n' "$1"; }

while [ $# -gt 0 ]; do
	case "$1" in
		--env-file) [ $# -ge 2 ] || { usage >&2; exit 2; }; ENV_FILE="$2"; shift 2 ;;
		-h|--help) usage; exit 0 ;;
		-*) usage >&2; exit 2 ;;
		*) DUMP="$1"; shift ;;
	esac
done

compose() { docker compose --env-file "$ENV_FILE" "$@"; }
# 비밀번호는 컨테이너 환경변수를 쓰므로 이 스크립트가 읽거나 출력하지 않는다
mysql_root() {
	compose exec -T mysql sh -c \
		'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot -N -B --default-character-set=utf8mb4 "$@"' sh "$@"
}
query() { mysql_root -e "$1" < /dev/null | tr -d '\r'; }

step "1. 사전 확인"
[ -f "$ENV_FILE" ] || fail "$ENV_FILE 파일이 없습니다."
[ -f "$DUMP" ] || fail "$DUMP 파일이 없습니다. 내 PC 에서 scripts/export_store_seed.sh 로 만들어 복사하세요."
docker info > /dev/null 2>&1 || fail "docker 에 연결할 수 없습니다. 실행 중인지, 권한이 있는지 확인하세요."
gzip -t "$DUMP" || fail "덤프 파일이 손상됐습니다. 다시 복사하세요."
HEADER=$(gzip -dc "$DUMP" 2> /dev/null | head -n 1 || true)
[[ "$HEADER" =~ ^--\ bite\ store\ seed\ category=([0-9]+)\ region=([0-9]+)\ store=([0-9]+)\ specialty=([0-9]+)$ ]] \
	|| fail "scripts/export_store_seed.sh 로 만든 덤프가 아닙니다."
EXPECTED="${BASH_REMATCH[1]} ${BASH_REMATCH[2]} ${BASH_REMATCH[3]} ${BASH_REMATCH[4]}"
echo "덤프: $DUMP (가게 ${BASH_REMATCH[3]}곳)"

step "2. MySQL 기동"
# 이미 떠 있는 컨테이너는 다시 만들지 않는다
compose up -d --wait --no-recreate mysql || fail "MySQL 기동 실패. docker compose logs mysql 을 확인하세요."

step "3. 빈 DB 확인"
TABLES=$(query "SELECT COUNT(*) FROM information_schema.tables
	WHERE table_schema = 'bite' AND table_name IN ('category', 'region', 'store')")
[ "$TABLES" = "3" ] || fail "테이블이 없습니다. db/schema.sql 은 DB 볼륨이 비어 있을 때만 자동 적용됩니다."
FILLED=$(query "SELECT (SELECT COUNT(*) FROM bite.category) + (SELECT COUNT(*) FROM bite.region)
	+ (SELECT COUNT(*) FROM bite.store)")
[ "$FILLED" = "0" ] || fail "category·region·store 에 이미 데이터가 있습니다($FILLED 행). 아무것도 바꾸지 않았습니다."
echo "비어 있음"

step "4. 복원 (몇 분 걸릴 수 있음)"
# 덤프를 끝까지 읽었을 때만 COMMIT 을 보낸다. 끊기면 접속이 닫히면서 롤백된다
{
	echo "SET autocommit = 0; START TRANSACTION;"
	gzip -dc "$DUMP" && echo "COMMIT;"
} | mysql_root bite || fail "복원 실패. 롤백되어 DB 는 빈 상태입니다."

step "5. 검증"
ACTUAL=$(query "SELECT CONCAT_WS(' ',
	(SELECT COUNT(*) FROM bite.category), (SELECT COUNT(*) FROM bite.region),
	(SELECT COUNT(*) FROM bite.store), (SELECT COUNT(specialty_category_id) FROM bite.store))")
# 덤프는 외래 키 검사를 끄고 들어가므로 참조가 맞는지 따로 본다
ORPHANS=$(query "SELECT COUNT(*) FROM bite.store s
	LEFT JOIN bite.category c ON c.id = s.category_id
	LEFT JOIN bite.category sc ON sc.id = s.specialty_category_id
	LEFT JOIN bite.region r ON r.id = s.region_id
	WHERE c.id IS NULL OR r.id IS NULL OR (s.specialty_category_id IS NOT NULL AND sc.id IS NULL)")
echo "category / region / store / 특화 지정"
echo "  기대값: $EXPECTED"
echo "  실제값: $ACTUAL"
echo "  잘못된 참조: $ORPHANS"
[ "$ACTUAL" = "$EXPECTED" ] || fail "건수가 덤프와 다릅니다."
[ "$ORPHANS" = "0" ] || fail "없는 카테고리·지역을 가리키는 가게가 있습니다."

printf '\n초기 세팅 완료\n'
