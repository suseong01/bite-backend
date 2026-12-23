package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.store.dto.StoreAwardBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreAwardType;
import com.suseong01.bite.domain.store.dto.StoreBite100BadgeRow;
import com.suseong01.bite.domain.store.dto.StoreCardRow;
import com.suseong01.bite.domain.store.dto.StoreImageTarget;
import com.suseong01.bite.domain.store.dto.StoreListCondition;
import com.suseong01.bite.domain.store.dto.StoreListSortDirection;
import com.suseong01.bite.domain.store.dto.StoreListSortField;
import com.suseong01.bite.domain.store.dto.StoreRankingBadgeRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;
import com.suseong01.bite.domain.store.dto.StoreSuggestionRow;
import com.suseong01.bite.domain.store.dto.StoreThumbnailRow;

/**
 * 가게 목록·검색어 미리보기 매퍼 SQL 확인. FUNC-STORE-004, FUNC-STORE-005, AC-STORE-004-01·02·03·06, AC-STORE-005-02·03·05
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 개발 DB에 실제 가게가 있어도 섞이지 않도록 테스트 전용 지역·카테고리로 범위를 좁혀 조회한다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreListMapperTest {

	private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 1, 12, 0, 0);
	/** 개발 DB의 실제 랭킹일보다 항상 나중이라 이 테스트의 랭킹이 "최신"이 된다 */
	private static final LocalDate LATEST_RANKING_DATE = LocalDate.of(2099, 1, 1);

	@Autowired
	private StoreListMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int baseCategoryId;
	private int otherCategoryId;
	private int specialtyId;
	private int sidoId;
	private int sigunguA;
	private int sigunguB;
	private long memberId;
	private int seq;

	@BeforeEach
	void setUp() {
		baseCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('목록테스트분야', 'BASE')");
		otherCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('목록테스트분야2', 'BASE')");
		specialtyId = (int) insertAndGetId(
			"INSERT INTO category (name, kind, parent_id) VALUES ('목록테스트특화', 'SPECIALTY', ?)", baseCategoryId);
		sidoId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('목록테스트시도', 'SIDO')");
		sigunguA = (int) insertAndGetId(
			"INSERT INTO region (name, level, parent_id) VALUES ('목록테스트A시', 'SIGUNGU', ?)", sidoId);
		sigunguB = (int) insertAndGetId(
			"INSERT INTO region (name, level, parent_id) VALUES ('목록테스트B시', 'SIGUNGU', ?)", sidoId);
		memberId = newMember();
	}

	// ---------- 헬퍼 ----------

	private long insertAndGetId(String sql, Object... args) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> {
			var ps = con.prepareStatement(sql, new String[] {"id"});
			for (int i = 0; i < args.length; i++) {
				ps.setObject(i + 1, args[i]);
			}
			return ps;
		}, keyHolder);
		return keyHolder.getKey().longValue();
	}

	private long newMember() {
		int n = ++seq;
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES (?, ?)", "sl-" + n + "@test.local",
			"목록회원" + n);
	}

	private long insertStore(String name, int regionId, String status) {
		int n = ++seq;
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at, created_at)"
			+ " VALUES (?, ?, ?, ?, ?, NOW(), ?)", "SL-" + n, name, baseCategoryId, regionId, status,
			BASE_TIME.plusMinutes(n));
	}

	private long store(String name) {
		return insertStore(name, sigunguA, "OPEN");
	}

	private void setScore(long storeId, String weighted, int reviewCount) {
		jdbc.update("INSERT INTO store_score (store_id, weighted_score, review_count, calculated_at) "
				+ "VALUES (?, ?, ?, NOW())", storeId, weighted == null ? null : new BigDecimal(weighted),
			reviewCount);
	}

	private long insertReview(long member, long storeId, LocalDateTime createdAt, String status) {
		return insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, "
			+ "status, created_at) VALUES (?, ?, 4.0, '맛있다', 'GPS', ?, ?)", member, storeId, status, createdAt);
	}

	private void insertPhoto(long reviewId, long storeId, String key, int sortOrder) {
		jdbc.update("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order) "
			+ "VALUES (?, ?, ?, ?, ?)", reviewId, memberId, storeId, key, sortOrder);
	}

	private void insertAward(long storeId, String type, String grade, int year) {
		jdbc.update("INSERT INTO store_award (store_id, award_type, grade, award_year, created_by) "
			+ "VALUES (?, ?, ?, ?, ?)", storeId, type, grade, year, memberId);
	}

	private void insertRanking(long storeId, LocalDate date, int regionId, int categoryId, int rankNo) {
		jdbc.update("INSERT INTO ranking (ranking_type, ranking_date, region_id, category_id, rank_no, store_id, "
			+ "review_count) VALUES ('REALTIME', ?, ?, ?, ?, ?, 1)", date, regionId, categoryId, rankNo, storeId);
	}

	private void insertBite100(long storeId, int year, int regionId, int categoryId, int consecutiveYears) {
		jdbc.update("INSERT INTO bite100_award (award_year, region_id, category_id, store_id, consecutive_years) "
			+ "VALUES (?, ?, ?, ?, ?)", year, regionId, categoryId, storeId, consecutiveYears);
	}

	/** 테스트 지역 범위로 좁힌 조건. 필요한 값만 바꾸려고 빌더 대신 단계별 헬퍼를 쓴다 */
	private StoreListCondition cond(int regionId, StoreListSortField field, StoreListSortDirection direction) {
		return new StoreListCondition(regionId, null, null, null, null, null, null, null, null, field, direction,
			0, 50);
	}

	private StoreListCondition cond(int regionId) {
		return cond(regionId, StoreListSortField.WEIGHTED_SCORE, StoreListSortDirection.DESC);
	}

	private StoreListCondition withFilters(Integer categoryId, Integer specialty, String ratingMin, String ratingMax,
		Integer minReviews, String keywordPattern, StoreAwardType award) {
		return new StoreListCondition(sidoId, categoryId, specialty,
			ratingMin == null ? null : new BigDecimal(ratingMin), ratingMax == null ? null : new BigDecimal(ratingMax),
			minReviews, keywordPattern, keywordPattern, award, StoreListSortField.CREATED_AT,
			StoreListSortDirection.ASC, 0, 50);
	}

	private List<Long> ids(StoreListCondition condition) {
		return mapper.findPage(condition).stream().map(StoreCardRow::getStoreId).toList();
	}

	// ---------- 목록 ----------

	@Test
	@DisplayName("폐업 가게는 어떤 조건에서도 빠지고 휴업 가게는 포함된다 (AC-004-02)")
	void excludesClosedKeepsSuspended() {
		long open = store("열린가게");
		long suspended = insertStore("휴업가게", sigunguA, "SUSPENDED");
		insertStore("폐업가게", sigunguA, "CLOSED");

		assertThat(ids(cond(sigunguA, StoreListSortField.CREATED_AT, StoreListSortDirection.ASC)))
			.containsExactly(open, suspended);
		assertThat(mapper.count(cond(sigunguA))).isEqualTo(2);
		assertThat(mapper.findPage(cond(sigunguA, StoreListSortField.CREATED_AT, StoreListSortDirection.ASC)).get(1)
			.getStatus()).isEqualTo(StoreStatus.SUSPENDED);
	}

	@Test
	@DisplayName("시도를 고르면 하위 시군구 가게가 모두 나오고 시군구를 고르면 그 시군구만 나온다 (AC-004-01)")
	void regionFilter() {
		long inA = insertStore("A시가게", sigunguA, "OPEN");
		long inB = insertStore("B시가게", sigunguB, "OPEN");

		assertThat(ids(cond(sidoId, StoreListSortField.CREATED_AT, StoreListSortDirection.ASC)))
			.containsExactly(inA, inB);
		assertThat(ids(cond(sigunguB))).containsExactly(inB);
		assertThat(mapper.count(cond(sidoId))).isEqualTo(2);
	}

	@Test
	@DisplayName("한 행에 이름·분야·특화·지역(시도 이름)·주소·점수·상태가 담긴다")
	void rowContents() {
		long id = store("행내용가게");
		jdbc.update("UPDATE store SET specialty_category_id = ?, road_address = '테스트로 1', "
			+ "jibun_address = '테스트동 1' WHERE id = ?",
			specialtyId, id);
		setScore(id, "4.312", 57);

		StoreCardRow row = mapper.findPage(cond(sigunguA)).get(0);

		assertThat(row.getStoreId()).isEqualTo(id);
		assertThat(row.getName()).isEqualTo("행내용가게");
		assertThat(row.getCategoryName()).isEqualTo("목록테스트분야");
		assertThat(row.getSpecialtyName()).isEqualTo("목록테스트특화");
		// 서울이 아니면 시군구가 아니라 상위 시도 이름
		assertThat(row.getRegionName()).isEqualTo("목록테스트시도");
		assertThat(row.getRoadAddress()).isEqualTo("테스트로 1");
		assertThat(row.getJibunAddress()).isEqualTo("테스트동 1");
		assertThat(mapper.findCardsByIds(List.of(id)).get(0).getJibunAddress()).isEqualTo("테스트동 1");
		assertThat(row.getWeightedScore()).isEqualByComparingTo("4.312");
		assertThat(row.getReviewCount()).isEqualTo(57);
		assertThat(row.getStatus()).isEqualTo(StoreStatus.OPEN);
	}

	@Test
	@DisplayName("서울 시도 아래 가게는 시도가 아니라 구 이름이 지역 이름이다")
	void seoulUsesDistrictName() {
		int seoul = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('서울특별시', 'SIDO')");
		int gu = (int) insertAndGetId("INSERT INTO region (name, level, parent_id) VALUES ('목록테스트구', 'SIGUNGU', ?)",
			seoul);
		insertStore("서울가게", gu, "OPEN");

		assertThat(mapper.findPage(cond(gu)).get(0).getRegionName()).isEqualTo("목록테스트구");
	}

	@Test
	@DisplayName("카테고리·특화 필터가 걸린다")
	void categoryFilters() {
		long plain = store("분야만가게");
		long special = store("특화가게");
		jdbc.update("UPDATE store SET specialty_category_id = ? WHERE id = ?", specialtyId, special);
		long other = store("다른분야가게");
		jdbc.update("UPDATE store SET category_id = ? WHERE id = ?", otherCategoryId, other);

		assertThat(ids(withFilters(baseCategoryId, null, null, null, null, null, null)))
			.containsExactly(plain, special);
		assertThat(ids(withFilters(baseCategoryId, specialtyId, null, null, null, null, null)))
			.containsExactly(special);
		assertThat(ids(withFilters(otherCategoryId, null, null, null, null, null, null))).containsExactly(other);
	}

	@Test
	@DisplayName("AC-004-07: 특화만 지정하면 모든 기본 카테고리의 가게가, 기본과 함께 지정하면 그 기본만 나온다")
	void specialtyAcrossBaseCategories() {
		long first = store("첫째분야특화");
		long second = store("둘째분야특화");
		jdbc.update("UPDATE store SET specialty_category_id = ? WHERE id IN (?, ?)", specialtyId, first, second);
		jdbc.update("UPDATE store SET category_id = ? WHERE id = ?", otherCategoryId, second);

		assertThat(ids(withFilters(null, specialtyId, null, null, null, null, null)))
			.containsExactlyInAnyOrder(first, second);
		assertThat(ids(withFilters(otherCategoryId, specialtyId, null, null, null, null, null)))
			.containsExactly(second);
	}

	@Test
	@DisplayName("ratingMin 4.0 이면 4.0 미만과 평점 없는 가게가 빠진다 (AC-004-03)")
	void ratingMinFilter() {
		long high = store("높은평점");
		setScore(high, "4.200", 10);
		long exact = store("딱4점");
		setScore(exact, "4.000", 10);
		long low = store("낮은평점");
		setScore(low, "3.900", 10);
		store("배치전가게");

		assertThat(ids(withFilters(null, null, "4.0", null, null, null, null))).containsExactly(high, exact);
		assertThat(ids(withFilters(null, null, null, "4.0", null, null, null))).containsExactly(exact, low);
		assertThat(ids(withFilters(null, null, "4.0", "4.0", null, null, null))).containsExactly(exact);
	}

	@Test
	@DisplayName("minReviews 는 리뷰 수 이상인 가게만, 점수 행이 없으면 0건으로 본다")
	void minReviewsFilter() {
		long many = store("리뷰많음");
		setScore(many, "4.000", 5);
		long few = store("리뷰적음");
		setScore(few, "4.000", 2);
		long none = store("리뷰없음");

		assertThat(ids(withFilters(null, null, null, null, 3, null, null))).containsExactly(many);
		assertThat(ids(withFilters(null, null, null, null, 0, null, null))).containsExactly(many, few, none);
	}

	@Test
	@DisplayName("가중 평점 정렬: 내림차순·오름차순 모두 평점 없는 가게가 맨 뒤, 동점은 id 내림차순")
	void weightedScoreSort() {
		long a = store("점수A");
		setScore(a, "4.000", 1);
		long b = store("점수B");
		setScore(b, "4.000", 1);
		long c = store("점수C");
		setScore(c, "3.000", 1);
		long none = store("점수없음");

		assertThat(ids(cond(sigunguA, StoreListSortField.WEIGHTED_SCORE, StoreListSortDirection.DESC)))
			.containsExactly(b, a, c, none);
		assertThat(ids(cond(sigunguA, StoreListSortField.WEIGHTED_SCORE, StoreListSortDirection.ASC)))
			.containsExactly(c, b, a, none);
	}

	@Test
	@DisplayName("리뷰 수·등록일 정렬")
	void otherSorts() {
		long a = store("정렬A");
		setScore(a, "3.000", 1);
		long b = store("정렬B");
		setScore(b, "4.000", 9);
		long none = store("정렬없음");

		assertThat(ids(cond(sigunguA, StoreListSortField.REVIEW_COUNT, StoreListSortDirection.DESC)))
			.containsExactly(b, a, none);
		assertThat(ids(cond(sigunguA, StoreListSortField.REVIEW_COUNT, StoreListSortDirection.ASC)))
			.containsExactly(none, a, b);
		assertThat(ids(cond(sigunguA, StoreListSortField.CREATED_AT, StoreListSortDirection.DESC)))
			.containsExactly(none, b, a);
	}

	@Test
	@DisplayName("award 필터는 해당 수상 이력이 있는 가게만 남긴다")
	void awardFilter() {
		long michelin = store("미쉐린가게");
		insertAward(michelin, "MICHELIN", "1스타", 2025);
		long ribbon = store("블루리본가게");
		insertAward(ribbon, "BLUE_RIBBON", "리본 2개", 2025);
		store("수상없음");

		assertThat(ids(withFilters(null, null, null, null, null, null, StoreAwardType.MICHELIN)))
			.containsExactly(michelin);
		assertThat(ids(withFilters(null, null, null, null, null, null, StoreAwardType.BLUE_RIBBON)))
			.containsExactly(ribbon);
	}

	@Test
	@DisplayName("keyword 는 이름 부분 일치이고 LIKE 특수문자 %, _ 는 글자 그대로 찾는다")
	void keywordFilter() {
		long percent = store("100%맛집");
		store("100맛집");
		long underscore = store("A_B식당");
		store("AXB식당");

		assertThat(ids(withFilters(null, null, null, null, null, "맛집", null))).hasSize(2);
		assertThat(ids(withFilters(null, null, null, null, null, "100!%", null))).containsExactly(percent);
		assertThat(ids(withFilters(null, null, null, null, null, "A!_B", null))).containsExactly(underscore);
	}

	@Test
	@DisplayName("페이지는 size·offset 만큼만 돌려주고 건수는 전체를 센다 (AC-004-06 빈 결과 포함)")
	void paging() {
		store("페이지1");
		long second = store("페이지2");
		long third = store("페이지3");

		StoreListCondition page1 = new StoreListCondition(sigunguA, null, null, null, null, null, null, null, null,
			StoreListSortField.CREATED_AT, StoreListSortDirection.ASC, 1, 2);
		assertThat(ids(page1)).containsExactly(third);
		assertThat(mapper.count(page1)).isEqualTo(3);

		StoreListCondition page0 = new StoreListCondition(sigunguA, null, null, null, null, null, null, null, null,
			StoreListSortField.CREATED_AT, StoreListSortDirection.ASC, 0, 2);
		assertThat(ids(page0)).hasSize(2).contains(second);

		assertThat(ids(cond(sigunguB))).isEmpty();
		assertThat(mapper.count(cond(sigunguB))).isZero();
	}

	// ---------- 썸네일·배지 ----------

	@Test
	@DisplayName("대표 사진은 가장 최근 공개 리뷰의 첫 사진이다. 숨김·탈퇴 회원 리뷰와 사진 없는 리뷰는 건너뛴다")
	void thumbnails() {
		long storeId = store("사진가게");
		long noPhoto = store("사진없는가게");
		// 가장 오래된 공개 리뷰
		long oldReview = insertReview(newMember(), storeId, BASE_TIME, "VISIBLE");
		insertPhoto(oldReview, storeId, "reviews/old.webp", 1);
		// 가장 최근 공개 리뷰: 사진 2장, 첫 사진이 대표
		long latest = insertReview(newMember(), storeId, BASE_TIME.plusDays(2), "VISIBLE");
		insertPhoto(latest, storeId, "reviews/latest-2.webp", 2);
		insertPhoto(latest, storeId, "reviews/latest-1.webp", 1);
		// 더 최근이지만 숨김
		long hidden = insertReview(newMember(), storeId, BASE_TIME.plusDays(3), "HIDDEN");
		insertPhoto(hidden, storeId, "reviews/hidden.webp", 1);
		// 더 최근이지만 탈퇴 회원
		long withdrawnMember = newMember();
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawnMember);
		long withdrawn = insertReview(withdrawnMember, storeId, BASE_TIME.plusDays(4), "VISIBLE");
		insertPhoto(withdrawn, storeId, "reviews/withdrawn.webp", 1);

		List<StoreThumbnailRow> rows = mapper.findThumbnails(List.of(storeId, noPhoto));

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).getStoreId()).isEqualTo(storeId);
		assertThat(rows.get(0).getImageKey()).isEqualTo("reviews/latest-1.webp");
	}

	@Test
	@DisplayName("사진 목록: 가게별 limit 장까지 최신 리뷰·리뷰 안 순서로 읽고, 숨김 리뷰·탈퇴 회원 사진은 뺀다")
	void findPhotoKeys() {
		long storeId = store("사진가게");
		long noPhoto = store("사진없음");
		long old = insertReview(memberId, storeId, BASE_TIME, "VISIBLE");
		insertPhoto(old, storeId, "reviews/old-1.webp", 1);
		insertPhoto(old, storeId, "reviews/old-2.webp", 2);
		long latest = insertReview(newMember(), storeId, BASE_TIME.plusDays(1), "VISIBLE");
		insertPhoto(latest, storeId, "reviews/latest-2.webp", 2);
		insertPhoto(latest, storeId, "reviews/latest-1.webp", 1);
		long hidden = insertReview(newMember(), storeId, BASE_TIME.plusDays(2), "HIDDEN");
		insertPhoto(hidden, storeId, "reviews/hidden.webp", 1);
		long withdrawnMember = newMember();
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawnMember);
		long withdrawn = insertReview(withdrawnMember, storeId, BASE_TIME.plusDays(3), "VISIBLE");
		insertPhoto(withdrawn, storeId, "reviews/withdrawn.webp", 1);

		List<StoreThumbnailRow> rows = mapper.findPhotoKeys(List.of(storeId, noPhoto), 3);

		assertThat(rows).extracting(StoreThumbnailRow::getImageKey)
			.containsExactly("reviews/latest-1.webp", "reviews/latest-2.webp", "reviews/old-1.webp");
		assertThat(rows).extracting(StoreThumbnailRow::getStoreId).containsOnly(storeId);
	}

	@Test
	@DisplayName("대표사진 값은 저장된 URL·조회 시각·좌표를 가게마다 읽는다")
	void findImageTargets() {
		long unchecked = store("조회전");
		long checked = store("조회됨");
		jdbc.update("UPDATE store SET lat = 37.5, lng = 126.9, image_url = 'https://img.test/1.jpg', "
			+ "image_checked_at = NOW() WHERE id = ?", checked);

		Map<Long, StoreImageTarget> targets = mapper.findImageTargets(List.of(unchecked, checked)).stream()
			.collect(Collectors.toMap(StoreImageTarget::getStoreId, target -> target));

		assertThat(targets.get(unchecked).getName()).isEqualTo("조회전");
		assertThat(targets.get(unchecked).getStatus()).isEqualTo(StoreStatus.OPEN);
		assertThat(targets.get(unchecked).getImageUrl()).isNull();
		assertThat(targets.get(unchecked).getImageCheckedAt()).isNull();
		assertThat(targets.get(checked).getImageUrl()).isEqualTo("https://img.test/1.jpg");
		assertThat(targets.get(checked).getImageCheckedAt()).isNotNull();
		assertThat(targets.get(checked).getLat()).isEqualByComparingTo("37.5");
	}

	@Test
	@DisplayName("ID 목록 카드: 폐업 가게도 status 로 포함하고, 점수가 없으면 평점 null·리뷰 수 0이며, 없는 ID 는 빠진다")
	void findCardsByIdsIncludesClosedStores() {
		long open = store("카드열림");
		long closed = insertStore("카드폐업", sigunguA, "CLOSED");
		long noScore = store("카드점수없음");
		setScore(open, "4.312", 57);
		setScore(closed, "4.000", 12);

		List<StoreCardRow> rows = mapper.findCardsByIds(List.of(open, closed, noScore, 999_999_999L));

		assertThat(rows).extracting(StoreCardRow::getStoreId).containsExactlyInAnyOrder(open, closed, noScore);
		StoreCardRow openRow = rows.stream().filter(r -> r.getStoreId() == open).findFirst().orElseThrow();
		assertThat(openRow.getName()).isEqualTo("카드열림");
		assertThat(openRow.getCategoryName()).isEqualTo("목록테스트분야");
		assertThat(openRow.getRegionName()).isEqualTo("목록테스트시도");
		assertThat(openRow.getWeightedScore()).isEqualByComparingTo("4.312");
		assertThat(openRow.getReviewCount()).isEqualTo(57);
		assertThat(rows.stream().filter(r -> r.getStoreId() == closed).findFirst().orElseThrow().getStatus())
			.isEqualTo(StoreStatus.CLOSED);
		StoreCardRow noScoreRow = rows.stream().filter(r -> r.getStoreId() == noScore).findFirst().orElseThrow();
		assertThat(noScoreRow.getWeightedScore()).isNull();
		assertThat(noScoreRow.getReviewCount()).isZero();
	}

	@Test
	@DisplayName("랭킹 배지는 최신 랭킹일에서 가장 좋은 순위 하나이고, 동순위면 범위가 넓은 쪽이다")
	void rankingBadge() {
		long storeId = store("랭킹가게");
		long outside = store("랭킹밖가게");
		// 옛 랭킹일의 1위는 무시된다
		insertRanking(storeId, LATEST_RANKING_DATE.minusDays(1), sigunguA, 0, 1);
		// 최신: 구 3위(분야), 시도 3위(전체) → 순위가 같으면 시도, 그리고 전체
		insertRanking(storeId, LATEST_RANKING_DATE, sigunguA, baseCategoryId, 3);
		insertRanking(storeId, LATEST_RANKING_DATE, sidoId, baseCategoryId, 3);
		insertRanking(storeId, LATEST_RANKING_DATE, sidoId, 0, 3);
		insertRanking(storeId, LATEST_RANKING_DATE, sigunguB, 0, 7);

		List<StoreRankingBadgeRow> rows = mapper.findRankingBadges(List.of(storeId, outside));

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).getStoreId()).isEqualTo(storeId);
		assertThat(rows.get(0).getRankNo()).isEqualTo(3);
		assertThat(rows.get(0).getRegionName()).isEqualTo("목록테스트시도");
		assertThat(rows.get(0).getCategoryName()).isEqualTo("전체");
	}

	@Test
	@DisplayName("BITE 100 배지는 가장 최근 선정 연도의 선정만 범위가 넓은 순으로 돌려준다")
	void bite100Badges() {
		long storeId = store("선정가게");
		insertBite100(storeId, 2025, sidoId, 0, 1);
		insertBite100(storeId, 2026, sigunguA, baseCategoryId, 2);
		insertBite100(storeId, 2026, sidoId, 0, 2);

		List<StoreBite100BadgeRow> rows = mapper.findBite100Badges(List.of(storeId));

		assertThat(rows).hasSize(2);
		assertThat(rows).allSatisfy(row -> assertThat(row.getAwardYear()).isEqualTo(2026));
		assertThat(rows.get(0).getRegionName()).isEqualTo("목록테스트시도");
		assertThat(rows.get(0).getCategoryName()).isEqualTo("전체");
		assertThat(rows.get(0).getConsecutiveYears()).isEqualTo(2);
		assertThat(rows.get(1).getRegionName()).isEqualTo("목록테스트A시");
		assertThat(rows.get(1).getCategoryName()).isEqualTo("목록테스트분야");
	}

	@Test
	@DisplayName("BITE 100 배지의 분야는 카테고리 ID 와 관계없이 전체 → 기본 → 특화 순이다") // AC-AWARD-003-03
	void bite100BadgesOrderByCategoryKind() {
		long storeId = store("분야순서가게");
		int laterBaseId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('목록테스트분야3', 'BASE')");
		insertBite100(storeId, 2026, sidoId, specialtyId, 1);
		insertBite100(storeId, 2026, sidoId, laterBaseId, 1);
		insertBite100(storeId, 2026, sidoId, 0, 1);

		assertThat(mapper.findBite100Badges(List.of(storeId)))
			.extracting(StoreBite100BadgeRow::getCategoryName)
			.containsExactly("전체", "목록테스트분야3", "목록테스트특화");
	}

	@Test
	@DisplayName("지난 연도에만 선정된 가게는 BITE 100 배지가 없다") // FUNC-AWARD-003
	void bite100BadgesExcludePastYearOnly() {
		long pastOnly = store("지난선정가게");
		long current = store("올해선정가게");
		insertBite100(pastOnly, 2025, sidoId, 0, 1);
		insertBite100(current, 2026, sigunguA, baseCategoryId, 1);

		assertThat(mapper.findBite100Badges(List.of(pastOnly))).isEmpty();
		assertThat(mapper.findBite100Badges(List.of(pastOnly, current)))
			.extracting(StoreBite100BadgeRow::getStoreId)
			.containsExactly(current);
	}

	@Test
	@DisplayName("외부 수상은 가게별로 최근 연도 순으로 돌려준다")
	void awards() {
		long storeId = store("수상가게");
		insertAward(storeId, "BLUE_RIBBON", "리본 1개", 2024);
		insertAward(storeId, "MICHELIN", "빕구르망", 2025);

		List<StoreAwardBadgeRow> rows = mapper.findAwards(List.of(storeId));

		assertThat(rows).extracting(StoreAwardBadgeRow::getAwardYear).containsExactly(2025, 2024);
		assertThat(rows.get(0).getAwardType()).isEqualTo(StoreAwardType.MICHELIN);
		assertThat(rows.get(0).getGrade()).isEqualTo("빕구르망");
	}

	// ---------- 검색어 미리보기 ----------

	@Test
	@DisplayName("미리보기: 이름이 검색어로 시작하는 가게가 먼저, 그다음 리뷰 수 많은 순이다 (AC-005-02)")
	void suggestOrder() {
		long contains = store("하나순서검증qz집");
		setScore(contains, "4.000", 99);
		long prefixFew = store("순서검증qz하나");
		setScore(prefixFew, "4.000", 1);
		long prefixMany = store("순서검증qz산다이메");
		setScore(prefixMany, "4.000", 20);

		List<StoreSuggestionRow> rows = mapper.suggest("순서검증qz", 10);

		assertThat(rows).extracting(StoreSuggestionRow::getStoreId)
			.containsSubsequence(prefixMany, prefixFew, contains);
	}

	@Test
	@DisplayName("미리보기: 폐업은 빠지고 휴업은 나오며, 응답에는 분야·지역 이름이 담긴다 (AC-005-03)")
	void suggestStatusAndFields() {
		long open = store("미리보기qz열림");
		long suspended = insertStore("미리보기qz휴업", sigunguB, "SUSPENDED");
		insertStore("미리보기qz폐업", sigunguA, "CLOSED");
		jdbc.update("UPDATE store SET road_address = '테스트로 2', jibun_address = '테스트동 2' WHERE id IN (?, ?)",
			open, suspended);

		List<StoreSuggestionRow> rows = mapper.suggest("미리보기qz", 10);

		assertThat(rows).extracting(StoreSuggestionRow::getStoreId).containsExactlyInAnyOrder(open, suspended);
		assertThat(rows).allSatisfy(row -> {
			assertThat(row.getCategoryName()).isEqualTo("목록테스트분야");
			assertThat(row.getRegionName()).isEqualTo("목록테스트시도");
			assertThat(row.getRoadAddress()).isEqualTo("테스트로 2");
			assertThat(row.getJibunAddress()).isEqualTo("테스트동 2");
		});
	}

	@Test
	@DisplayName("미리보기: % 를 입력해도 전체 가게가 나오지 않고 limit 만큼만 돌려준다 (AC-005-05)")
	void suggestEscapeAndLimit() {
		long percent = store("할인qz50%식당");
		store("할인qz50식당");
		store("제한qz가게1");
		store("제한qz가게2");
		store("제한qz가게3");

		assertThat(mapper.suggest("qz50!%", 10)).extracting(StoreSuggestionRow::getStoreId).containsExactly(percent);
		assertThat(mapper.suggest("제한qz가게", 2)).hasSize(2);
	}
}
