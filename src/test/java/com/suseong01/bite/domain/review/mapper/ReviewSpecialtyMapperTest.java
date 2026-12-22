package com.suseong01.bite.domain.review.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import com.suseong01.bite.domain.review.dto.ReviewSpecialtyVoteRow;

/**
 * 특화 카테고리 2차 보정 집계 SQL 확인. FUNC-COMMON-002
 * 실행 중인 MySQL이 필요하다. 테스트에서 넣은 데이터는 롤백되며, 이 테스트가 만든 가게만 골라 확인한다.
 */
@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReviewSpecialtyMapperTest {

	@Autowired
	private ReviewSpecialtyMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	private long insert(String sql) {
		GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
		jdbc.update(con -> con.prepareStatement(sql, new String[] {"id"}), keyHolder);
		return keyHolder.getKey().longValue();
	}

	private void review(long storeId, String suffix, String memberStatus, String reviewStatus, Long specialtyId) {
		long memberId = insert("INSERT INTO member (email, nickname, status) VALUES ('sp-" + suffix
			+ "@test.local', '보정" + suffix + "', '" + memberStatus + "')");
		insert("INSERT INTO review (member_id, store_id, specialty_category_id, rating, content, location_verified_by, "
			+ "status) VALUES (" + memberId + ", " + storeId + ", " + specialtyId + ", 4.0, '맛있다', 'GPS', '"
			+ reviewStatus + "')");
	}

	@Test
	@DisplayName("공개 리뷰와 ACTIVE 작성자의 선택만 가게·특화별로 세고 가게의 현재 기본 카테고리가 따라온다")
	void countsVisibleVotes() {
		long baseId = insert("INSERT INTO category (name, kind) VALUES ('보정테스트기본', 'BASE')");
		long specialtyId = insert("INSERT INTO category (name, kind, parent_id) VALUES ('보정테스트특화', 'SPECIALTY', "
			+ baseId + ")");
		long regionId = insert("INSERT INTO region (name, level) VALUES ('보정테스트지역', 'SIGUNGU')");
		long storeId = insert("INSERT INTO store (source_key, name, category_id, region_id, synced_at) VALUES "
			+ "('TEST-SPECIALTY-1', '보정 가게', " + baseId + ", " + regionId + ", NOW())");

		review(storeId, "a", "ACTIVE", "VISIBLE", specialtyId);
		review(storeId, "b", "ACTIVE", "VISIBLE", specialtyId);
		review(storeId, "c", "ACTIVE", "HIDDEN", specialtyId);
		review(storeId, "d", "WITHDRAWN", "VISIBLE", specialtyId);
		review(storeId, "e", "ACTIVE", "VISIBLE", null);

		List<ReviewSpecialtyVoteRow> rows = mapper.findSpecialtyVotes().stream()
			.filter(row -> row.getStoreId() == storeId)
			.toList();

		assertThat(rows).hasSize(1);
		assertThat(rows.get(0).getCategoryId()).isEqualTo((int)baseId);
		assertThat(rows.get(0).getSpecialtyCategoryId()).isEqualTo((int)specialtyId);
		assertThat(rows.get(0).getVoteCount()).isEqualTo(2);
	}
}
