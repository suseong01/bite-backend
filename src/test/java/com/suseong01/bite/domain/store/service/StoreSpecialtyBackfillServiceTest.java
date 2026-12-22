package com.suseong01.bite.domain.store.service;

import static com.suseong01.bite.domain.store.StoreTestFixtures.commonFacade;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.facade.CommonFacade;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillMode;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillRequest;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyBackfillResult;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCategoryName;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyChange;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyRow;
import com.suseong01.bite.domain.store.mapper.StoreSpecialtyMapper;

/**
 * 특화 카테고리 일괄 분류. FUNC-COMMON-002
 * DB 대신 메모리에 가게를 두는 가짜 매퍼를 쓴다. UPDATE 조건은 XML 매퍼와 같게 흉내 낸다.
 */
class StoreSpecialtyBackfillServiceTest {

	private static final int KOREAN = 1;
	private static final int CHINESE = 2;
	private static final int JAPANESE = 3;
	private static final int NAENGMYEON = 11;
	private static final int GUKBAP = 12;
	private static final int RAMEN = 13;

	private static class Store {
		long id;
		String name;
		int categoryId;
		Integer specialtyId;
	}

	private static class FakeMapper implements StoreSpecialtyMapper {

		final Map<Long, Store> stores = new LinkedHashMap<>();
		final List<Integer> chunkSizes = new ArrayList<>();
		int writes;
		/** 읽은 뒤 다른 작업이 값을 바꾼 상황을 흉내 낸다 */
		Runnable beforeUpdate = () -> {
		};

		void put(long id, String name, int categoryId, Integer specialtyId) {
			Store store = new Store();
			store.id = id;
			store.name = name;
			store.categoryId = categoryId;
			store.specialtyId = specialtyId;
			stores.put(id, store);
		}

		Integer specialtyOf(long id) {
			return stores.get(id).specialtyId;
		}

		@Override
		public List<StoreSpecialtyRow> findChunk(long afterId, int limit) {
			List<StoreSpecialtyRow> rows = stores.values().stream()
				.filter(s -> s.id > afterId)
				.limit(limit)
				.map(s -> new StoreSpecialtyRow(s.id, "KEY-" + s.id, s.name, s.categoryId, s.specialtyId))
				.toList();
			chunkSizes.add(rows.size());
			return rows;
		}

		@Override
		public List<StoreSpecialtyCategoryName> findCategoryNames() {
			return categories().stream()
				.map(row -> new StoreSpecialtyCategoryName(row.getId(), row.getName()))
				.toList();
		}

		@Override
		public int updateSpecialty(StoreSpecialtyChange change) {
			beforeUpdate.run();
			Store store = stores.get(change.getStoreId());
			if (store.categoryId != change.getCategoryId() || !store.name.equals(change.getName())
				|| !Objects.equals(store.specialtyId, change.getPreviousId())) {
				return 0;
			}
			store.specialtyId = change.getSpecialtyId();
			writes++;
			return 1;
		}

		@Override
		public int restoreSpecialty(StoreSpecialtyChange change) {
			Store store = stores.get(change.getStoreId());
			if (store.categoryId != change.getCategoryId()
				|| !Objects.equals(store.specialtyId, change.getSpecialtyId())) {
				return 0;
			}
			store.specialtyId = change.getPreviousId();
			writes++;
			return 1;
		}

		@Override
		public int correctSpecialty(StoreSpecialtyCorrection correction) {
			throw new UnsupportedOperationException("일괄 분류는 보정 쿼리를 쓰지 않는다");
		}
	}

	@TempDir
	Path outputDir;

	private final FakeMapper mapper = new FakeMapper();
	private final CommonFacade facade = commonFacade(categories());
	private final StoreSpecialtyBackfillService service = new StoreSpecialtyBackfillService(mapper, facade,
		new StoreSpecialtyDecider(facade), new StoreSpecialtyChunkWriter(mapper));

