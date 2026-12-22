-- BITE 100 선정 더미 (로컬 개발 DB 전용). 운영 DB 에는 쓰지 않는다.
-- 지금 DB 의 최신 REALTIME 랭킹에서 지역 × 분야마다 상위 100곳을 선정 결과로 넣는다.
-- 선정 규칙은 AwardMapper.insertSelections(FUNC-AWARD-001)와 같다. 그 쿼리를 바꾸면 여기도 맞춘다.
-- scripts/dummy_data.py seed 가 적재 끝에 자동으로 실행한다. 이미 시드가 있는 DB 는 이 파일만 따로 실행한다.
-- 같은 연도의 선정 행이 이미 있으면 아무것도 넣지 않는다.
-- 지우기: DELETE FROM bite100_award WHERE award_year = 2025;

SET @year := 2025;
SET @ranking_date := (SELECT MAX(ranking_date) FROM ranking WHERE ranking_type = 'REALTIME');
SET @already := (SELECT COUNT(*) FROM bite100_award WHERE award_year = @year);

INSERT INTO bite100_award (award_year, region_id, category_id, store_id, consecutive_years, selected_at)
SELECT @year,
       r.region_id,
       r.category_id,
       r.store_id,
       COALESCE(prev.consecutive_years, 0) + 1,
       NOW()
FROM ranking r
JOIN store s ON s.id = r.store_id AND s.status <> 'CLOSED'
LEFT JOIN bite100_award prev ON prev.award_year = @year - 1
                            AND prev.region_id = r.region_id
                            AND prev.category_id = r.category_id
                            AND prev.store_id = r.store_id
WHERE r.ranking_type = 'REALTIME'
  AND r.ranking_date = @ranking_date
  AND r.rank_no <= 100
  AND @already = 0;

SELECT @year AS award_year, @ranking_date AS ranking_date, COUNT(*) AS row_count
FROM bite100_award
WHERE award_year = @year;
