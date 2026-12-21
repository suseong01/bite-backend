package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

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

import com.suseong01.bite.domain.store.dto.StorePhotoCondition;
import com.suseong01.bite.domain.store.dto.StorePhotoRow;

/**
 * 가게 사진 더보기 매퍼 SQL 확인. FUNC-STORE-017, AC-STORE-017-01·02
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 테스트가 새로 만든 가게의 ID 로만 조회하므로 개발 DB의 실제 데이터와 섞이지 않는다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StorePhotoMapperTest {

	private static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 1, 12, 0, 0);

	@Autowired
	private StorePhotoMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int regionId;
	private long storeId;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('상세테스트분야', 'BASE')");
		regionId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('상세테스트시도', 'SIDO')");
		storeId = insertStore("상세테스트가게", "OPEN");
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

	private long newMember(String status) {
		int n = ++seq;
		return insertAndGetId("INSERT INTO member (email, nickname, status) VALUES (?, ?, ?)",
			"sd-" + n + "@test.local", "상세회원" + n, status);
	}

	private long insertStore(String name, String status) {
		int n = ++seq;
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at) "
			+ "VALUES (?, ?, ?, ?, ?, NOW())", "SD-" + n, name, categoryId, regionId, status);
	}

	private long insertReview(long member, long targetStoreId, LocalDateTime createdAt, String status) {
		return insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, "
			+ "status, created_at) VALUES (?, ?, 4.0, '맛있다', 'GPS', ?, ?)", member, targetStoreId, status,
			createdAt);
	}

	private long insertPhoto(Long reviewId, long member, long targetStoreId, String key, Integer sortOrder) {
		return insertAndGetId("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order) "
			+ "VALUES (?, ?, ?, ?, ?)", reviewId, member, targetStoreId, key, sortOrder);
	}

	private StorePhotoCondition photos(long targetStoreId, int page, int size) {
		return new StorePhotoCondition(targetStoreId, page, size);
	}

	private List<String> keys(StorePhotoCondition condition) {
		return mapper.findPhotos(condition).stream().map(StorePhotoRow::getImageKey).toList();
	}

	// ---------- 사진 더보기 ----------

	@Test
	@DisplayName("공개 리뷰의 사진만 나온다: 숨김 리뷰, 탈퇴 회원 리뷰, 리뷰에 연결되지 않은 사진, 다른 가게 사진은 뺀다 (AC-017-02)")
	void onlyVisibleReviewPhotos() {
		long writer = newMember("ACTIVE");
		long withdrawn = newMember("WITHDRAWN");
		long hiddenWriter = newMember("ACTIVE");
		long otherWriter = newMember("ACTIVE");
		long otherStore = insertStore("다른가게", "OPEN");
		long visible = insertReview(writer, storeId, BASE_TIME, "VISIBLE");
		long gone = insertReview(withdrawn, storeId, BASE_TIME.plusMinutes(1), "VISIBLE");
		long hidden = insertReview(hiddenWriter, storeId, BASE_TIME.plusMinutes(2), "HIDDEN");
		long other = insertReview(otherWriter, otherStore, BASE_TIME.plusMinutes(3), "VISIBLE");
		insertPhoto(visible, writer, storeId, "ok.webp", 1);
		insertPhoto(gone, withdrawn, storeId, "withdrawn.webp", 1);
		insertPhoto(hidden, hiddenWriter, storeId, "hidden.webp", 1);
		insertPhoto(other, otherWriter, otherStore, "other-store.webp", 1);
		insertPhoto(null, writer, storeId, "unlinked.webp", null);

		assertThat(keys(photos(storeId, 0, 20))).containsExactly("ok.webp");
		assertThat(mapper.countPhotos(photos(storeId, 0, 20))).isEqualTo(1);
	}

	@Test
	@DisplayName("리뷰 작성 시각 내림차순, 같은 리뷰 안에서는 sort_order 오름차순이다")
	void orderedByReviewTimeThenSortOrder() {
		long older = newMember("ACTIVE");
		long newer = newMember("ACTIVE");
		long oldReview = insertReview(older, storeId, BASE_TIME, "VISIBLE");
		long newReview = insertReview(newer, storeId, BASE_TIME.plusHours(1), "VISIBLE");
		// 일부러 sort_order 가 뒤바뀐 순서로 넣는다
		insertPhoto(oldReview, older, storeId, "old-2.webp", 2);
		insertPhoto(oldReview, older, storeId, "old-1.webp", 1);
		insertPhoto(newReview, newer, storeId, "new-2.webp", 2);
		insertPhoto(newReview, newer, storeId, "new-1.webp", 1);

		assertThat(keys(photos(storeId, 0, 20)))
			.containsExactly("new-1.webp", "new-2.webp", "old-1.webp", "old-2.webp");
	}

	@Test
	@DisplayName("행에 사진 ID·리뷰 ID·순서·리뷰 작성 시각이 담긴다")
	void rowFields() {
		long writer = newMember("ACTIVE");
		long review = insertReview(writer, storeId, BASE_TIME, "VISIBLE");
		long photoId = insertPhoto(review, writer, storeId, "reviews/1.webp", 3);

		StorePhotoRow row = mapper.findPhotos(photos(storeId, 0, 20)).get(0);

		assertThat(row.getPhotoId()).isEqualTo(photoId);
		assertThat(row.getImageKey()).isEqualTo("reviews/1.webp");
		assertThat(row.getReviewId()).isEqualTo(review);
		assertThat(row.getSortOrder()).isEqualTo(3);
		assertThat(row.getCreatedAt()).isEqualTo(BASE_TIME);
	}

	@Test
	@DisplayName("페이지를 나누면 겹치거나 빠지는 사진 없이 이어지고 전체 수는 페이지와 무관하다")
	void paging() {
		long writer = newMember("ACTIVE");
		long review = insertReview(writer, storeId, BASE_TIME, "VISIBLE");
		for (int order = 1; order <= 5; order++) {
			insertPhoto(review, writer, storeId, "p-" + order + ".webp", order);
		}

		assertThat(keys(photos(storeId, 0, 2))).containsExactly("p-1.webp", "p-2.webp");
		assertThat(keys(photos(storeId, 1, 2))).containsExactly("p-3.webp", "p-4.webp");
		assertThat(keys(photos(storeId, 2, 2))).containsExactly("p-5.webp");
		assertThat(keys(photos(storeId, 3, 2))).isEmpty();
		assertThat(mapper.countPhotos(photos(storeId, 1, 2))).isEqualTo(5);
	}

	@Test
	@DisplayName("사진이 없는 가게는 빈 목록이고 전체 수는 0")
	void noPhotos() {
		assertThat(mapper.findPhotos(photos(storeId, 0, 20))).isEmpty();
		assertThat(mapper.countPhotos(photos(storeId, 0, 20))).isZero();
	}

	@Test
	@DisplayName("폐업 가게의 사진도 조회된다")
	void closedStorePhotos() {
		long closedStore = insertStore("폐업가게", "CLOSED");
		long writer = newMember("ACTIVE");
		long review = insertReview(writer, closedStore, BASE_TIME, "VISIBLE");
		insertPhoto(review, writer, closedStore, "closed.webp", 1);

		assertThat(keys(photos(closedStore, 0, 20))).containsExactly("closed.webp");
	}

	@Test
	@DisplayName("첫 사진은 가게 목록의 대표 사진(thumbnail)과 같은 규칙으로 고른 사진이다")
	void firstPhotoMatchesThumbnailRule() {
		long first = newMember("ACTIVE");
		long second = newMember("ACTIVE");
		long oldReview = insertReview(first, storeId, BASE_TIME, "VISIBLE");
		long newReview = insertReview(second, storeId, BASE_TIME.plusDays(1), "VISIBLE");
		insertPhoto(oldReview, first, storeId, "old.webp", 1);
		insertPhoto(newReview, second, storeId, "new-1.webp", 1);
		insertPhoto(newReview, second, storeId, "new-2.webp", 2);

		String thumbnail = jdbc.queryForObject("""
			SELECT t.image_key FROM (
			    SELECT p.image_key,
			           ROW_NUMBER() OVER (PARTITION BY r.store_id
			                              ORDER BY r.created_at DESC, r.id DESC, p.sort_order ASC) AS rn
			    FROM review r JOIN review_photo p ON p.review_id = r.id JOIN member m ON m.id = r.member_id
			    WHERE r.status = 'VISIBLE' AND m.status = 'ACTIVE' AND r.store_id = ?) t
			WHERE t.rn = 1""", String.class, storeId);

		assertThat(keys(photos(storeId, 0, 1))).containsExactly(thumbnail).containsExactly("new-1.webp");
	}
}
