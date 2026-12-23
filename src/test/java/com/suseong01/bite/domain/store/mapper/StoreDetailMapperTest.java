package com.suseong01.bite.domain.store.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.store.dto.StoreDetailRow;
import com.suseong01.bite.domain.store.dto.StoreKakaoMatchStatus;
import com.suseong01.bite.domain.store.dto.StoreMyRow;
import com.suseong01.bite.domain.store.dto.StoreStatus;

/**
 * 가게 상세 매퍼 SQL 확인. FUNC-STORE-008, AC-STORE-008-01·03·04
 * 실행 중인 MySQL이 필요하다. MyBatis 계층만 띄우며(@MybatisTest), 테스트에서 넣은 데이터는 롤백된다.
 * 테스트가 새로 만든 가게의 ID 로만 조회하므로 개발 DB의 실제 데이터와 섞이지 않는다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreDetailMapperTest {

	private static final LocalDateTime CALCULATED_AT = LocalDateTime.of(2026, 12, 10, 4, 12, 0);

	@Autowired
	private StoreDetailMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int baseCategoryId;
	private int specialtyId;
	private int sidoId;
	private int sigunguId;
	private long memberId;
	private int seq;

	@BeforeEach
	void setUp() {
		baseCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('상세테스트분야', 'BASE')");
		specialtyId = (int) insertAndGetId(
			"INSERT INTO category (name, kind, parent_id) VALUES ('상세테스트특화', 'SPECIALTY', ?)", baseCategoryId);
		sidoId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('상세테스트도', 'SIDO')");
		sigunguId = (int) insertAndGetId(
			"INSERT INTO region (name, level, parent_id) VALUES ('상세테스트시', 'SIGUNGU', ?)", sidoId);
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
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES (?, ?)", "dt-" + n + "@test.local",
			"상세회원" + n);
	}

	/** 기본 정보만 채운 영업 중 가게. 필요한 컬럼은 update 로 바꾼다 */
	private long newStore(String status) {
		int n = ++seq;
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, status, synced_at) "
			+ "VALUES (?, ?, ?, ?, ?, NOW())", "DT-" + n, "상세가게" + n, baseCategoryId, sigunguId, status);
	}

	private long newOpenStore() {
		return newStore("OPEN");
	}

	private void setScore(long storeId, String weighted, int reviewCount, int reviewerCount) {
		jdbc.update("INSERT INTO store_score (store_id, weighted_score, review_count, reviewer_count, calculated_at) "
			+ "VALUES (?, ?, ?, ?, ?)", storeId, weighted == null ? null : new BigDecimal(weighted), reviewCount,
			reviewerCount, CALCULATED_AT);
	}

	private long insertReview(long member, long storeId, String status) {
		return insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, "
			+ "status) VALUES (?, ?, 4.0, '맛있다', 'GPS', ?)", member, storeId, status);
	}

	private long insertWish(long member, long storeId) {
		return insertAndGetId("INSERT INTO wish (member_id, store_id) VALUES (?, ?)", member, storeId);
	}

	// ---------- 기본 정보 ----------

	@Test
	@DisplayName("기본 정보와 평점 요약이 한 번에 온다 (AC-008-01)")
	void basicInfoAndScore() {
		long storeId = newOpenStore();
		jdbc.update("UPDATE store SET specialty_category_id = ?, road_address = '서울 마포구 와우산로 00', "
				+ "jibun_address = '서울 마포구 서교동 000', phone = '02-000-0000', lat = 37.5563120, lng = 126.9236410, "
				+ "kakao_match_status = 'MATCHED', kakao_place_url = 'https://place.map.kakao.com/00000000' "
				+ "WHERE id = ?", specialtyId, storeId);
		setScore(storeId, "4.312", 57, 55);

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getStoreId()).isEqualTo(storeId);
		assertThat(row.getName()).startsWith("상세가게");
		assertThat(row.getCategoryName()).isEqualTo("상세테스트분야");
		assertThat(row.getSpecialtyName()).isEqualTo("상세테스트특화");
		assertThat(row.getRoadAddress()).isEqualTo("서울 마포구 와우산로 00");
		assertThat(row.getJibunAddress()).isEqualTo("서울 마포구 서교동 000");
		assertThat(row.getPhone()).isEqualTo("02-000-0000");
		assertThat(row.getKakaoPlaceUrl()).isEqualTo("https://place.map.kakao.com/00000000");
		assertThat(row.getStatus()).isEqualTo(StoreStatus.OPEN);
		assertThat(row.getClosedAt()).isNull();
		assertThat(row.getLat()).isEqualByComparingTo("37.5563120");
		assertThat(row.getLng()).isEqualByComparingTo("126.9236410");
		assertThat(row.getWeightedScore()).isEqualByComparingTo("4.312");
		assertThat(row.getReviewCount()).isEqualTo(57);
		assertThat(row.getReviewerCount()).isEqualTo(55);
		assertThat(row.getCalculatedAt()).isEqualTo(CALCULATED_AT);
	}

	@Test
	@DisplayName("좌표는 소수 7자리 그대로 읽는다")
	void coordinatesKeepSevenDecimals() {
		long storeId = newOpenStore();
		jdbc.update("UPDATE store SET lat = 37.5000000, lng = 126.9000000 WHERE id = ?", storeId);

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getLat().scale()).isEqualTo(7);
		assertThat(row.getLng().scale()).isEqualTo(7);
	}

	@Test
	@DisplayName("점수 행이 없으면 평점·계산 시각은 null, 리뷰·리뷰어 수는 0이다 (AC-008-04)")
	void noScoreRow() {
		long storeId = newOpenStore();

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getWeightedScore()).isNull();
		assertThat(row.getReviewCount()).isZero();
		assertThat(row.getReviewerCount()).isZero();
		assertThat(row.getCalculatedAt()).isNull();
	}

	@Test
	@DisplayName("리뷰가 없어 평점이 null 인 점수 행도 평점 null, 개수 0 으로 온다")
	void scoreRowWithoutRating() {
		long storeId = newOpenStore();
		setScore(storeId, null, 0, 0);

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getWeightedScore()).isNull();
		assertThat(row.getReviewCount()).isZero();
		assertThat(row.getCalculatedAt()).isEqualTo(CALCULATED_AT);
	}

	@Test
	@DisplayName("좌표·주소·전화·특화 카테고리가 없으면 각각 null 이다")
	void optionalFieldsAreNull() {
		long storeId = newOpenStore();

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getLat()).isNull();
		assertThat(row.getLng()).isNull();
		assertThat(row.getRoadAddress()).isNull();
		assertThat(row.getJibunAddress()).isNull();
		assertThat(row.getPhone()).isNull();
		assertThat(row.getSpecialtyName()).isNull();
	}

	@Test
	@DisplayName("없는 가게는 null")
	void notFound() {
		assertThat(mapper.findDetail(Long.MAX_VALUE)).isNull();
	}

	// ---------- 대표사진 ----------

	@Test
	@DisplayName("조회 전 가게는 대표사진과 조회 시각이 null 이고, 저장하면 함께 읽힌다")
	void savesImage() {
		long storeId = newOpenStore();
		assertThat(mapper.findDetail(storeId).getImageCheckedAt()).isNull();

		assertThat(mapper.updateImage(storeId, "https://img.test/1.jpg")).isEqualTo(1);

		StoreDetailRow row = mapper.findDetail(storeId);
		assertThat(row.getImageUrl()).isEqualTo("https://img.test/1.jpg");
		assertThat(row.getImageCheckedAt()).isNotNull();
	}

	@Test
	@DisplayName("사진이 없어도 조회 시각을 남기고, 이미 조회한 가게는 덮지 않는다")
	void savesNotFoundOnce() {
		long storeId = newOpenStore();

		assertThat(mapper.updateImage(storeId, null)).isEqualTo(1);
		assertThat(mapper.updateImage(storeId, "https://img.test/2.jpg")).isZero();

		assertThat(mapper.findDetail(storeId).getImageUrl()).isNull();
		assertThat(mapper.findDetail(storeId).getImageCheckedAt()).isNotNull();
	}

	// ---------- 영업 상태 ----------

	@Test
	@DisplayName("폐업 가게도 조회되고 폐업일이 온다 (AC-008-03)")
	void closedStoreHasClosedAt() {
		long storeId = newStore("CLOSED");
		jdbc.update("UPDATE store SET closed_at = '2026-11-30' WHERE id = ?", storeId);

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getStatus()).isEqualTo(StoreStatus.CLOSED);
		assertThat(row.getClosedAt()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	@DisplayName("휴업 가게는 폐업일 값이 남아 있어도 closedAt 이 null 이다")
	void suspendedStoreHasNoClosedAt() {
		long storeId = newStore("SUSPENDED");
		jdbc.update("UPDATE store SET closed_at = '2026-11-30' WHERE id = ?", storeId);

		StoreDetailRow row = mapper.findDetail(storeId);

		assertThat(row.getStatus()).isEqualTo(StoreStatus.SUSPENDED);
		assertThat(row.getClosedAt()).isNull();
	}

	// ---------- 카카오 링크 ----------

	@Test
	@DisplayName("카카오 링크는 매칭이 끝난(MATCHED) 가게만 내려가고 PENDING·NONE 이면 null 이다")
	void kakaoUrlOnlyWhenMatched() {
		long matched = newOpenStore();
		long pending = newOpenStore();
		long none = newOpenStore();
		String sql = "UPDATE store SET kakao_match_status = ?, kakao_place_url = ? WHERE id = ?";
		jdbc.update(sql, "MATCHED", "https://place.map.kakao.com/1", matched);
		jdbc.update(sql, "PENDING", "https://place.map.kakao.com/2", pending);
		jdbc.update(sql, "NONE", "https://place.map.kakao.com/3", none);

		assertThat(mapper.findDetail(matched).getKakaoPlaceUrl()).isEqualTo("https://place.map.kakao.com/1");
		assertThat(mapper.findDetail(pending).getKakaoPlaceUrl()).isNull();
		assertThat(mapper.findDetail(none).getKakaoPlaceUrl()).isNull();
	}

	@Test
	@DisplayName("매칭 결과는 PENDING 가게에만 저장된다 (FUNC-STORE-012)")
	void updatesKakaoMatchOnlyWhenPending() {
		long storeId = newOpenStore();
		jdbc.update("UPDATE store SET kakao_match_status = 'PENDING' WHERE id = ?", storeId);
		assertThat(mapper.findDetail(storeId).getKakaoMatchStatus()).isEqualTo(StoreKakaoMatchStatus.PENDING);

		int first = mapper.updateKakaoMatch(storeId, StoreKakaoMatchStatus.MATCHED, "1",
			"https://place.map.kakao.com/1");
		int second = mapper.updateKakaoMatch(storeId, StoreKakaoMatchStatus.NONE, null, null);

		assertThat(first).isEqualTo(1);
		assertThat(second).isZero();
		assertThat(mapper.findDetail(storeId).getKakaoPlaceUrl()).isEqualTo("https://place.map.kakao.com/1");
	}

	// ---------- 지역 이름 ----------

	@Test
	@DisplayName("서울이 아니면 시군구가 아니라 상위 시도 이름이 지역 이름이다")
	void regionNameIsSidoOutsideSeoul() {
		long storeId = newOpenStore();

		assertThat(mapper.findDetail(storeId).getRegionName()).isEqualTo("상세테스트도");
	}

	@Test
	@DisplayName("서울 시도 아래 가게는 시도가 아니라 구 이름이 지역 이름이다")
	void regionNameIsDistrictInSeoul() {
		int seoul = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('서울특별시', 'SIDO')");
		int gu = (int) insertAndGetId(
			"INSERT INTO region (name, level, parent_id) VALUES ('상세테스트구', 'SIGUNGU', ?)", seoul);
		long storeId = newOpenStore();
		jdbc.update("UPDATE store SET region_id = ? WHERE id = ?", gu, storeId);

		assertThat(mapper.findDetail(storeId).getRegionName()).isEqualTo("상세테스트구");
	}

	// ---------- 내 상태 ----------

	@Test
	@DisplayName("찜도 리뷰도 없으면 null 이다(MyBatis 는 모든 컬럼이 NULL 인 행을 객체로 만들지 않는다)")
	void myEmpty() {
		long storeId = newOpenStore();

		assertThat(mapper.findMy(memberId, storeId)).isNull();
	}

	@Test
	@DisplayName("찜만 있으면 review ID 만, 리뷰만 있으면 wish ID 만 null 이다")
	void myOnlyOne() {
		long wishOnly = newOpenStore();
		long reviewOnly = newOpenStore();
		long wishId = insertWish(memberId, wishOnly);
		long reviewId = insertReview(memberId, reviewOnly, "VISIBLE");

		StoreMyRow wished = mapper.findMy(memberId, wishOnly);
		StoreMyRow reviewed = mapper.findMy(memberId, reviewOnly);

		assertThat(wished.getWishId()).isEqualTo(wishId);
		assertThat(wished.getReviewId()).isNull();
		assertThat(reviewed.getWishId()).isNull();
		assertThat(reviewed.getReviewId()).isEqualTo(reviewId);
	}

	@Test
	@DisplayName("찜했으면 wish ID, 리뷰를 썼으면 review ID 가 온다")
	void myWishAndReview() {
		long storeId = newOpenStore();
		long wishId = insertWish(memberId, storeId);
		long reviewId = insertReview(memberId, storeId, "VISIBLE");

		StoreMyRow row = mapper.findMy(memberId, storeId);

		assertThat(row.getWishId()).isEqualTo(wishId);
		assertThat(row.getReviewId()).isEqualTo(reviewId);
	}

	@Test
	@DisplayName("숨김 처리된 내 리뷰도 reviewed 로 본다")
	void myHiddenReviewCounts() {
		long storeId = newOpenStore();
		long reviewId = insertReview(memberId, storeId, "HIDDEN");

		assertThat(mapper.findMy(memberId, storeId).getReviewId()).isEqualTo(reviewId);
	}

	@Test
	@DisplayName("다른 회원의 찜·리뷰나 다른 가게의 찜·리뷰는 내 상태에 섞이지 않는다")
	void myIsolatedByMemberAndStore() {
		long storeId = newOpenStore();
		long otherStore = newOpenStore();
		long other = newMember();
		insertWish(other, storeId);
		insertReview(other, storeId, "VISIBLE");
		insertWish(memberId, otherStore);
		insertReview(memberId, otherStore, "VISIBLE");

		assertThat(mapper.findMy(memberId, storeId)).isNull();
	}
}
