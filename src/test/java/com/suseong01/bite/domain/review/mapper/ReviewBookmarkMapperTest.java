package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

import com.suseong01.bite.domain.review.dto.ReviewBookmarkRow;

/**
 * 리뷰 북마크 매퍼 SQL 확인. FUNC-MYP-005. 실행 중인 MySQL 이 필요하고 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewBookmarkMapperTest {

	@Autowired
	private ReviewBookmarkMapper bookmarkMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long me;
	private long storeId;
	private int seq;

	@BeforeEach
	void setUp() {
		long categoryId = insert("INSERT INTO category (name, kind) VALUES ('북마크테스트분야', 'BASE')");
		long regionId = insert("INSERT INTO region (name, level) VALUES ('북마크테스트시도', 'SIDO')");
		storeId = insert("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES ('BOOKMARK-1', '북마크테스트가게', ?, ?, NOW())", categoryId, regionId);
		me = member();
	}

	private long insert(String sql, Object... args) {
		jdbc.update(sql, args);
		return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
	}

	private long member() {
		int n = ++seq;
		return insert("INSERT INTO member (email, nickname) VALUES (?, ?)", "bm-" + n + "@test.local",
			"북마크회원" + n);
	}

	private long review(long author, String status) {
		return insert("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, status) "
			+ "VALUES (?, ?, 4.5, '본문', 'GPS', ?)", author, storeId, status);
	}

	@Test
	@DisplayName("두 번 등록해도 1건이고 처음 시각이 남는다. 해제는 없어도 된다 (AC-MYP-005-01·02)")
	void idempotent() {
		long reviewId = review(member(), "VISIBLE");
		bookmarkMapper.insert(me, reviewId);
		jdbc.update("UPDATE review_bookmark SET created_at = '2026-12-01 09:00:00' WHERE member_id = ?", me);
		bookmarkMapper.insert(me, reviewId);

		assertThat(bookmarkMapper.count(me)).isEqualTo(1);
		assertThat(bookmarkMapper.findCreatedAt(me, reviewId)).isEqualTo("2026-12-01T09:00:00");
		bookmarkMapper.delete(me, reviewId);
		bookmarkMapper.delete(me, reviewId);
		assertThat(bookmarkMapper.count(me)).isZero();
	}

	@Test
	@DisplayName("숨김·탈퇴 회원 리뷰는 등록할 수 없고 목록과 개수에서 빠진다 (AC-MYP-005-03·04·05)")
	void visibleOnly() {
		long older = review(member(), "VISIBLE");
		long newer = review(member(), "VISIBLE");
		long hidden = review(member(), "HIDDEN");
		long withdrawnAuthor = member();
		long withdrawn = review(withdrawnAuthor, "VISIBLE");
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", withdrawnAuthor);
		for (long reviewId : new long[] {older, newer, hidden, withdrawn}) {
			bookmarkMapper.insert(me, reviewId);
		}
		jdbc.update("UPDATE review_bookmark SET created_at = '2026-12-01 09:00:00' WHERE review_id = ?", older);
		jdbc.update("UPDATE review_bookmark SET created_at = '2026-12-02 09:00:00' WHERE review_id = ?", newer);

		assertThat(bookmarkMapper.existsBookmarkable(older)).isTrue();
		assertThat(bookmarkMapper.existsBookmarkable(hidden)).isFalse();
		assertThat(bookmarkMapper.existsBookmarkable(withdrawn)).isFalse();
		assertThat(bookmarkMapper.findPage(me, 0, 20)).extracting(ReviewBookmarkRow::getReviewId)
			.containsExactly(newer, older);
		assertThat(bookmarkMapper.findPage(me, 0, 20).get(0).getStoreName()).isEqualTo("북마크테스트가게");
		assertThat(bookmarkMapper.count(me)).isEqualTo(2);
	}
}
