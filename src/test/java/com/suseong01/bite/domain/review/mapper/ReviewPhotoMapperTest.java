package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

/**
 * 미연결 사진 정리 SQL 확인. FUNC-REVIEW-002, AC-REVIEW-002-05
 * 실행 중인 MySQL이 필요하다. 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewPhotoMapperTest {

	@Autowired
	private ReviewPhotoMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long memberId;
	private long storeId;
	private long reviewId;
	/** 개발 DB 에 이미 있는 사진이 결과에 섞이지 않게 이 id 다음부터 조회한다 */
	private long baseId;

	@BeforeEach
	void setUp() {
		long categoryId = insertAndGetId("INSERT INTO category (name, kind) VALUES ('사진정리테스트분야', 'BASE')");
		long regionId = insertAndGetId("INSERT INTO region (name, level) VALUES ('사진정리테스트지역', 'SIGUNGU')");
		memberId = insertAndGetId(
			"INSERT INTO member (email, nickname) VALUES ('photo-cleanup@test.local', '사진정리회원')");
		storeId = insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, synced_at) VALUES ("
			+ "'PC-STORE-1', '사진정리가게', " + categoryId + ", " + regionId + ", NOW())");
		reviewId = insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by) "
			+ "VALUES (" + memberId + ", " + storeId + ", 4.0, '맛있다', 'GPS')");
		baseId = insertPhoto("NULL", 0);
	}

	private long insertAndGetId(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().longValue();
	}

	private long insertPhoto(String review, int ageMinutes) {
		return insertAndGetId("INSERT INTO review_photo (review_id, member_id, store_id, image_key, created_at) "
			+ "VALUES (" + review + ", " + memberId + ", " + storeId + ", 'reviews/test/cleanup.jpg', "
			+ "NOW() - INTERVAL " + ageMinutes + " MINUTE)");
	}

	@Test
	@DisplayName("24시간 지난 미연결 사진만 id 순으로 limit 개 찾는다")
	void findsExpiredUnattachedOnly() {
		long first = insertPhoto("NULL", 24 * 60 + 1);
		insertPhoto("NULL", 24 * 60 - 5);
		insertPhoto(String.valueOf(reviewId), 48 * 60);
		long second = insertPhoto("NULL", 48 * 60);

		assertThat(mapper.findExpiredUnattachedIds(baseId, 10)).containsExactly(first, second);
		assertThat(mapper.findExpiredUnattachedIds(baseId, 1)).containsExactly(first);
		assertThat(mapper.findExpiredUnattachedIds(first, 10)).containsExactly(second);
	}

	@Test
	@DisplayName("미연결 사진은 키를 읽고 지울 수 있다")
	void locksAndDeletesUnattached() {
		long photoId = insertPhoto("NULL", 48 * 60);

		assertThat(mapper.lockUnattachedImageKey(photoId)).isEqualTo("reviews/test/cleanup.jpg");
		assertThat(mapper.deleteUnattached(photoId)).isEqualTo(1);
		assertThat(mapper.lockUnattachedImageKey(photoId)).isNull();
	}

	@Test
	@DisplayName("리뷰에 연결된 사진은 키를 돌려주지도 지우지도 않는다")
	void keepsAttached() {
		long photoId = insertPhoto(String.valueOf(reviewId), 48 * 60);

		assertThat(mapper.lockUnattachedImageKey(photoId)).isNull();
		assertThat(mapper.deleteUnattached(photoId)).isZero();
	}
}
