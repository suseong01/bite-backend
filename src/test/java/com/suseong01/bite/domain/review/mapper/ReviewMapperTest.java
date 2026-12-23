package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.review.dto.LocationVerifiedBy;
import com.suseong01.bite.domain.review.dto.ReviewAttachablePhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewCreatedRow;
import com.suseong01.bite.domain.review.dto.ReviewDetailRow;
import com.suseong01.bite.domain.review.dto.ReviewInsertRow;
import com.suseong01.bite.domain.review.dto.ReviewOwnerRow;
import com.suseong01.bite.domain.review.dto.ReviewPhotoRow;
import com.suseong01.bite.domain.review.dto.ReviewStatus;

/**
 * 리뷰 작성·상세·수정·삭제 매퍼 SQL 확인. FUNC-REVIEW-001, FUNC-REVIEW-003, FUNC-REVIEW-004
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewMapperTest {

	@Autowired
	private ReviewMapper reviewMapper;

	@Autowired
	private ReviewPhotoMapper photoMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long memberId;
	private long otherMemberId;
	private long storeId;
	private long otherStoreId;
	private int baseCategoryId;

	@BeforeEach
	void setUp() {
		baseCategoryId = (int) insertAndGetId(
			"INSERT INTO category (name, kind) VALUES ('리뷰매퍼테스트분야', 'BASE')");
		int regionId = (int) insertAndGetId(
			"INSERT INTO region (name, level) VALUES ('리뷰매퍼테스트지역', 'SIGUNGU')");
		memberId = insertMember("rm-1@test.local", "리뷰매퍼회원1");
		otherMemberId = insertMember("rm-2@test.local", "리뷰매퍼회원2");
		storeId = insertStore("RM-STORE-1", "리뷰매퍼가게1", regionId);
		otherStoreId = insertStore("RM-STORE-2", "리뷰매퍼가게2", regionId);
	}

	private long insertAndGetId(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().longValue();
	}

	private long insertMember(String email, String nickname) {
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES ('" + email + "', '" + nickname + "')");
	}

	private long insertStore(String sourceKey, String name, int regionId) {
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, synced_at) VALUES ('"
			+ sourceKey + "', '" + name + "', " + baseCategoryId + ", " + regionId + ", NOW())");
	}

	private long insertPhoto(long owner, long store, boolean geoVerified) {
		return insertAndGetId("INSERT INTO review_photo (member_id, store_id, image_key, geo_verified) VALUES ("
			+ owner + ", " + store + ", 'reviews/test/" + System.nanoTime() + ".jpg', " + (geoVerified ? 1 : 0) + ")");
	}

	private ReviewInsertRow review(long member, long store) {
		return ReviewInsertRow.builder()
			.memberId(member)
			.storeId(store)
			.rating(new BigDecimal("4.3"))
			.content("국물이 진하다")
			.locationVerifiedBy(LocationVerifiedBy.GPS)
			.build();
	}

	@Test
	@DisplayName("리뷰를 넣으면 생성 id 가 채워지고 VISIBLE 로 저장된다")
	void insertReview() {
		ReviewInsertRow row = review(memberId, storeId);

		reviewMapper.insertReview(row);

		assertThat(row.getId()).isNotNull();
		Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM review WHERE id = ?", row.getId());
		assertThat(saved.get("status")).isEqualTo("VISIBLE");
		assertThat(saved.get("location_verified_by")).isEqualTo("GPS");
		assertThat(saved.get("specialty_category_id")).isNull();
		assertThat((BigDecimal) saved.get("rating")).isEqualByComparingTo("4.3");
	}

	@Test
	@DisplayName("같은 회원이 같은 가게에 또 쓰면 DuplicateKeyException, 다른 가게는 가능하다")
	void duplicateReview() {
		reviewMapper.insertReview(review(memberId, storeId));

		assertThatThrownBy(() -> reviewMapper.insertReview(review(memberId, storeId)))
			.isInstanceOf(DuplicateKeyException.class);
		reviewMapper.insertReview(review(memberId, otherStoreId));
		reviewMapper.insertReview(review(otherMemberId, storeId));
	}

	@Test
	@DisplayName("메뉴는 한 행씩 저장되고 입력 순서대로 읽힌다")
	void menus() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		int inserted = reviewMapper.insertMenus(row.getId(), List.of("시오라멘", "교자", "맥주"));

		assertThat(inserted).isEqualTo(3);
		assertThat(reviewMapper.findMenuNames(row.getId())).containsExactly("시오라멘", "교자", "맥주");
		assertThat(reviewMapper.findMenuNames(-1L)).isEmpty();
	}

	@Test
	@DisplayName("리뷰 카드 조회는 리뷰어·가게 요약을 함께 준다")
	void findCreatedById() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		ReviewCreatedRow found = reviewMapper.findCreatedById(row.getId());

		assertThat(found.getReviewId()).isEqualTo(row.getId());
		assertThat(found.getRating()).isEqualByComparingTo("4.3");
		assertThat(found.getContent()).isEqualTo("국물이 진하다");
		assertThat(found.getLocationVerifiedBy()).isEqualTo(LocationVerifiedBy.GPS);
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getMemberId()).isEqualTo(memberId);
		assertThat(found.getNickname()).isEqualTo("리뷰매퍼회원1");
		assertThat(found.getProfileImageKey()).isNull();
		assertThat(found.getStoreId()).isEqualTo(storeId);
		assertThat(found.getStoreName()).isEqualTo("리뷰매퍼가게1");
		assertThat(reviewMapper.findCreatedById(-1L)).isNull();
	}

	@Test
	@DisplayName("전문 분야는 리뷰 수가 많은 순으로 이름을 주고 통계가 없으면 빈 목록이다")
	void expertCategoryNames() {
		int second = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('리뷰매퍼테스트분야2', 'BASE')");
		// 같은 쿼리를 한 트랜잭션에서 반복하면 MyBatis 1차 캐시가 답하므로 통계 없는 회원은 다른 회원으로 확인한다
		assertThat(reviewMapper.findExpertCategoryNames(otherMemberId)).isEmpty();
		jdbc.update("INSERT INTO reviewer_expertise (member_id, category_id, review_count, weight, calculated_at) "
			+ "VALUES (?, ?, 2, 1.0, NOW()), (?, ?, 5, 1.5, NOW())", memberId, baseCategoryId, memberId, second);

		assertThat(reviewMapper.findExpertCategoryNames(memberId))
			.containsExactly("리뷰매퍼테스트분야2", "리뷰매퍼테스트분야");
	}

	@Test
	@DisplayName("연결 가능한 사진은 본인이 이 가게로 올린 미연결 사진뿐이다")
	void findAttachable() {
		long mine = insertPhoto(memberId, storeId, true);
		long mineNoGeo = insertPhoto(memberId, storeId, false);
		long others = insertPhoto(otherMemberId, storeId, true);
		long otherStore = insertPhoto(memberId, otherStoreId, true);
		long linked = insertPhoto(memberId, storeId, true);
		ReviewInsertRow row = review(otherMemberId, otherStoreId);
		reviewMapper.insertReview(row);
		jdbc.update("UPDATE review_photo SET review_id = ?, sort_order = 1 WHERE id = ?", row.getId(), linked);

		List<ReviewAttachablePhotoRow> found = photoMapper.findAttachable(memberId, storeId,
			List.of(mine, mineNoGeo, others, otherStore, linked, 999_999_999L));

		assertThat(found).extracting(ReviewAttachablePhotoRow::getId).containsExactlyInAnyOrder(mine, mineNoGeo);
		assertThat(found).filteredOn(p -> p.getId() == mine).singleElement()
			.satisfies(p -> assertThat(p.isGeoVerified()).isTrue());
		assertThat(found).filteredOn(p -> p.getId() == mineNoGeo).singleElement()
			.satisfies(p -> assertThat(p.isGeoVerified()).isFalse());
	}

	@Test
	@DisplayName("사진을 연결하면 photoIds 순서대로 sort_order 가 1부터 매겨진다")
	void attachInOrder() {
		long first = insertPhoto(memberId, storeId, false);
		long second = insertPhoto(memberId, storeId, false);
		long third = insertPhoto(memberId, storeId, true);
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		int changed = photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(third, first, second));

		assertThat(changed).isEqualTo(3);
		List<ReviewPhotoRow> photos = photoMapper.findByReviewId(row.getId());
		assertThat(photos).extracting(ReviewPhotoRow::getId).containsExactly(third, first, second);
		assertThat(photos).extracting(ReviewPhotoRow::getSortOrder).containsExactly(1, 2, 3);
		assertThat(photos.get(0).getImageKey()).startsWith("reviews/test/");
	}

	@Test
	@DisplayName("남의 사진·다른 가게 사진·이미 연결된 사진은 연결되지 않아 바뀐 행 수가 줄어든다")
	void attachSkipsUnattachable() {
		long mine = insertPhoto(memberId, storeId, false);
		long others = insertPhoto(otherMemberId, storeId, false);
		long otherStore = insertPhoto(memberId, otherStoreId, false);
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		int changed = photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(mine, others, otherStore));

		assertThat(changed).isEqualTo(1);
		assertThat(photoMapper.findByReviewId(row.getId())).extracting(ReviewPhotoRow::getId).containsExactly(mine);

		// 이미 연결된 사진을 다른 리뷰에 다시 연결할 수 없다
		ReviewInsertRow another = review(memberId, otherStoreId);
		reviewMapper.insertReview(another);
		assertThat(photoMapper.attachToReview(another.getId(), memberId, otherStoreId, List.of(mine))).isZero();
	}

	@Test
	@DisplayName("리뷰 상세는 특화 카테고리 이름·상태·수정 시각·반영도를 함께 주고 없으면 null 이다")
	void findDetailById() {
		int specialtyId = (int) insertAndGetId("INSERT INTO category (name, kind, parent_id) VALUES ('리뷰매퍼특화', "
			+ "'SPECIALTY', " + baseCategoryId + ")");
		ReviewInsertRow row = ReviewInsertRow.builder()
			.memberId(memberId)
			.storeId(storeId)
			.rating(new BigDecimal("4.3"))
			.content("국물이 진하다")
			.specialtyCategoryId(specialtyId)
			.locationVerifiedBy(LocationVerifiedBy.PHOTO)
			.build();
		reviewMapper.insertReview(row);
		jdbc.update("INSERT INTO review_weight (review_id, adjusted_rating, weight, calculated_at) "
			+ "VALUES (?, 4.250, 2.150, NOW())", row.getId());

		ReviewDetailRow found = reviewMapper.findDetailById(row.getId());

		assertThat(found.getReviewId()).isEqualTo(row.getId());
		assertThat(found.getRating()).isEqualByComparingTo("4.3");
		assertThat(found.getSpecialtyCategoryId()).isEqualTo(specialtyId);
		assertThat(found.getSpecialtyCategoryName()).isEqualTo("리뷰매퍼특화");
		assertThat(found.getLocationVerifiedBy()).isEqualTo(LocationVerifiedBy.PHOTO);
		assertThat(found.getStatus()).isEqualTo(ReviewStatus.VISIBLE);
		assertThat(found.getCreatedAt()).isNotNull();
		assertThat(found.getUpdatedAt()).isNotNull();
		assertThat(found.getWeight()).isEqualByComparingTo("2.150");
		assertThat(found.getMemberId()).isEqualTo(memberId);
		assertThat(found.getNickname()).isEqualTo("리뷰매퍼회원1");
		assertThat(found.isMemberWithdrawn()).isFalse();
		assertThat(found.getStoreId()).isEqualTo(storeId);
		assertThat(found.getStoreName()).isEqualTo("리뷰매퍼가게1");
		assertThat(reviewMapper.findDetailById(-1L)).isNull();
	}

	@Test
	@DisplayName("특화 카테고리·반영도가 없으면 null 이고 숨김 리뷰·탈퇴 회원 리뷰도 읽혀 상태로 구분한다")
	void findDetailByIdNullableAndFlags() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		jdbc.update("UPDATE review SET status = 'HIDDEN' WHERE id = ?", row.getId());
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", memberId);

		ReviewDetailRow found = reviewMapper.findDetailById(row.getId());

		assertThat(found.getSpecialtyCategoryId()).isNull();
		assertThat(found.getSpecialtyCategoryName()).isNull();
		assertThat(found.getWeight()).isNull();
		assertThat(found.getStatus()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(found.isMemberWithdrawn()).isTrue();
	}

	@Test
	@DisplayName("북마크 여부는 그 회원이 그 리뷰를 북마크했을 때만 true 이다")
	void existsBookmark() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		jdbc.update("INSERT INTO review_bookmark (member_id, review_id) VALUES (?, ?)", otherMemberId, row.getId());

		assertThat(reviewMapper.existsBookmark(otherMemberId, row.getId())).isTrue();
		assertThat(reviewMapper.existsBookmark(memberId, row.getId())).isFalse();
		assertThat(reviewMapper.existsBookmark(otherMemberId, -1L)).isFalse();
	}

	@Test
	@DisplayName("소유 확인 조회는 작성자·가게·상태를 주고 탈퇴 회원·숨김 리뷰도 읽히며 없으면 null 이다")
	void findOwner() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		ReviewOwnerRow found = reviewMapper.findOwner(row.getId());

		assertThat(found.getReviewId()).isEqualTo(row.getId());
		assertThat(found.getMemberId()).isEqualTo(memberId);
		assertThat(found.getStoreId()).isEqualTo(storeId);
		assertThat(found.getStatus()).isEqualTo(ReviewStatus.VISIBLE);
		assertThat(found.isMemberWithdrawn()).isFalse();

		// 같은 조회를 한 트랜잭션에서 반복하면 MyBatis 1차 캐시가 답하므로 숨김·탈퇴 확인은 다른 리뷰로 한다
		ReviewInsertRow flaggedRow = review(otherMemberId, otherStoreId);
		reviewMapper.insertReview(flaggedRow);
		jdbc.update("UPDATE review SET status = 'HIDDEN' WHERE id = ?", flaggedRow.getId());
		jdbc.update("UPDATE member SET status = 'WITHDRAWN' WHERE id = ?", otherMemberId);
		ReviewOwnerRow flagged = reviewMapper.findOwner(flaggedRow.getId());
		assertThat(flagged.getStatus()).isEqualTo(ReviewStatus.HIDDEN);
		assertThat(flagged.isMemberWithdrawn()).isTrue();
		assertThat(reviewMapper.findOwner(-1L)).isNull();
	}

	@Test
	@DisplayName("리뷰를 지우면 메뉴·사진·북마크·신고·반영도 행이 함께 지워진다 (AC-REVIEW-004-02)")
	void deleteCascades() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		reviewMapper.insertMenus(row.getId(), List.of("시오라멘", "교자"));
		long photo = insertPhoto(memberId, storeId, false);
		photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(photo));
		jdbc.update("INSERT INTO review_bookmark (member_id, review_id) VALUES (?, ?)", otherMemberId, row.getId());
		jdbc.update("INSERT INTO review_report (review_id, reporter_id, reason) VALUES (?, ?, 'SPAM')",
			row.getId(), otherMemberId);
		jdbc.update("INSERT INTO review_weight (review_id, adjusted_rating, weight, calculated_at) "
			+ "VALUES (?, 4.250, 2.150, NOW())", row.getId());

		int deleted = reviewMapper.deleteByIdAndMember(row.getId(), memberId);

		assertThat(deleted).isEqualTo(1);
		assertThat(count("review", "id", row.getId())).isZero();
		assertThat(count("review_menu", "review_id", row.getId())).isZero();
		assertThat(count("review_photo", "review_id", row.getId())).isZero();
		assertThat(count("review_bookmark", "review_id", row.getId())).isZero();
		assertThat(count("review_report", "review_id", row.getId())).isZero();
		assertThat(count("review_weight", "review_id", row.getId())).isZero();
	}

	@Test
	@DisplayName("남의 리뷰나 없는 리뷰는 지워지지 않고 0 을 돌려준다")
	void deleteOnlyOwn() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		assertThat(reviewMapper.deleteByIdAndMember(row.getId(), otherMemberId)).isZero();
		assertThat(reviewMapper.deleteByIdAndMember(-1L, memberId)).isZero();
		assertThat(count("review", "id", row.getId())).isEqualTo(1);
	}

	@Test
	@DisplayName("지운 뒤에는 같은 가게에 다시 리뷰를 쓸 수 있다 (AC-REVIEW-004-04)")
	void rewriteAfterDelete() {
		ReviewInsertRow first = review(memberId, storeId);
		reviewMapper.insertReview(first);
		reviewMapper.deleteByIdAndMember(first.getId(), memberId);

		ReviewInsertRow again = review(memberId, storeId);
		reviewMapper.insertReview(again);

		assertThat(again.getId()).isNotNull().isNotEqualTo(first.getId());
	}

	@Test
	@DisplayName("리뷰에 연결된 사진의 S3 키를 sort_order 순으로 읽고, 미연결 사진·사진 없는 리뷰는 빼거나 비운다")
	void findImageKeysByReviewId() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		long first = insertPhoto(memberId, storeId, false);
		long second = insertPhoto(memberId, storeId, false);
		insertPhoto(memberId, storeId, false);
		photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(second, first));

		List<String> keys = photoMapper.findImageKeysByReviewId(row.getId());

		assertThat(keys).hasSize(2);
		assertThat(keys).containsExactlyElementsOf(
			photoMapper.findByReviewId(row.getId()).stream().map(ReviewPhotoRow::getImageKey).toList());
		assertThat(photoMapper.findImageKeysByReviewId(-1L)).isEmpty();
	}

	private int count(String table, String column, long id) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, id);
	}

	@Test
	@DisplayName("수정은 별점·본문·특화 카테고리만 바꾸고 위치 인증 방식·작성 시각·상태는 그대로이며 수정 시각이 갱신된다 (AC-REVIEW-003-04)")
	void updateReview() {
		int specialtyId = (int) insertAndGetId("INSERT INTO category (name, kind, parent_id) VALUES ('리뷰수정특화', "
			+ "'SPECIALTY', " + baseCategoryId + ")");
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		jdbc.update("UPDATE review SET status = 'HIDDEN', created_at = '2026-12-01 10:00:00', "
			+ "updated_at = '2026-12-01 10:00:00' WHERE id = ?", row.getId());

		int updated = reviewMapper.updateReview(row.getId(), memberId, new BigDecimal("2.5"), "고친 본문", specialtyId);

		assertThat(updated).isEqualTo(1);
		Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM review WHERE id = ?", row.getId());
		assertThat((BigDecimal) saved.get("rating")).isEqualByComparingTo("2.5");
		assertThat(saved.get("content")).isEqualTo("고친 본문");
		assertThat(saved.get("specialty_category_id")).isEqualTo(specialtyId);
		assertThat(saved.get("location_verified_by")).isEqualTo("GPS");
		assertThat(saved.get("status")).isEqualTo("HIDDEN");
		assertThat(saved.get("created_at")).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
		assertThat(saved.get("updated_at")).isNotEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
	}

	@Test
	@DisplayName("같은 값으로 수정해도 수정 시각은 갱신되고, 특화 카테고리를 null 로 비울 수 있다")
	void updateReviewSameValuesAndClearSpecialty() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		jdbc.update("UPDATE review SET updated_at = '2026-12-01 10:00:00' WHERE id = ?", row.getId());

		int updated = reviewMapper.updateReview(row.getId(), memberId, new BigDecimal("4.3"), "국물이 진하다", null);

		assertThat(updated).isEqualTo(1);
		Map<String, Object> saved = jdbc.queryForMap("SELECT * FROM review WHERE id = ?", row.getId());
		assertThat(saved.get("specialty_category_id")).isNull();
		assertThat(saved.get("updated_at")).isNotEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0, 0));
	}

	@Test
	@DisplayName("남의 리뷰나 없는 리뷰는 수정되지 않고 0 을 돌려준다")
	void updateReviewOnlyOwn() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);

		assertThat(reviewMapper.updateReview(row.getId(), otherMemberId, new BigDecimal("1.0"), "남이 고침", null))
			.isZero();
		assertThat(reviewMapper.updateReview(-1L, memberId, new BigDecimal("1.0"), "없음", null)).isZero();
		assertThat(jdbc.queryForObject("SELECT content FROM review WHERE id = ?", String.class, row.getId()))
			.isEqualTo("국물이 진하다");
	}

	@Test
	@DisplayName("메뉴는 전부 지우고 다시 넣어 통째로 교체한다")
	void replaceMenus() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		reviewMapper.insertMenus(row.getId(), List.of("시오라멘", "교자"));

		int deleted = reviewMapper.deleteMenus(row.getId());
		reviewMapper.insertMenus(row.getId(), List.of("맥주"));

		assertThat(deleted).isEqualTo(2);
		assertThat(reviewMapper.findMenuNames(row.getId())).containsExactly("맥주");
	}

	@Test
	@DisplayName("수정에 쓸 수 있는 사진은 이 리뷰에 연결된 사진과 본인이 이 가게로 올린 미연결 사진뿐이다")
	void findUpdatableIds() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		long linked = insertPhoto(memberId, storeId, false);
		photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(linked));
		long fresh = insertPhoto(memberId, storeId, false);
		long others = insertPhoto(otherMemberId, storeId, false);
		long otherStore = insertPhoto(memberId, otherStoreId, false);
		ReviewInsertRow another = review(otherMemberId, otherStoreId);
		reviewMapper.insertReview(another);
		long onOtherReview = insertPhoto(otherMemberId, otherStoreId, false);
		photoMapper.attachToReview(another.getId(), otherMemberId, otherStoreId, List.of(onOtherReview));

		List<Long> found = photoMapper.findUpdatableIds(row.getId(), memberId, storeId,
			List.of(linked, fresh, others, otherStore, onOtherReview, 999_999_999L));

		assertThat(found).containsExactlyInAnyOrder(linked, fresh);
	}

	@Test
	@DisplayName("사진 수정: 빠진 사진은 지우고 남은·새 사진은 photoIds 순서대로 1부터 다시 매긴다 (AC-REVIEW-003-02, 03)")
	void replacePhotos() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		long a = insertPhoto(memberId, storeId, false);
		long b = insertPhoto(memberId, storeId, false);
		long c = insertPhoto(memberId, storeId, false);
		photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(a, b, c));
		long fresh = insertPhoto(memberId, storeId, false);
		String removedKey = photoMapper.findByReviewId(row.getId()).get(1).getImageKey();
		List<Long> keep = List.of(c, fresh, a);

		List<String> removed = photoMapper.findImageKeysNotIn(row.getId(), keep);
		int deleted = photoMapper.deleteNotIn(row.getId(), keep);
		photoMapper.clearSortOrder(row.getId());
		int reassigned = photoMapper.reassign(row.getId(), memberId, storeId, keep);

		assertThat(removed).containsExactly(removedKey);
		assertThat(deleted).isEqualTo(1);
		assertThat(reassigned).isEqualTo(3);
		List<ReviewPhotoRow> photos = photoMapper.findByReviewId(row.getId());
		assertThat(photos).extracting(ReviewPhotoRow::getId).containsExactly(c, fresh, a);
		assertThat(photos).extracting(ReviewPhotoRow::getSortOrder).containsExactly(1, 2, 3);
		assertThat(count("review_photo", "id", b)).isZero();
	}

	@Test
	@DisplayName("사진을 모두 빼면 이 리뷰의 사진이 전부 지워지고 다른 리뷰·미연결 사진은 그대로다")
	void removeAllPhotos() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		long a = insertPhoto(memberId, storeId, false);
		long b = insertPhoto(memberId, storeId, false);
		photoMapper.attachToReview(row.getId(), memberId, storeId, List.of(a, b));
		long unlinked = insertPhoto(memberId, storeId, false);

		List<String> removed = photoMapper.findImageKeysNotIn(row.getId(), List.of());
		int deleted = photoMapper.deleteNotIn(row.getId(), List.of());

		assertThat(removed).hasSize(2);
		assertThat(deleted).isEqualTo(2);
		assertThat(photoMapper.findByReviewId(row.getId())).isEmpty();
		assertThat(count("review_photo", "id", unlinked)).isEqualTo(1);
	}

	@Test
	@DisplayName("남의 사진·다른 가게 사진·다른 리뷰 사진은 다시 매기지 못해 바뀐 행 수가 줄어든다")
	void reassignSkipsUnusable() {
		ReviewInsertRow row = review(memberId, storeId);
		reviewMapper.insertReview(row);
		long mine = insertPhoto(memberId, storeId, false);
		long others = insertPhoto(otherMemberId, storeId, false);
		long otherStore = insertPhoto(memberId, otherStoreId, false);
		ReviewInsertRow another = review(otherMemberId, otherStoreId);
		reviewMapper.insertReview(another);
		long onOtherReview = insertPhoto(otherMemberId, otherStoreId, false);
		photoMapper.attachToReview(another.getId(), otherMemberId, otherStoreId, List.of(onOtherReview));

		int reassigned = photoMapper.reassign(row.getId(), memberId, storeId,
			List.of(mine, others, otherStore, onOtherReview));

		assertThat(reassigned).isEqualTo(1);
		assertThat(photoMapper.findByReviewId(row.getId())).extracting(ReviewPhotoRow::getId).containsExactly(mine);
		assertThat(photoMapper.findByReviewId(another.getId())).extracting(ReviewPhotoRow::getId)
			.containsExactly(onOtherReview);
	}
}
