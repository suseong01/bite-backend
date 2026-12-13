package com.suseong01.bite.domain.common.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.suseong01.bite.domain.common.CommonTestFixtures;

/**
 * FUNC-COMMON-001 업태구분명 → 기본 카테고리 매핑
 */
class CategoryMappingServiceTest {

	private static final int HANSIK = 1;
	private static final int JUNGSIK = 2;
	private static final int YANGSIK = 4;
	private static final int BUNSIK = 5;
	private static final int CAFE = 6;
	private static final int FASTFOOD = 7;
	private static final int JUJEOM = 8;
	private static final int ETC = 9;

	private final CategoryService categoryService = new CategoryService(CommonTestFixtures::baseCategories);
	private final CategoryMappingService mappingService = new CategoryMappingService(categoryService);

	@Test
	@DisplayName("AC-COMMON-001-02: 중국식 업태는 중식이 된다")
	void chineseBecomesJungsik() {
		assertThat(mappingService.findBaseCategoryId("중국식")).isEqualTo(JUNGSIK);
	}

	@ParameterizedTest(name = "{0} → 카테고리 {1}")
	@CsvSource({
		"한식, 1",
		"식육(숯불구이), 1",
		"탕류(보신용), 1",
		"냉면집, 1",
		"복어취급, 1",
		"횟집, 1",
		"경양식, 4",
		"패밀리레스트랑, 4",
		"분식, 5",
		"김밥(도시락), 5",
		"까페, 6",
		"전통찻집, 6",
		"패스트푸드, 7",
		"통닭(치킨), 7",
		"호프/통닭, 8",
		"정종/대포집/소주방, 8",
		"감성주점, 8",
		"라이브카페, 8"
	})
	@DisplayName("매핑 표의 업태는 해당 기본 카테고리가 된다")
	void mappedUptae(String uptae, int expectedCategoryId) {
		assertThat(mappingService.findBaseCategoryId(uptae)).isEqualTo(expectedCategoryId);
	}

	@ParameterizedTest(name = "{0} → 카페")
	@CsvSource({"커피숍", "다방", "떡카페", "아이스크림", "과자점", "제과점영업"})
	@DisplayName("AC-COMMON-001-05: 카페류 업태와 제과점영업은 카페가 된다")
	void cafeUptae(String uptae) {
		assertThat(mappingService.findBaseCategoryId(uptae)).isEqualTo(CAFE);
	}

	@ParameterizedTest(name = "{0} → 기타")
	@CsvSource({"'외국음식전문점(인도,태국등)'", "뷔페식", "푸드트럭", "출장조리", "이동조리", "키즈카페", "기타", "처음보는업태"})
	@DisplayName("AC-COMMON-001-03: 매핑 표에 없는 업태는 기타가 된다")
	void unknownUptaeBecomesEtc(String uptae) {
		assertThat(mappingService.findBaseCategoryId(uptae)).isEqualTo(ETC);
	}

	@Test
	@DisplayName("업태구분명이 null이거나 비어 있으면 기타가 된다")
	void blankUptaeBecomesEtc() {
		assertThat(mappingService.findBaseCategoryId(null)).isEqualTo(ETC);
		assertThat(mappingService.findBaseCategoryId("")).isEqualTo(ETC);
		assertThat(mappingService.findBaseCategoryId("   ")).isEqualTo(ETC);
	}

	@Test
	@DisplayName("업태구분명 앞뒤 공백은 지우고 매핑한다")
	void trimsWhitespace() {
		assertThat(mappingService.findBaseCategoryId("  한식 ")).isEqualTo(HANSIK);
		assertThat(mappingService.findBaseCategoryId("\t경양식")).isEqualTo(YANGSIK);
		assertThat(mappingService.findBaseCategoryId(" 분식")).isEqualTo(BUNSIK);
		assertThat(mappingService.findBaseCategoryId("패스트푸드 ")).isEqualTo(FASTFOOD);
		assertThat(mappingService.findBaseCategoryId(" 감성주점 ")).isEqualTo(JUJEOM);
	}

	@Test
	@DisplayName("기본 카테고리 시드에 기타가 없으면 IllegalStateException")
	void failsWhenSeedMissing() {
		CategoryService emptyService = new CategoryService(List::of);
		CategoryMappingService brokenSeed = new CategoryMappingService(emptyService);

		assertThatThrownBy(() -> brokenSeed.findBaseCategoryId("한식"))
			.isInstanceOf(IllegalStateException.class);
	}
}