	private static List<CommonCategoryRow> categories() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(NAENGMYEON, "냉면", "SPECIALTY", KOREAN, 1));
		rows.add(CommonTestFixtures.category(GUKBAP, "국밥", "SPECIALTY", KOREAN, 2));
		rows.add(CommonTestFixtures.category(RAMEN, "라멘", "SPECIALTY", JAPANESE, 3));
		return rows;
	}

	private void seedStores() {
		mapper.put(1, "홍대라멘", JAPANESE, null);
		mapper.put(2, "바이트 식당", KOREAN, null);
		mapper.put(3, "평양냉면", CHINESE, NAENGMYEON);
		mapper.put(4, "평양냉면", KOREAN, GUKBAP);
		mapper.put(5, "국밥 냉면", KOREAN, null);
	}

	private StoreSpecialtyBackfillResult run(StoreSpecialtyBackfillMode mode, long startAfterId, Path rollbackFile) {
		return service.backfill(new StoreSpecialtyBackfillRequest(mode, startAfterId, outputDir, rollbackFile, 2));
	}

	@Test
	@DisplayName("dry-run 은 아무것도 쓰지 않고 지정·해제·보류·불일치 건수와 보고서를 남긴다")
	void dryRunWritesNothing() throws IOException {
		seedStores();

		StoreSpecialtyBackfillResult result = run(StoreSpecialtyBackfillMode.DRY_RUN, 0, null);

		assertThat(mapper.writes).isZero();
		assertThat(result.scanned()).isEqualTo(5);
		assertThat(result.changed()).isZero();
		assertThat(result.assigned()).isEqualTo(1);
		assertThat(result.cleared()).isEqualTo(1);
		assertThat(result.held()).isEqualTo(1);
		assertThat(result.mismatched()).isEqualTo(1);
		assertThat(Files.readString(result.outputFile())).contains("일식,,라멘,1", "중식,냉면,,1");
		try (var files = Files.list(outputDir)) {
			assertThat(files.map(file -> file.getFileName().toString()))
				.hasSize(3)
				.noneMatch(name -> name.endsWith("-changes.csv"));
		}
	}

	@Test
	@DisplayName("apply 는 나눠 읽어 바뀌는 가게만 쓰고, 다시 실행하면 바꿀 것이 없다")
	void applyIsIdempotent() {
		seedStores();

		StoreSpecialtyBackfillResult first = run(StoreSpecialtyBackfillMode.APPLY, 0, null);

		assertThat(first.changed()).isEqualTo(2);
		assertThat(mapper.specialtyOf(1)).isEqualTo(RAMEN);
		assertThat(mapper.specialtyOf(2)).isNull();
		assertThat(mapper.specialtyOf(3)).isNull();
		// 허용되는 기존 값은 상호명 분류와 달라도 유지한다
		assertThat(mapper.specialtyOf(4)).isEqualTo(GUKBAP);
		assertThat(mapper.chunkSizes).containsExactly(2, 2, 1, 0);
		assertThat(first.lastId()).isEqualTo(5);

		StoreSpecialtyBackfillResult second = run(StoreSpecialtyBackfillMode.APPLY, 0, null);

		assertThat(second.changed()).isZero();
		assertThat(mapper.writes).isEqualTo(2);
	}

	@Test
	@DisplayName("startAfterId 다음 가게부터 이어서 처리한다")
	void resumesAfterId() {
		seedStores();

		StoreSpecialtyBackfillResult result = run(StoreSpecialtyBackfillMode.APPLY, 2, null);

		assertThat(result.scanned()).isEqualTo(3);
		assertThat(mapper.specialtyOf(1)).isNull();
		assertThat(mapper.specialtyOf(3)).isNull();
	}

	@Test
	@DisplayName("읽은 뒤 다른 작업이 바꾼 가게는 덮지 않고 변경 기록에서도 뺀다")
	void skipsConcurrentChange() throws IOException {
		mapper.put(1, "홍대라멘", JAPANESE, null);
		mapper.beforeUpdate = () -> mapper.stores.get(1L).specialtyId = GUKBAP;

		StoreSpecialtyBackfillResult result = run(StoreSpecialtyBackfillMode.APPLY, 0, null);

		assertThat(result.changed()).isZero();
		assertThat(result.conflicted()).isEqualTo(1);
		assertThat(mapper.specialtyOf(1)).isEqualTo(GUKBAP);
		assertThat(Files.readAllLines(result.outputFile())).hasSize(1);
	}

	@Test
	@DisplayName("rollback 은 변경 기록을 읽어 그 뒤에 바뀌지 않은 가게만 이전 값으로 되돌린다")
	void rollsBack() {
		seedStores();
		Path changes = run(StoreSpecialtyBackfillMode.APPLY, 0, null).outputFile();
		mapper.stores.get(1L).specialtyId = NAENGMYEON;

		StoreSpecialtyBackfillResult result = run(StoreSpecialtyBackfillMode.ROLLBACK, 0, changes);

		assertThat(result.changed()).isEqualTo(1);
		assertThat(result.conflicted()).isEqualTo(1);
		assertThat(mapper.specialtyOf(1)).isEqualTo(NAENGMYEON);
		assertThat(mapper.specialtyOf(3)).isEqualTo(NAENGMYEON);
	}

	@Test
	@DisplayName("rollback 은 변경 기록 파일이 없거나 형식이 다르면 실패한다")
	void rejectsWrongRollbackFile() throws IOException {
		Path other = Files.writeString(outputDir.resolve("other.csv"), "a,b\n1,2\n");

		assertThatThrownBy(() -> run(StoreSpecialtyBackfillMode.ROLLBACK, 0, null))
			.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> run(StoreSpecialtyBackfillMode.ROLLBACK, 0, other))
			.isInstanceOf(IllegalArgumentException.class);
		assertThat(mapper.writes).isZero();
	}
}
