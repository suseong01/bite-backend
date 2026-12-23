#!/usr/bin/env bash
# 적재가 끝난 로컬 DB 에서 category·region·store 만 덤프한다 (배포 서버 초기 세팅용, 이슈 #158)
# 회원·리뷰 같은 다른 테이블은 담지 않는다. 로컬 DB 는 읽기만 한다.
#
# 사용법 (내 PC): bash scripts/export_store_seed.sh [출력 파일]
#   기본 출력: data/store_csv/store_seed.sql.gz (.gitignore 대상)
# 다음 단계: 파일을 서버의 같은 경로로 복사한 뒤 서버에서 bash scripts/init_prod_db.sh

set -euo pipefail

cd "$(dirname "$0")/.."

OUT="${1:-data/store_csv/store_seed.sql.gz}"
TMP="$OUT.tmp"

fail() { printf '실패: %s\n' "$1" >&2; exit 1; }

# 비밀번호는 컨테이너 환경변수를 쓰므로 .env 를 읽거나 출력하지 않는다
run_in_mysql() { docker compose exec -T mysql sh -c "export MYSQL_PWD=\"\$MYSQL_ROOT_PASSWORD\"; $1"; }

COUNTS=$(run_in_mysql 'mysql -uroot -N -B bite -e "
	SELECT CONCAT_WS(\" \",
		(SELECT COUNT(*) FROM category), (SELECT COUNT(*) FROM region),
		(SELECT COUNT(*) FROM store), (SELECT COUNT(specialty_category_id) FROM store))"' | tr -d '\r') \
	|| fail "로컬 DB 를 읽지 못했습니다. docker compose up -d 로 MySQL 을 먼저 띄우세요."
read -r CATEGORY REGION STORE SPECIALTY <<< "$COUNTS"
echo "덤프 대상: category=$CATEGORY region=$REGION store=$STORE (특화 지정 $SPECIALTY)"

[ "$STORE" -gt 0 ] || fail "store 가 비어 있습니다. 가게 적재를 먼저 끝내세요."
[ "$SPECIALTY" -gt 0 ] || fail "특화 카테고리가 지정된 가게가 없습니다. 특화 일괄 분류(apply)를 먼저 실행하세요."

mkdir -p "$(dirname "$OUT")"
trap 'rm -f "$TMP"' EXIT

# 첫 줄에 건수를 적어 두고 서버에서 복원 결과와 비교한다.
# LOCK TABLES·DISABLE KEYS 는 트랜잭션을 중간에 커밋시키므로 뺀다(서버에서 한 트랜잭션으로 복원한다).
{
	echo "-- bite store seed category=$CATEGORY region=$REGION store=$STORE specialty=$SPECIALTY"
	run_in_mysql 'mysqldump -uroot --single-transaction --no-create-info --complete-insert --skip-triggers \
		--skip-add-locks --skip-disable-keys --no-tablespaces --set-gtid-purged=OFF \
		--default-character-set=utf8mb4 bite category region store'
} | gzip > "$TMP"

mv "$TMP" "$OUT"
echo "완료: $OUT ($(du -h "$OUT" | cut -f1))"
