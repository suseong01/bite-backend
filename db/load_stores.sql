-- 전처리된 TSV 파일(store_load.tsv)을 store 테이블에 초고속 적재하는 SQL
-- 사전 조건:
--   1. db/schema.sql 적용 완료
--   2. db/seed_common.sql 적용 완료 (category, region FK 필요)
--   3. scripts/preprocess_stores.py 실행으로 store_load.tsv 생성 완료
--
-- 실행 예시 (Docker bite-mysql 컨테이너 기준):
--   1) local_infile 활성화:
--      docker exec -i bite-mysql mysql -uroot -p"$DB_ROOT_PASSWORD" -e "SET GLOBAL local_infile = 1;"
--   2) TSV 적재 (프로젝트 루트에서 실행. STORE_CSV_DIR 은 .env 의 ./data/store_csv):
--      docker cp ./data/store_csv/store_load.tsv bite-mysql:/tmp/store_load.tsv
--      docker exec -i bite-mysql mysql --local-infile=1 -uroot -p"$DB_ROOT_PASSWORD" bite < db/load_stores.sql
--   3) 적재 후 특화 카테고리 일괄 분류 (FUNC-COMMON-002). dry-run 으로 확인한 뒤 apply:
--      ./mvnw spring-boot:run -Dspring-boot.run.arguments="--bite-backend.specialty-backfill.mode=dry-run --bite-backend.batch.store-sync.cron=- --server.port=0"

USE bite;

SET autocommit = 0;
SET unique_checks = 0;
SET foreign_key_checks = 0;

LOAD DATA LOCAL INFILE '/tmp/store_load.tsv'
IGNORE INTO TABLE store
CHARACTER SET utf8mb4
FIELDS TERMINATED BY '\t'
ESCAPED BY '\\'
LINES TERMINATED BY '\n'
(
  source_key,
  name,
  category_id,
  specialty_category_id,
  region_id,
  road_address,
  jibun_address,
  phone,
  status,
  closed_at,
  src_x,
  src_y,
  lat,
  lng,
  geocode_status,
  kakao_match_status,
  source_modified_at,
  synced_at
);

COMMIT;

SET foreign_key_checks = 1;
SET unique_checks = 1;
SET autocommit = 1;

-- 적재 결과 확인
SELECT status, geocode_status, COUNT(*) AS cnt
FROM store
GROUP BY status, geocode_status;
