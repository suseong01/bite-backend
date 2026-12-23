package com.suseong01.bite.domain.common.facade;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.suseong01.bite.domain.common.CommonTestFixtures;
import com.suseong01.bite.domain.common.dto.CommonCategoryRow;
import com.suseong01.bite.domain.common.dto.CommonRegionRow;
import com.suseong01.bite.domain.common.mapper.CategoryMapper;
import com.suseong01.bite.domain.common.mapper.RegionMapper;
import com.suseong01.bite.domain.common.service.AreaNameService;
import com.suseong01.bite.domain.common.service.CategoryMappingService;
import com.suseong01.bite.domain.common.service.CategoryService;
import com.suseong01.bite.domain.common.service.RegionMappingService;
import com.suseong01.bite.domain.common.service.RegionService;
import com.suseong01.bite.domain.common.service.SpecialtyClassificationService;
import com.suseong01.bite.global.config.CacheConfig;

/**
 * 카테고리·지역 캐시와 동기화 시작 시 캐시 비우기. FUNC-COMMON-001, FUNC-COMMON-003
 * DB 없이 매퍼를 대신하는 가짜 구현으로 DB 조회 횟수와 데이터 변경을 흉내 낸다.
 */
@SpringJUnitConfig(CommonFacadeCacheTest.TestConfig.class)
class CommonFacadeCacheTest {

	@Configuration
	@Import({CacheConfig.class, CategoryService.class, RegionService.class,
		CategoryMappingService.class, RegionMappingService.class, SpecialtyClassificationService.class,
		AreaNameService.class, CommonFacade.class})
	static class TestConfig {

		/** 실제 앱은 Spring Boot 자동 설정이 같은 인메모리 캐시 매니저를 만든다 */
		@Bean
		CacheManager cacheManager() {
			return new ConcurrentMapCacheManager();
		}

		@Bean
		FakeCategoryMapper categoryMapper() {
			return new FakeCategoryMapper();
		}

		@Bean
		FakeRegionMapper regionMapper() {
			return new FakeRegionMapper();
		}
	}

	static class FakeCategoryMapper implements CategoryMapper {

		final AtomicInteger calls = new AtomicInteger();
		List<CommonCategoryRow> rows = CommonTestFixtures.baseCategories();

		@Override
		public List<CommonCategoryRow> selectAll() {
			calls.incrementAndGet();
			return rows;
		}
	}

	static class FakeRegionMapper implements RegionMapper {

		final AtomicInteger calls = new AtomicInteger();
		List<CommonRegionRow> rows = CommonTestFixtures.regions();

		@Override
		public List<CommonRegionRow> selectAll() {
			calls.incrementAndGet();
			return rows;
		}
	}

	@Autowired
	private CommonFacade commonFacade;

	@Autowired
	private CategoryService categoryService;

	@Autowired
	private RegionService regionService;

	@Autowired
	private FakeCategoryMapper categoryMapper;

	@Autowired
	private FakeRegionMapper regionMapper;

	@BeforeEach
	void setUp() {
		categoryMapper.rows = CommonTestFixtures.baseCategories();
		regionMapper.rows = CommonTestFixtures.regions();
		commonFacade.refreshMasterData();
		categoryMapper.calls.set(0);
		regionMapper.calls.set(0);
	}

	@Test
	@DisplayName("트리와 매핑 인덱스는 한 번 읽은 뒤 캐시에서 돌려준다")
	void cachesAfterFirstRead() {
		categoryService.getCategoryTree();
		categoryService.getCategoryTree();
		commonFacade.findBaseCategoryId("한식");
		commonFacade.findBaseCategoryId("중국식");
		regionService.getRegionTree();
		regionService.getRegionTree();
		commonFacade.findRegionId("서울 마포구 1", null);
		commonFacade.findRegionId("부산 해운대구 1", null);

		// 트리 1번 + 이름 인덱스 1번
		assertThat(categoryMapper.calls).hasValue(2);
		assertThat(regionMapper.calls).hasValue(2);
	}

	@Test
	@DisplayName("refreshMasterData 후에는 DB의 바뀐 시드를 다시 읽는다")
	void refreshReadsChangedSeed() {
		assertThat(commonFacade.findRegionId("인천광역시 영종구 1", null)).isEmpty();
		assertThat(regionService.getRegionTree().items().get(0).children()).hasSize(7);

		// 시드에 새 구(영종구)와 새 시도(대전광역시)를 추가한 상황
		List<CommonRegionRow> changed = new ArrayList<>(CommonTestFixtures.regions());
		changed.add(CommonTestFixtures.region(162, "영종구", "SIGUNGU", 16));
		changed.add(CommonTestFixtures.region(17, "대전광역시", "SIDO", 1));
		regionMapper.rows = changed;

		// 비우기 전에는 캐시 값 그대로
		assertThat(commonFacade.findRegionId("인천광역시 영종구 1", null)).isEmpty();

		commonFacade.refreshMasterData();

		assertThat(commonFacade.findRegionId("인천광역시 영종구 1", null)).contains(162);
		assertThat(regionService.getRegionTree().items().get(0).children()).hasSize(8);
	}

	@Test
	@DisplayName("특화 판정을 반복해도 트리를 캐시에서 읽어 DB 조회는 1번이다")
	void specialtyChecksUseCache() {
		for (int i = 0; i < 100; i++) {
			commonFacade.isSpecialtyOf(11, 1);
			commonFacade.isBaseCategory(1);
			commonFacade.isSpecialtyCategory(11);
		}

		assertThat(categoryMapper.calls).hasValue(1);
	}

	@Test
	@DisplayName("상호명 분류는 허용되는 특화의 ID 를 돌려주고, 반복해도 DB 조회는 1번이다")
	void classifiesByStoreName() {
		List<CommonCategoryRow> rows = new ArrayList<>(CommonTestFixtures.baseCategories());
		rows.add(CommonTestFixtures.category(21, "라멘", "SPECIALTY", 3, 1));
		categoryMapper.rows = rows;

		for (int i = 0; i < 100; i++) {
			// 1 한식(추가 허용), 2 중식(비허용)
			assertThat(commonFacade.classifySpecialty("KEY", "홍대라멘", 1)).matches(result -> result.categoryId() == 21);
			assertThat(commonFacade.classifySpecialty("KEY", "홍대라멘", 2).categoryId()).isNull();
		}
		assertThat(commonFacade.classifySpecialty("KEY", "홍대라멘", null).categoryId()).isNull();
		assertThat(categoryMapper.calls).hasValue(1);
	}

	@Test
	@DisplayName("refreshMasterData 는 카테고리 캐시도 비운다")
	void refreshClearsCategoryCache() {
		assertThat(categoryService.getCategoryTree().items().get(0).children()).isEmpty();

		List<CommonCategoryRow> changed = new ArrayList<>(CommonTestFixtures.baseCategories());
		changed.add(CommonTestFixtures.category(11, "국밥", "SPECIALTY", 1, 1));
		categoryMapper.rows = changed;

		commonFacade.refreshMasterData();

		assertThat(categoryService.getCategoryTree().items().get(0).children())
			.extracting("name").containsExactly("국밥");
	}
}
