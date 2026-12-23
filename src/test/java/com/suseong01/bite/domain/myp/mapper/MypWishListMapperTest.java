package com.suseong01.bite.domain.myp.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.myp.dto.MypStoreStatus;
import com.suseong01.bite.domain.myp.dto.MypWishListInsertRow;
import com.suseong01.bite.domain.myp.dto.MypWishListRow;
import com.suseong01.bite.domain.myp.dto.MypWishListStoreRow;
import com.suseong01.bite.domain.myp.dto.MypWishListThumbnailRow;

/**
 * 저장 목록 매퍼 SQL 확인(목록·담긴 가게). FUNC-MYP-012, AC-MYP-012-01·02·03·05·06·07·08·09·10
 * 실행 중인 MySQL(wish_list·wish_list_item 테이블 포함)이 필요하다. MyBatis 계층만 띄우며(@MybatisTest),
 * 테스트에서 넣은 데이터는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MypWishListMapperTest {

	private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 1, 12, 0, 0);

	@Autowired
	private MypWishListMapper listMapper;

	@Autowired
	private MypWishListStoreMapper storeMapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int otherCategoryId;
	private int sidoId;
	private int seoulId;
	private int seoulGuId;
	private int busanGuId;
	private long me;
	private long other;
	private int seq;

	@BeforeEach
	void setUp() {
		categoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('저장목록테스트분야', 'BASE')");
		otherCategoryId = (int) insertAndGetId("INSERT INTO category (name, kind) VALUES ('저장목록테스트분야2', 'BASE')");
		seoulId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('서울특별시', 'SIDO')");
		sidoId = (int) insertAndGetId("INSERT INTO region (name, level) VALUES ('저장목록테스트시도', 'SIDO')");
		seoulGuId = (int) insertAndGetId("INSERT INTO region (name, level, parent_id) VALUES ('테스트구', 'SIGUNGU', ?)",
			seoulId);
		busanGuId = (int) insertAndGetId("INSERT INTO region (name, level, parent_id) VALUES ('테스트시군구', 'SIGUNGU', ?)",
			sidoId);
		me = newMember();
		other = newMember();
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

	private long newMember() {
		int n = ++seq;
		return insertAndGetId("INSERT INTO member (email, nickname) VALUES (?, ?)", "wl-" + n + "@test.local",
			"저장목록회원" + n);
	}

	private long insertStore(String name, int category, int region) {
		return insertAndGetId("INSERT INTO store (source_key, name, category_id, region_id, synced_at) "
			+ "VALUES (?, ?, ?, ?, NOW())", "WL-STORE-" + (++seq), name, category, region);
	}

	private long insertWish(long member, long store, String reason) {
		return insertAndGetId("INSERT INTO wish (member_id, store_id, reason) VALUES (?, ?, ?)", member, store, reason);
	}

	private long newList(long member, String name) {
		MypWishListInsertRow row = MypWishListInsertRow.builder().memberId(member).name(name).memo("메모").build();
		listMapper.insert(row);
		return row.getId();
	}

	private void addItem(long listId, long wishId, LocalDateTime createdAt) {
		jdbc.update("INSERT INTO wish_list_item (list_id, wish_id, created_at) VALUES (?, ?, ?)", listId, wishId,
			createdAt);
	}

	/** 가게에 공개 리뷰와 사진을 하나 만든다. 사진 생성 시각으로 "가장 최근"을 가른다 */
	private void addPhoto(long store, String imageKey, LocalDateTime photoCreatedAt, String reviewStatus) {
		long reviewer = newMember();
		long review = insertAndGetId("INSERT INTO review (member_id, store_id, rating, content, location_verified_by, "
			+ "status) VALUES (?, ?, 4.0, '맛있다', 'GPS', ?)", reviewer, store, reviewStatus);
		jdbc.update("INSERT INTO review_photo (review_id, member_id, store_id, image_key, sort_order, created_at) "
			+ "VALUES (?, ?, ?, ?, 1, ?)", review, reviewer, store, imageKey, photoCreatedAt);
	}

	private long count(String table, String where, Object... args) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + where, Long.class, args);
	}

	@Test
	@DisplayName("목록을 만들면 id 가 채워지고 같은 회원의 같은 이름은 UNIQUE 위반, 다른 회원은 허용한다 (AC-012-02)")
	void insertAndUnique() {
		long listId = newList(me, "주말 브런치");

		assertThat(listId).isPositive();
		assertThatThrownBy(() -> newList(me, "주말 브런치")).isInstanceOf(DuplicateKeyException.class);
		assertThat(newList(other, "주말 브런치")).isNotEqualTo(listId);
	}

	@Test
	@DisplayName("내 목록 전체를 가게 수와 함께 최근 순으로 읽고 남의 목록은 보이지 않는다 (AC-012-01, 03)")
	void findAllWithStoreCount() {
		long first = newList(me, "첫째");
		long second = newList(me, "둘째");
		newList(other, "남의 것");
		long store1 = insertStore("가게1", categoryId, seoulGuId);
		long store2 = insertStore("가게2", categoryId, seoulGuId);
		addItem(first, insertWish(me, store1, null), T0);
		addItem(first, insertWish(me, store2, null), T0);

		List<MypWishListRow> rows = listMapper.findAllByMember(me);

		assertThat(rows).extracting(MypWishListRow::getListId).containsExactly(second, first);
		assertThat(rows).extracting(MypWishListRow::getStoreCount).containsExactly(0L, 2L);
		assertThat(listMapper.findByIdAndMember(first, me)).get()
			.satisfies(row -> assertThat(row.getStoreCount()).isEqualTo(2));
		assertThat(listMapper.findByIdAndMember(first, other)).isEmpty();
	}

	@Test
	@DisplayName("전체 저장 개수는 내 wish 수만 센다 (AC-012-10)")
	void countsMyWishes() {
		insertWish(me, insertStore("가게1", categoryId, seoulGuId), null);
		insertWish(me, insertStore("가게2", categoryId, seoulGuId), null);
		insertWish(other, insertStore("가게3", categoryId, seoulGuId), null);

		assertThat(listMapper.countWishes(me)).isEqualTo(2);
	}

	@Test
	@DisplayName("수정은 보낸 필드만 바꾸고, 같은 값이어도 1 을 돌려주며, 남의 목록은 0 이다 (AC-012-03)")
	void updateOnlySentFields() {
		long listId = newList(me, "원래 이름");

		assertThat(listMapper.update(listId, me, false, null, true, null)).isEqualTo(1);
		MypWishListRow memoCleared = listMapper.findByIdAndMember(listId, me).orElseThrow();
		assertThat(memoCleared.getName()).isEqualTo("원래 이름");
		assertThat(memoCleared.getMemo()).isNull();

		assertThat(listMapper.update(listId, me, true, "원래 이름", false, null)).isEqualTo(1);
		assertThat(listMapper.update(listId, me, true, "새 이름", false, null)).isEqualTo(1);
		assertThat(listMapper.findByIdAndMember(listId, me).orElseThrow().getName()).isEqualTo("새 이름");

		assertThat(listMapper.update(listId, other, true, "남이 바꿈", false, null)).isZero();
		assertThat(listMapper.findByIdAndMember(listId, me).orElseThrow().getName()).isEqualTo("새 이름");
	}

	@Test
	@DisplayName("내 다른 목록과 같은 이름으로 바꾸면 UNIQUE 위반이다")
	void updateToDuplicateName() {
		newList(me, "있는 이름");
		long listId = newList(me, "바꿀 목록");

		assertThatThrownBy(() -> listMapper.update(listId, me, true, "있는 이름", false, null))
			.isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	@DisplayName("목록을 지우면 항목은 CASCADE 로 사라지고 wish 는 그대로다. 남의 목록은 못 지운다 (AC-012-06)")
	void deleteKeepsWish() {
		long listId = newList(me, "지울 목록");
		long wishId = insertWish(me, insertStore("가게", categoryId, seoulGuId), null);
		addItem(listId, wishId, T0);

		assertThat(listMapper.delete(listId, other)).isZero();
		assertThat(count("wish_list_item", "list_id = ?", listId)).isEqualTo(1);

		assertThat(listMapper.delete(listId, me)).isEqualTo(1);
		assertThat(count("wish_list_item", "list_id = ?", listId)).isZero();
		assertThat(count("wish", "id = ?", wishId)).isEqualTo(1);
		assertThat(listMapper.delete(listId, me)).isZero();
	}

	@Test
	@DisplayName("wish 를 지우면 담긴 항목도 모든 목록에서 사라진다 (AC-012-08)")
	void wishDeleteCascades() {
		long wishId = insertWish(me, insertStore("가게", categoryId, seoulGuId), null);
		long list1 = newList(me, "목록1");
		long list2 = newList(me, "목록2");
		addItem(list1, wishId, T0);
		addItem(list2, wishId, T0);

		jdbc.update("DELETE FROM wish WHERE id = ?", wishId);

		assertThat(count("wish_list_item", "wish_id = ?", wishId)).isZero();
		assertThat(count("wish_list", "id IN (?, ?)", list1, list2)).isEqualTo(2);
	}

	@Test
	@DisplayName("대표 사진은 가게별 최신 공개 리뷰 사진 1장씩, 담은 시각 최근 순 4장까지이고 사진 없는 가게는 건너뛴다 (AC-012-10)")
	void thumbnails() {
		long listId = newList(me, "사진 목록");
		long otherList = newList(me, "빈 목록");
		// 담은 순서: s1(오래됨) < s2 < s3(사진 없음) < s4 < s5 < s6(최근). 사진 없는 s3 은 건너뛴다
		String[] names = {"s1", "s2", "s3", "s4", "s5", "s6"};
		for (int i = 0; i < names.length; i++) {
			long store = insertStore(names[i], categoryId, seoulGuId);
			addItem(listId, insertWish(me, store, null), T0.plusMinutes(i));
			if (!names[i].equals("s3")) {
				addPhoto(store, "old-" + names[i], T0, "VISIBLE");
				addPhoto(store, "new-" + names[i], T0.plusDays(1), "VISIBLE");
			}
		}
		// s6 의 더 최근 사진이 숨김 리뷰의 것이면 무시한다
		long s6 = jdbc.queryForObject("SELECT id FROM store WHERE name = 's6' AND category_id = ?", Long.class,
			categoryId);
		addPhoto(s6, "hidden-s6", T0.plusDays(2), "HIDDEN");

		List<MypWishListThumbnailRow> rows = listMapper.findThumbnails(me);

		assertThat(rows).extracting(MypWishListThumbnailRow::getListId).containsOnly(listId);
		assertThat(rows).extracting(MypWishListThumbnailRow::getImageKey)
			.containsExactly("new-s6", "new-s5", "new-s4", "new-s2");
		assertThat(rows).noneMatch(row -> row.getListId().equals(otherList));
	}

	@Test
	@DisplayName("전체 저장 대표 사진은 저장 최신순으로 가게별 최신 공개 사진 4장까지이고 남의 저장은 뺀다 (AC-012-10)")
	void totalThumbnails() {
		// 저장 순서: t1(오래됨) < t2 < t3(사진 없음) < t4 < t5 < t6(최근)
		String[] names = {"t1", "t2", "t3", "t4", "t5", "t6"};
		for (int i = 0; i < names.length; i++) {
			long store = insertStore(names[i], categoryId, seoulGuId);
			jdbc.update("UPDATE wish SET created_at = ? WHERE id = ?", T0.plusMinutes(i),
				insertWish(me, store, null));
			if (!names[i].equals("t3")) {
				addPhoto(store, "old-" + names[i], T0, "VISIBLE");
				addPhoto(store, "new-" + names[i], T0.plusDays(1), "VISIBLE");
			}
			if (names[i].equals("t6")) {
				addPhoto(store, "hidden-t6", T0.plusDays(2), "HIDDEN");
			}
		}
		long othersStore = insertStore("남의가게", categoryId, seoulGuId);
		insertWish(other, othersStore, null);
		addPhoto(othersStore, "others", T0.plusDays(3), "VISIBLE");

		assertThat(listMapper.findTotalThumbnails(me)).containsExactly("new-t6", "new-t5", "new-t4", "new-t2");
		assertThat(listMapper.findTotalThumbnails(newMember())).isEmpty();
	}

	@Test
	@DisplayName("상세는 담은 시각 최근 순이고 좌표·평점·썸네일·지역·상태·메모를 채운다 (AC-012-09)")
	void detailRows() {
		long listId = newList(me, "상세 목록");
		long seoulStore = insertStore("서울가게", categoryId, seoulGuId);
		long busanStore = insertStore("부산가게", categoryId, busanGuId);
		long noCoords = insertStore("좌표없는가게", categoryId, seoulGuId);
		jdbc.update("UPDATE store SET lat = 37.5563000, lng = 126.9236000, road_address = '서울 어딘가', "
			+ "jibun_address = '서울 어딘가동 1' WHERE id = ?",
			seoulStore);
		jdbc.update("UPDATE store SET status = 'CLOSED' WHERE id = ?", busanStore);
		jdbc.update("INSERT INTO store_score (store_id, weighted_score, review_count, calculated_at) "
			+ "VALUES (?, 4.312, 3, NOW())", seoulStore);
		addPhoto(seoulStore, "thumb-seoul", T0, "VISIBLE");
		long wishSeoul = insertWish(me, seoulStore, "추천받음");
		addItem(listId, wishSeoul, T0.plusMinutes(2));
		addItem(listId, insertWish(me, busanStore, null), T0.plusMinutes(1));
		addItem(listId, insertWish(me, noCoords, null), T0);

		List<MypWishListStoreRow> rows = storeMapper.findPage(listId, null, null, 0, 20);

		assertThat(rows).extracting(MypWishListStoreRow::getName).containsExactly("서울가게", "부산가게", "좌표없는가게");
		MypWishListStoreRow seoul = rows.get(0);
		assertThat(seoul.getStoreId()).isEqualTo(seoulStore);
		assertThat(seoul.getWishId()).isEqualTo(wishSeoul);
		assertThat(seoul.getReason()).isEqualTo("추천받음");
		assertThat(seoul.getCategoryName()).isEqualTo("저장목록테스트분야");
		assertThat(seoul.getRegionName()).isEqualTo("테스트구");
		assertThat(seoul.getRoadAddress()).isEqualTo("서울 어딘가");
		assertThat(seoul.getJibunAddress()).isEqualTo("서울 어딘가동 1");
		assertThat(seoul.getLat()).isEqualByComparingTo("37.5563");
		assertThat(seoul.getLng()).isEqualByComparingTo("126.9236");
		assertThat(seoul.getWeightedScore()).isEqualByComparingTo("4.312");
		assertThat(seoul.getThumbnailKey()).isEqualTo("thumb-seoul");
		assertThat(seoul.getStatus()).isEqualTo(MypStoreStatus.OPEN);
		assertThat(seoul.getAddedAt()).isEqualTo(T0.plusMinutes(2));

		MypWishListStoreRow busan = rows.get(1);
		assertThat(busan.getRegionName()).isEqualTo("저장목록테스트시도");
		assertThat(busan.getStatus()).isEqualTo(MypStoreStatus.CLOSED);
		assertThat(busan.getWeightedScore()).isNull();
		assertThat(busan.getThumbnailKey()).isNull();

		MypWishListStoreRow none = rows.get(2);
		assertThat(none.getLat()).isNull();
		assertThat(none.getLng()).isNull();
	}

	@Test
	@DisplayName("상세는 categoryId·keyword 로 거르고 %·_ 를 글자 그대로 찾으며, 개수와 페이징이 맞는다 (AC-012-07)")
	void detailFiltersAndPaging() {
		long listId = newList(me, "필터 목록");
		String[] names = {"라멘집A", "라멘집B", "100%순살", "a_b식당", "ab식당"};
		for (int i = 0; i < names.length; i++) {
			int category = names[i].startsWith("ab") ? otherCategoryId : categoryId;
			addItem(listId, insertWish(me, insertStore(names[i], category, seoulGuId), null), T0.plusMinutes(i));
		}

		assertThat(storeMapper.countFiltered(listId, null, null)).isEqualTo(5);
		assertThat(storeMapper.countFiltered(listId, categoryId, null)).isEqualTo(4);
		assertThat(storeMapper.countFiltered(listId, otherCategoryId, null)).isEqualTo(1);
		assertThat(storeMapper.countFiltered(listId, null, "라멘")).isEqualTo(2);
		assertThat(storeMapper.countFiltered(listId, categoryId, "라멘집B")).isEqualTo(1);
		assertThat(storeMapper.countFiltered(listId, null, "%")).isEqualTo(1);
		assertThat(storeMapper.countFiltered(listId, null, "a_b")).isEqualTo(1);
		assertThat(storeMapper.countFiltered(listId, null, "없는이름")).isZero();

		List<MypWishListStoreRow> page0 = storeMapper.findPage(listId, null, null, 0, 2);
		List<MypWishListStoreRow> page2 = storeMapper.findPage(listId, null, null, 4, 2);
		assertThat(page0).extracting(MypWishListStoreRow::getName).containsExactly("ab식당", "a_b식당");
		assertThat(page2).extracting(MypWishListStoreRow::getName).containsExactly("라멘집A");
		assertThat(storeMapper.findPage(listId, otherCategoryId, null, 0, 20)).hasSize(1);
		assertThat(storeMapper.findPage(listId, null, "라멘", 0, 20)).hasSize(2);
	}

	@Test
	@DisplayName("wish 조회는 내 저장만 찾고, 담기는 두 번 해도 한 건이며 빼기는 내 항목만 지운다 (AC-012-04, 05)")
	void addAndRemoveItem() {
		long listId = newList(me, "담기 목록");
		long store = insertStore("가게", categoryId, seoulGuId);
		long myWish = insertWish(me, store, null);
		insertWish(other, store, null);

		assertThat(storeMapper.findWishId(me, store)).contains(myWish);
		assertThat(storeMapper.findWishId(me, 999_999_999L)).isEmpty();
		assertThat(storeMapper.findWishId(newMember(), store)).isEmpty();

		assertThat(storeMapper.insertItem(listId, myWish)).isEqualTo(1);
		assertThat(storeMapper.insertItem(listId, myWish)).isZero();
		assertThat(count("wish_list_item", "list_id = ?", listId)).isEqualTo(1);

		assertThat(storeMapper.deleteItem(listId, other, store)).isZero();
		assertThat(count("wish_list_item", "list_id = ?", listId)).isEqualTo(1);
		assertThat(storeMapper.deleteItem(listId, me, store)).isEqualTo(1);
		assertThat(storeMapper.deleteItem(listId, me, store)).isZero();
		assertThat(count("wish", "id = ?", myWish)).isEqualTo(1);
	}

}
