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

import com.suseong01.bite.domain.store.dto.StoreSpecialtyChange;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyCorrection;
import com.suseong01.bite.domain.store.dto.StoreSpecialtyRow;

/**
 * 특화 카테고리 일괄 분류 매퍼 SQL 확인. FUNC-COMMON-002
 * 실행 중인 MySQL이 필요하다. 테스트에서 넣은 카테고리·지역·가게는 롤백된다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StoreSpecialtyMapperTest {

	private static final LocalDateTime SYNCED_AT = LocalDateTime.of(2026, 12, 15, 2, 0);

	@Autowired
	private StoreSpecialtyMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private int categoryId;
	private int specialtyId;
	private long storeId;

	@BeforeEach
	void setUp() {
		categoryId = (int)insert("INSERT INTO category (name, kind) VALUES ('일괄테스트기본', 'BASE')");
		specialtyId = (int)insert("INSERT INTO category (name, kind, parent_id) VALUES ('일괄테스트특화', 'SPECIALTY', "
			+ categoryId + ")");
		long regionId = insert("INSERT INTO region (name, level) VALUES ('일괄테스트지역', 'SIGUNGU')");
		storeId = insert("INSERT INTO store (source_key, name, category_id, region_id, status, geocode_status, "
			+ "synced_at) VALUES ('TEST-BACKFILL-1', '일괄 가게', " + categoryId + ", " + regionId
			+ ", 'OPEN', 'MISSING', '2026-12-15 02:00:00')");
	}

	private long insert(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().longValue();
	}

	private Integer savedSpecialty() {
		return jdbc.queryForObject("SELECT specialty_category_id FROM store WHERE id = ?", Integer.class, storeId);
	}

	private StoreSpecialtyChange.StoreSpecialtyChangeBuilder change() {
		return StoreSpecialtyChange.builder()
			.storeId(storeId)
			.categoryId(categoryId)
			.name("일괄 가게")
			.previousId(null)
			.specialtyId(specialtyId);
	}

	@Test
	@DisplayName("ID 다음 가게부터 ID 순으로 limit 개 읽고, 카테고리 이름을 읽는다")
	void readsChunk() {
		List<StoreSpecialtyRow> rows = mapper.findChunk(storeId - 1, 1);

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).getId()).isEqualTo(storeId);
		assertThat(rows.get(0).getSourceKey()).isEqualTo("TEST-BACKFILL-1");
		assertThat(rows.get(0).getCategoryId()).isEqualTo(categoryId);
		assertThat(rows.get(0).getSpecialtyCategoryId()).isNull();
		assertThat(mapper.findChunk(storeId, 10)).isEmpty();
		assertThat(mapper.findCategoryNames())
			.anyMatch(row -> row.getId() == specialtyId && row.getName().equals("일괄테스트특화"));
	}

	@Test
	@DisplayName("읽은 값이 그대로일 때만 특화 컬럼만 바꾸고 synced_at 은 그대로다")
	void updatesOnlyWhenUnchanged() {
		assertThat(mapper.updateSpecialty(change().name("바뀐 상호").build())).isZero();
		assertThat(mapper.updateSpecialty(change().categoryId(categoryId + 1000).build())).isZero();
		assertThat(mapper.updateSpecialty(change().previousId(specialtyId).build())).isZero();
		assertThat(savedSpecialty()).isNull();

		assertThat(mapper.updateSpecialty(change().build())).isEqualTo(1);

		assertThat(savedSpecialty()).isEqualTo(specialtyId);
		assertThat(jdbc.queryForObject("SELECT synced_at FROM store WHERE id = ?", LocalDateTime.class, storeId))
			.isEqualTo(SYNCED_AT);
	}

	@Test
	@DisplayName("보정은 기본 카테고리가 같고 값이 다를 때만 특화를 바꾼다")
	void corrects() {
		assertThat(mapper.correctSpecialty(new StoreSpecialtyCorrection(storeId, categoryId + 1000, specialtyId)))
			.isZero();
		assertThat(savedSpecialty()).isNull();

		StoreSpecialtyCorrection correction = new StoreSpecialtyCorrection(storeId, categoryId, specialtyId);
		assertThat(mapper.correctSpecialty(correction)).isEqualTo(1);
		assertThat(mapper.correctSpecialty(correction)).isZero();
		assertThat(savedSpecialty()).isEqualTo(specialtyId);
	}

	@Test
	@DisplayName("되돌리기는 값이 분류 결과 그대로일 때만 이전 값(NULL)으로 바꾼다")
	void restores() {
		assertThat(mapper.restoreSpecialty(change().build())).isZero();
		mapper.updateSpecialty(change().build());

		assertThat(mapper.restoreSpecialty(change().build())).isEqualTo(1);
		assertThat(savedSpecialty()).isNull();
	}
}
