package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.review.dto.ReviewExpertRow;
import com.suseong01.bite.domain.review.dto.ReviewListPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewListRow;
import com.suseong01.bite.domain.review.dto.ReviewListSortDirection;
import com.suseong01.bite.domain.review.dto.ReviewListSortField;
import com.suseong01.bite.domain.review.dto.ReviewMenuRow;
import com.suseong01.bite.domain.review.dto.ReviewMyListCondition;
import com.suseong01.bite.domain.review.dto.ReviewMyRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 리뷰 목록 매퍼 SQL 확인. FUNC-REVIEW-005, FUNC-REVIEW-006, FUNC-REVIEW-008, FUNC-REVIEW-009
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewListMapperTest {

	private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 1, 12, 0, 0);

	@Autowired
	private ReviewListMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int baseCategoryId;
	private int regionId;
	private long storeId;
	private long otherStoreId;
	private int memberSeq;

	@BeforeEach
	void setUp() {
		baseCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('리뷰목록테스트분야', 'BASE')");
		regionId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('리뷰목록테스트지역', 'SIGUNGU')");
		storeId = insertStore("RL-STORE-1", "리뷰목록가게1");
		otherStoreId = insertStore("RL-STORE-2", "리뷰목록가게2");
	}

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

	private long insertStore(String sourceKey, String name) {
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES (?, ?, ?, ?, NOW())", sourceKey, name, baseCategoryId, regionId);
	}

	/** 같은 가게에는 회원당 리뷰 하나라서 리뷰마다 새 회원을 만든다 */
	private long newMember() {
		int n = ++memberSeq;
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES (?, ?)", "rl-" + n + "@test.local",
			"리뷰목록회원" + n);
	}

	private long insertReview(long member, long store, String rating, LocalDateTime createdAt, String status) {
		return insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, "
			+ "status, created_at) VALUES (?, ?, ?, '맛있다', 'GPS', ?, ?)", member, store, new BigDecimal(rating),
			status, createdAt);
	}

	/** 공개 리뷰를 새 회원으로 하나 만든다. createdAt 은 BASE_TIME 에서 minutesAfter 분 뒤 */
	private long visibleReview(long store, String rating, int minutesAfter) {
		return insertReview(newMember(), store, rating, BASE_TIME.plusMinutes(minutesAfter), "VISIBLE");
	}

	private void setWeight(long reviewId, String weight) {
		jdbc.update("INSERT INTO review_weight (review_id, adjusted_rating, weight, calculated_at) "
			+ "VALUES (?, 4.000, ?, NOW())", reviewId, new BigDecimal(weight));
	}

	private List<Long> pageIds(ReviewListSortField field, ReviewListSortDirection direction, long offset, int size) {
		return mapper.findPage(storeId, field, direction, offset, size).stream().map(ReviewListRow::getReviewId)
			.toList();
	}

	@Test
	@DisplayName("scope=FOLLOWING 조건은 팔로우한 작성자의 공개 리뷰만 최신순으로 남긴다 (AC-FOLLOW-004-02)")
	void followingFeed() {
		long me = newMember();
		long followed = newMember();
		long older = insertReview(followed, storeId, "4.0", BASE_TIME, "VISIBLE");
		long newer = insertReview(followed, otherStoreId, "4.0", BASE_TIME.plusMinutes(1), "VISIBLE");
		visibleReview(storeId, "4.0", 2);
		jdbc.update("INSERT INTO member_follow (follower_id, following_id) VALUES (?, ?)", me, followed);

		assertThat(mapper.findFeed(baseCategoryId, me, 0, 20)).extracting(ReviewListRow::getReviewId)
			.containsExactly(newer, older);
		assertThat(mapper.countFeed(baseCategoryId, me)).isEqualTo(2);

		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", followed);
		// 같은 조건은 MyBatis 1차 캐시가 답하므로 size 를 바꿔 다시 조회한다
		assertThat(mapper.findFeed(baseCategoryId, me, 0, 10)).isEmpty();
	}

	@Test
	@DisplayName("회원별 목록은 그 회원의 공개 리뷰만 최신순이다 (AC-FOLLOW-003-03)")
	void reviewsByMember() {
		long reviewer = newMember();
		long older = insertReview(reviewer, storeId, "4.0", BASE_TIME, "VISIBLE");
		long newer = insertReview(reviewer, otherStoreId, "4.0", BASE_TIME.plusMinutes(1), "VISIBLE");
		long third = insertStore("RL-STORE-3", "리뷰목록가게3");
		insertReview(reviewer, third, "4.0", BASE_TIME.plusMinutes(2), "HIDDEN");
		visibleReview(storeId, "4.0", 3);

		assertThat(mapper.findByMember(reviewer, 0, 20)).extracting(ReviewListRow::getReviewId)
			.containsExactly(newer, older);
		assertThat(mapper.countByMember(reviewer)).isEqualTo(2);
	}

	@Test
	@DisplayName("숨김 리뷰·탈퇴 회원 리뷰·다른 가게 리뷰는 목록과 건수에서 빠진다 (AC-005-01)")
	void filtersOutInvisible() {
		long visible = visibleReview(storeId, "4.0", 0);
		insertReview(newMember(), storeId, "4.0", BASE_TIME, "HIDDEN");
		long withdrawn = newMember();
		insertReview(withdrawn, storeId, "4.0", BASE_TIME, "VISIBLE");
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawn);
		visibleReview(otherStoreId, "4.0", 0);

		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20))
			.containsExactly(visible);
		assertThat(mapper.countByStore(storeId)).isEqualTo(1);
		assertThat(mapper.countByStore(otherStoreId)).isEqualTo(1);
	}

	@Test
	@DisplayName("리뷰가 없는 가게는 빈 목록과 0건이다")
	void emptyStore() {
		assertThat(mapper.findPage(storeId, ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20))
			.isEmpty();
		assertThat(mapper.countByStore(storeId)).isZero();
	}

	@Test
	@DisplayName("한 행에 리뷰·작성자·가게·반영도가 담긴다")
	void rowContents() {
		long review = visibleReview(storeId, "4.5", 0);
		setWeight(review, "2.150");

		ReviewListRow row = mapper.findPage(storeId, ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20)
			.get(0);

		assertThat(row.getReviewId()).isEqualTo(review);
		assertThat(row.getRating()).isEqualByComparingTo("4.5");
		assertThat(row.getContent()).isEqualTo("맛있다");
		assertThat(row.getCreatedAt()).isEqualTo(BASE_TIME);
		assertThat(row.getNickname()).startsWith("리뷰목록회원");
		assertThat(row.getProfileImageKey()).isNull();
		assertThat(row.getStoreId()).isEqualTo(storeId);
		assertThat(row.getStoreName()).isEqualTo("리뷰목록가게1");
		assertThat(row.getWeight()).isEqualByComparingTo("2.150");
	}

	@Test
	@DisplayName("최신순·오래된순 정렬")
	void sortByCreatedAt() {
		long oldest = visibleReview(storeId, "3.0", 0);
		long middle = visibleReview(storeId, "5.0", 10);
		long newest = visibleReview(storeId, "1.0", 20);

		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20))
			.containsExactly(newest, middle, oldest);
		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.ASC, 0, 20))
			.containsExactly(oldest, middle, newest);
	}

	@Test
	@DisplayName("별점 정렬에서 별점이 같으면 reviewId 내림차순")
	void sortByRatingWithTie() {
		long low = visibleReview(storeId, "2.0", 0);
		long highFirst = visibleReview(storeId, "4.5", 1);
		long highSecond = visibleReview(storeId, "4.5", 2);

		assertThat(pageIds(ReviewListSortField.RATING, ReviewListSortDirection.DESC, 0, 20))
			.containsExactly(highSecond, highFirst, low);
		// 오름차순이어도 같은 별점끼리는 reviewId 내림차순이다
		assertThat(pageIds(ReviewListSortField.RATING, ReviewListSortDirection.ASC, 0, 20))
			.containsExactly(low, highSecond, highFirst);
	}

	@Test
	@DisplayName("반영도 정렬에서 weight 가 null 인 리뷰는 내림·오름 모두 맨 뒤다 (AC-005-02)")
	void sortByWeightNullLast() {
		long heavy = visibleReview(storeId, "4.0", 0);
		long light = visibleReview(storeId, "4.0", 1);
		long noWeightOld = visibleReview(storeId, "4.0", 2);
		long noWeightNew = visibleReview(storeId, "4.0", 3);
		setWeight(heavy, "2.500");
		setWeight(light, "0.800");

		assertThat(pageIds(ReviewListSortField.WEIGHT, ReviewListSortDirection.DESC, 0, 20))
			.containsExactly(heavy, light, noWeightNew, noWeightOld);
		assertThat(pageIds(ReviewListSortField.WEIGHT, ReviewListSortDirection.ASC, 0, 20))
			.containsExactly(light, heavy, noWeightNew, noWeightOld);
	}

	@Test
	@DisplayName("반영도가 같으면 reviewId 내림차순")
	void sortByWeightTie() {
		long first = visibleReview(storeId, "4.0", 0);
		long second = visibleReview(storeId, "4.0", 1);
		setWeight(first, "1.000");
		setWeight(second, "1.000");

		assertThat(pageIds(ReviewListSortField.WEIGHT, ReviewListSortDirection.DESC, 0, 20))
			.containsExactly(second, first);
	}

	@Test
	@DisplayName("offset·size 로 나눠 읽어도 겹치거나 빠지지 않고, 건수는 페이지와 무관하다")
	void paging() {
		long r1 = visibleReview(storeId, "4.0", 0);
		long r2 = visibleReview(storeId, "4.0", 1);
		long r3 = visibleReview(storeId, "4.0", 2);
		long r4 = visibleReview(storeId, "4.0", 3);
		long r5 = visibleReview(storeId, "4.0", 4);

		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 2)).containsExactly(r5, r4);
		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 2, 2)).containsExactly(r3, r2);
		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 4, 2)).containsExactly(r1);
		assertThat(pageIds(ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 6, 2)).isEmpty();
		assertThat(mapper.countByStore(storeId)).isEqualTo(5);
	}

	@Test
	@DisplayName("메뉴는 여러 리뷰를 한 번에 읽고 리뷰 ID·입력 순서로 나온다")
	void menus() {
		long r1 = visibleReview(storeId, "4.0", 0);
		long r2 = visibleReview(storeId, "4.0", 1);
		long noMenu = visibleReview(storeId, "4.0", 2);
		jdbc.update("INSERT INTO review_menu (review_id, menu_name) VALUES (?, '교자'), (?, '시오라멘'), (?, '맥주')",
			r2, r1, r1);

		List<ReviewMenuRow> rows = mapper.findMenus(List.of(r2, r1, noMenu));

		assertThat(rows).extracting(ReviewMenuRow::getReviewId).containsExactly(r1, r1, r2);
		assertThat(rows).extracting(ReviewMenuRow::getMenuName).containsExactly("시오라멘", "맥주", "교자");
	}

	@Test
	@DisplayName("사진은 여러 리뷰를 한 번에 읽고 리뷰 ID·sort_order 순이며 미연결 사진은 빠진다")
	void photos() {
		long r1 = visibleReview(storeId, "4.0", 0);
		long r2 = visibleReview(storeId, "4.0", 1);
		long member = newMember();
		long second = insertPhoto(member, r1, "reviews/test/b.jpg", 2);
		long first = insertPhoto(member, r1, "reviews/test/a.jpg", 1);
		long other = insertPhoto(member, r2, "reviews/test/c.jpg", 1);
		jdbc.update("INSERT INTO review_photo (member_id, store_id, image_key) VALUES (?, ?, 'reviews/test/none.jpg')",
			member, storeId);

		List<ReviewListPhotoRow> rows = mapper.findPhotos(List.of(r2, r1));

		assertThat(rows).extracting(ReviewListPhotoRow::getPhotoId).containsExactly(first, second, other);
		assertThat(rows).extracting(ReviewListPhotoRow::getSortOrder).containsExactly(1, 2, 1);
		assertThat(rows.get(0).getReviewId()).isEqualTo(r1);
		assertThat(rows.get(0).getImageKey()).isEqualTo("reviews/test/a.jpg");
	}

	private long insertPhoto(long member, long review, String imageKey, int sortOrder) {
		return insertAndGetId("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order) "
			+ "VALUES (?, ?, ?, ?, ?)", review, member, storeId, imageKey, sortOrder);
	}

	@Test
	@DisplayName("전문 분야는 여러 리뷰어를 한 번에 읽고 회원별로 리뷰 수 많은 순이다")
	void experts() {
		long memberA = newMember();
		long memberB = newMember();
		long noStats = newMember();
		int second = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('리뷰목록테스트분야2', 'BASE')");
		jdbc.update("INSERT INTO reviewer_expertise (member_id, category_id, review_count, weight, calculated_at) "
			+ "VALUES (?, ?, 2, 1.0, NOW()), (?, ?, 5, 1.5, NOW()), (?, ?, 1, 1.0, NOW())",
			memberA, baseCategoryId, memberA, second, memberB, baseCategoryId);

		List<ReviewExpertRow> rows = mapper.findExperts(List.of(memberA, memberB, noStats));

		assertThat(rows).extracting(ReviewExpertRow::getMemberId)
			.containsExactly(memberA, memberA, memberB);
		assertThat(rows).extracting(ReviewExpertRow::getCategoryName)
			.containsExactly("리뷰목록테스트분야2", "리뷰목록테스트분야", "리뷰목록테스트분야");
	}

	@Test
	@DisplayName("북마크는 이 회원이 한 것만 돌려주고 다른 회원의 북마크는 섞이지 않는다")
	void bookmarks() {
		long r1 = visibleReview(storeId, "4.0", 0);
		long r2 = visibleReview(storeId, "4.0", 1);
		long r3 = visibleReview(storeId, "4.0", 2);
		long me = newMember();
		long someoneElse = newMember();
		jdbc.update("INSERT INTO review_bookmark (member_id, review_id) VALUES (?, ?), (?, ?), (?, ?)",
			me, r1, me, r3, someoneElse, r2);

		assertThat(mapper.findBookmarkedReviewIds(me, List.of(r1, r2, r3))).containsExactlyInAnyOrder(r1, r3);
		assertThat(mapper.findBookmarkedReviewIds(someoneElse, List.of(r1, r2, r3))).containsExactly(r2);
		assertThat(mapper.findBookmarkedReviewIds(me, List.of(r2))).isEmpty();
	}

	private long maxReviewId() {
		return jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM review", Long.class);
	}

	private ReviewMyListCondition mine(long member, ReviewListSortField field, ReviewListSortDirection direction) {
		return new ReviewMyListCondition(member, null, null, null, null, null, field, direction, 0, 20);
	}

	private List<Long> mineIds(ReviewMyListCondition condition) {
		return mapper.findMine(condition).stream().map(ReviewMyRow::getReviewId).toList();
	}

	@Test
	@DisplayName("전체 피드는 가게를 가리지 않고 최신순이며 숨김·탈퇴 회원 리뷰를 뺀다 (AC-006-01·02)")
	void feed() {
		long older = visibleReview(storeId, "4.0", 0);
		long newer = visibleReview(otherStoreId, "4.0", 10);
		insertReview(newMember(), storeId, "4.0", BASE_TIME, "HIDDEN");
		long withdrawn = newMember();
		insertReview(withdrawn, storeId, "4.0", BASE_TIME, "VISIBLE");
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawn);

		// 테스트 전용 분야로 걸러 DB 에 있는 다른 리뷰와 섞이지 않게 한다
		assertThat(mapper.findFeed(baseCategoryId, null, 0, 20)).extracting(ReviewListRow::getReviewId)
			.containsExactly(newer, older);
		assertThat(mapper.findFeed(baseCategoryId, null, 1, 20)).extracting(ReviewListRow::getReviewId)
			.containsExactly(older);
		assertThat(mapper.countFeed(baseCategoryId, null)).isEqualTo(2);
		assertThat(mapper.countFeed(null, null)).isGreaterThanOrEqualTo(2);
	}

	@Test
	@DisplayName("실시간 띠는 after 보다 큰 ID 만 내림차순으로 limit 개까지 (AC-008-01·03)")
	void live() {
		long before = maxReviewId();
		long first = visibleReview(storeId, "4.0", 0);
		long second = visibleReview(storeId, "4.0", 1);
		insertReview(newMember(), storeId, "4.0", BASE_TIME, "HIDDEN");

		assertThat(mapper.findLive(before, 20)).extracting(ReviewListRow::getReviewId)
			.containsExactly(second, first);
		assertThat(mapper.findLive(first, 20)).extracting(ReviewListRow::getReviewId).containsExactly(second);
		assertThat(mapper.findLive(before, 1)).extracting(ReviewListRow::getReviewId).containsExactly(second);
		assertThat(mapper.findLive(second + 1000, 20)).isEmpty();
		assertThat(mapper.findLive(null, 20)).isNotEmpty();
	}

	@Test
	@DisplayName("내 리뷰는 본인 것만 나오고 숨김 리뷰도 상태와 함께 담긴다 (AC-009-01·05)")
	void mineRows() {
		long me = newMember();
		long visible = insertReview(me, storeId, "4.0", BASE_TIME, "VISIBLE");
		long hidden = insertReview(me, otherStoreId, "3.0", BASE_TIME.plusMinutes(1), "HIDDEN");
		visibleReview(storeId, "4.0", 0);
		jdbc.update("UPDATE store SET jibun_address = ?, road_address = ? WHERE id = ?", "지번주소", "도로명주소", storeId);
		ReviewMyListCondition condition = mine(me, ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC);

		List<ReviewMyRow> rows = mapper.findMine(condition);

		assertThat(rows).extracting(ReviewMyRow::getReviewId).containsExactly(hidden, visible);
		assertThat(rows).extracting(ReviewMyRow::getStatus)
			.containsExactly(ReviewStatus.HIDDEN, ReviewStatus.VISIBLE);
		assertThat(rows.get(1).getCategoryName()).isEqualTo("리뷰목록테스트분야");
		assertThat(rows.get(1).getRegionName()).isEqualTo("리뷰목록테스트지역");
		assertThat(rows.get(1).getStoreStatus()).isEqualTo(StoreStatus.OPEN);
		assertThat(rows.get(1).getJibunAddress()).isEqualTo("지번주소");
		assertThat(rows.get(1).getRoadAddress()).isEqualTo("도로명주소");
		assertThat(rows.get(1).getStoreName()).isEqualTo("리뷰목록가게1");
		assertThat(rows.get(1).getLat()).isNull();
		assertThat(rows.get(1).getLng()).isNull();
		assertThat(mapper.countMine(condition)).isEqualTo(2);
	}

	@Test
	@DisplayName("지역 이름은 서울이면 구, 그 외는 상위 시도다")
	void mineRegionName() {
		long me = newMember();
		insertReview(me, storeId, "4.0", BASE_TIME, "VISIBLE");
		ReviewMyListCondition condition = mine(me, ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC);

		long sido = insertAndGetId("INSERT INTO region (name, level) VALUES ('리뷰목록테스트도', 'SIDO')");
		jdbc.update("UPDATE region SET parent_id = ? WHERE id = ?", sido, regionId);
		assertThat(mapper.findMine(condition).get(0).getRegionName()).isEqualTo("리뷰목록테스트도");

		long seoul = insertAndGetId("INSERT INTO region (name, level) VALUES ('서울특별시', 'SIDO')");
		jdbc.update("UPDATE region SET parent_id = ? WHERE id = ?", seoul, regionId);
		// JdbcTemplate 으로 바꾼 값은 MyBatis 1차 캐시가 모르므로 size 를 달리해 다시 읽게 한다
		ReviewMyListCondition again = new ReviewMyListCondition(me, null, null, null, null, null,
			ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 19);
		assertThat(mapper.findMine(again).get(0).getRegionName()).isEqualTo("리뷰목록테스트지역");
	}

	@Test
	@DisplayName("내 리뷰 필터: 작성 연도, 별점 구간(양 끝 포함), 기본 카테고리 (AC-009-02·03)")
	void mineFilters() {
		long me = newMember();
		long thirdStore = insertStore("RL-STORE-3", "리뷰목록가게3");
		long lastYear = insertReview(me, storeId, "3.4", LocalDateTime.of(2025, 12, 31, 23, 59, 59), "VISIBLE");
		long low = insertReview(me, otherStoreId, "3.5", LocalDateTime.of(2026, 1, 1, 0, 0), "VISIBLE");
		long high = insertReview(me, thirdStore, "3.9", BASE_TIME, "VISIBLE");

		ReviewMyListCondition thisYear = new ReviewMyListCondition(me, LocalDateTime.of(2026, 1, 1, 0, 0),
			LocalDateTime.of(2027, 1, 1, 0, 0), null, null, null, ReviewListSortField.CREATED_AT,
			ReviewListSortDirection.DESC, 0, 20);
		ReviewMyListCondition range = new ReviewMyListCondition(me, null, null, baseCategoryId, new BigDecimal("3.5"),
			new BigDecimal("3.9"), ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20);

		assertThat(mineIds(thisYear)).containsExactly(high, low).doesNotContain(lastYear);
		assertThat(mineIds(range)).containsExactly(high, low);
		assertThat(mapper.countMine(range)).isEqualTo(2);
		assertThat(mineIds(new ReviewMyListCondition(me, null, null, baseCategoryId + 100000, null, null,
			ReviewListSortField.CREATED_AT, ReviewListSortDirection.DESC, 0, 20))).isEmpty();
	}

	@Test
	@DisplayName("내 리뷰 정렬과 페이징: 별점이 같으면 reviewId 내림차순")
	void mineSort() {
		long me = newMember();
		long thirdStore = insertStore("RL-STORE-3", "리뷰목록가게3");
		long first = insertReview(me, storeId, "4.5", BASE_TIME, "VISIBLE");
		long second = insertReview(me, otherStoreId, "4.5", BASE_TIME.plusMinutes(1), "VISIBLE");
		long low = insertReview(me, thirdStore, "2.0", BASE_TIME.plusMinutes(2), "VISIBLE");

		assertThat(mineIds(mine(me, ReviewListSortField.RATING, ReviewListSortDirection.DESC)))
			.containsExactly(second, first, low);
		assertThat(mineIds(mine(me, ReviewListSortField.RATING, ReviewListSortDirection.ASC)))
			.containsExactly(low, second, first);
		assertThat(mineIds(mine(me, ReviewListSortField.CREATED_AT, ReviewListSortDirection.ASC)))
			.containsExactly(first, second, low);
		assertThat(mineIds(new ReviewMyListCondition(me, null, null, null, null, null, ReviewListSortField.CREATED_AT,
			ReviewListSortDirection.DESC, 1, 2))).containsExactly(first);
	}
}
